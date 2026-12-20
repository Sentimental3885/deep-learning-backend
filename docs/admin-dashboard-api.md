# 超级管理员仪表盘接口

所有路径以 `/api/admin/dashboard` 开头，方法均为 `GET`，使用现有 `Authorization: Bearer <accessToken>`。
仅 `SUPER_ADMIN` 可访问；学校管理员、教师和学生返回 403。仍要求完成首次密码修改。
沿用 `Result<T>`，下面示例仅展示 `data`，不是完整响应。

## 公共约定

- `schoolId` 为可选正整数：不传表示全平台，传入表示指定学校。不合法返回 400，不存在返回 404。
- 时间戳统一为 Unix 毫秒；容量统一为字节；比率为 0～1。
- `collectedAtMs` 表示本次结果的采集时间。业务分区独立缓存 60 秒，跨分区不保证事务级快照。
- 空数据返回 0 或空列表，固定分类仍返回全部桶且无记录时为 0。
- 所有统计基于当前数据库保留的记录。删除历史业务记录可能改变历史趋势，不是不可变审计报表。
- 不返回账号明细、AI 文本、S3 地址、连接配置或异常堆栈。

| 路径 | 参数 | 用途 |
| --- | --- | --- |
| `/overview` | `schoolId?` | 当前核心指标 |
| `/trends` | `schoolId?`, `startDate?`, `endDate?` | 按日新增趋势 |
| `/distributions` | `schoolId?` | 固定分类分布 |
| `/schools` | `page=1`, `size=10`, `sortBy=userCount` | 全平台学校排行 |
| `/resources` | `schoolId?` | 文件与 AI 使用 |
| `/runtime` | 无 | 当前应用实例的运行监控 |

## 1. GET /overview

```json
{
  "collectedAtMs": 1790000000000,
  "schoolId": null,
  "schoolCount": 3,
  "userCount": 120,
  "courseCount": 20,
  "offeringCount": 28,
  "assignmentCount": 80,
  "submissionCount": 400,
  "storageBytes": 104857600
}
```

- `userCount` 包含四种角色及正常/停用账号；平台级超级管理员也计入其所属学校。
- `courseCount` 为课程定义数量，`offeringCount` 为具体开课数量。
- `assignmentCount` 只统计 `published_at_ms IS NOT NULL` 的作业。
- `submissionCount` 为已发布作业的正式提交记录数。个人作业每名学生一份，小组作业每组一份；不乘以组员人数。
- `storageBytes` 与资源接口采用同一有效资产口径。
- 指定学校时 `schoolCount=1`。全平台按 school 表统计，包括创建超级管理员时使用的学校。

## 2. GET /trends

`startDate`、`endDate` 格式为 `yyyy-MM-dd`，必须同时提供或同时省略。默认最近 7 个自然日（含今天）。
起止日期均包含，最多 90 天；不允许反向范围、1970 年之前日期或未来日期。内部查询用左闭右开的时间范围。
输出始终按日期升序，并补齐零值。

```json
{
  "collectedAtMs": 1790000000000,
  "schoolId": 1,
  "timezone": "Asia/Shanghai",
  "startDate": "2025-01-01",
  "endDate": "2025-01-02",
  "points": [
    {"date":"2025-01-01","newUsers":2,"publishedAssignments":1,"submissions":5,"aiTurns":4},
    {"date":"2025-01-02","newUsers":0,"publishedAssignments":0,"submissions":0,"aiTurns":0}
  ]
}
```

| 字段 | 时间来源 |
| --- | --- |
| `newUsers` | `user.create_time` |
| `publishedAssignments` | `coursework_assignment.published_at_ms` |
| `submissions` | `coursework_submission.submitted_at_ms` |
| `aiTurns` | `ai_turn.created_at_ms`，包括全部状态 |

开课及作业的学校以课程所属学校判断；文件及 AI 的学校以所有者当前所属学校判断。

**DATETIME 时区：** `user.create_time` 没有时区信息，默认按历史值为 UTC+08:00 解释。
如果部署库保存的是 UTC 时间，必须设置 `dl.statistics.user-time-offset=+00:00`。
该配置仅影响用户日期解释，不修改已有数据；输出仍按北京时间分日。
历史数据若混用了多种偏移，需要先修复数据，单个配置无法自动识别。

## 3. GET /distributions

每项均为 `{"metric":"枚举值","count":数量}`。数组顺序固定。

| 字段 | metric 顺序 | 口径 |
| --- | --- | --- |
| `userRoles` | `SUPER_ADMIN`, `SCHOOL_ADMIN`, `TEACHER`, `STUDENT` | 用户角色 |
| `accountStatuses` | `NORMAL`, `DISABLED` | 用户 status=0、1 |
| `assignmentTypes` | `INDIVIDUAL`, `GROUP` | 已发布作业类型 |
| `submissionTypes` | `INDIVIDUAL`, `GROUP` | 正式提交类型 |
| `gradingStatuses` | `UNGRADED`, `GRADED_UNPUBLISHED`, `PUBLISHED` | 无评分记录、已评分未发布、成绩已发布 |

顶层同时返回 `collectedAtMs`、`schoolId`。
批改状态的分母为已有正式提交数，不含未交作业；接口不提供尚未明确分母口径的提交率。

## 4. GET /schools

分页：`page>=1`，`1<=size<=100`。超出末页返回空数组。
`sortBy` 只接受 `userCount`、`offeringCount`、`assignmentCount`、`submissionCount`。
按选定指标降序，相同时按 `schoolId` 升序；包括尚无业务数据的学校。

```json
{
  "collectedAtMs": 1790000000000,
  "sortBy": "userCount",
  "schools": {
    "items": [
      {"schoolId":1,"schoolName":"示例学校","userCount":120,"offeringCount":28,"assignmentCount":80,"submissionCount":400}
    ],
    "total": 1,
    "page": 1,
    "size": 10
  }
}
```

各模块使用 GROUP BY 返回每校汇总，聚合模块只合并学校级记录，再排序分页；不会读取全量用户/作业明细。
当前针对课设规模设计；如果学校数量达到大规模，应另建统计快照并改为数据库分页。

## 5. GET /resources

```json
{
  "collectedAtMs": 1790000000000,
  "schoolId": null,
  "uploadCount": 15,
  "assetCount": 10,
  "storageBytes": 104857600,
  "fileTypes": [
    {"metric":"IMAGE","count":6},
    {"metric":"VIDEO","count":1},
    {"metric":"AUDIO","count":0},
    {"metric":"DOCUMENT","count":7},
    {"metric":"OTHER","count":1}
  ],
  "aiTurnCount": 20,
  "aiStatuses": [
    {"metric":"PENDING","count":1},
    {"metric":"COMPLETED","count":17},
    {"metric":"FAILED","count":2}
  ]
}
```

- 上传数量及分类：`file_upload.status IN (0,1)` 且关联 `file_asset.status=0`，包含尚未关联业务的有效草稿。重复上传记录分别计数。
- 分类按资产 MIME 判断：image/video/audio 前缀；PDF、Office、text 为 DOCUMENT；其余为 OTHER。
- 平台资产数量及容量：全部 `file_asset.status=0` 的去重资产，包括尚未清理且已无有效上传引用的资产。
- 学校资产数量及容量：只包含该校用户仍有有效上传引用的去重资产。同一资产校内只计一次，跨校共享时每校各计一次，因此各校容量之和不等于全平台容量。
- 如默认头像作为有效资产/上传记录保存，也按上述规则参与统计，不通过特殊 ID 暗中排除。
- 容量反映数据库记录的有效资产字节数，**不是 S3 实际账单、版本历史或全桶扫描结果**。
- AI 次数以 `ai_turn` 逻辑轮次计数，重试同一轮不新增次数。不统计 Token/费用。
- `fileTypes` 和 `aiStatuses` 固定返回全部分类，前端自行映射中文标签。

## 6. GET /runtime

```json
{
  "collectedAtMs": 1790000000000,
  "startedAtMs": 1789999940000,
  "uptimeMs": 60000,
  "heapUsedBytes": 134217728,
  "heapCommittedBytes": 268435456,
  "heapMaxBytes": 1073741824,
  "processCpuUsage": 0.12,
  "mysql": {"status":"UP","checkedAtMs":1790000000000},
  "redis": {"status":"DOWN","checkedAtMs":1790000000000},
  "requests": {
    "windowStartMs":1789999940000,
    "windowEndMs":1790000000000,
    "requestCount":100,
    "clientErrorCount":3,
    "serverErrorCount":2,
    "errorRate":0.05,
    "averageDurationMs":25.5,
    "minutes":[
      {"minuteStartMs":1789999980000,"requestCount":100,"clientErrorCount":3,"serverErrorCount":2,"averageDurationMs":25.5}
    ]
  }
}
```

- JVM 堆内存和进程 CPU；CPU 不可获取时为 `null`，前端显示“不可用”。
- MySQL 使用 `SELECT 1`；Redis 使用 PING；各检查最多等待 1 秒。
- `UP`：检查成功；`DOWN`：明确失败；`TIMEOUT`：超时、监控工作线程繁忙或被中断。
- 依赖失败仍返回剩余监控结果，不暴露异常详情。运行结果只在本实例内缓存 5 秒。
- 请求采集覆盖 `/api/**`，排除 `/api/admin/dashboard/runtime`，避免轮询本身抬高业务请求量。
- 按完成时间归入分钟桶；异步请求完成、异常或超时只记录一次。异步超时按 503 计数。
- 窗口为当前分钟加前 59 个自然分钟，启动不满窗口时从实际采集开始计。无请求的分钟补零。
- `errorRate=(4xx+5xx)/requestCount`；平均耗时为所有请求的加权平均；没有请求时均为 0。
- 数据仅属于当前应用实例，重启清空；没有跨实例聚合、历史持久化或告警。
- Redis 故障情况下，此接口自身可以降级；但现有登录鉴权仍依赖 Redis 会话，可能在进入 Controller 前拒绝请求。该接口不会绕过原有鉴权。

## 配置与部署

可选配置（已有默认值）：

```yaml
dl:
  statistics:
    cache-enabled: true
    user-time-offset: "+08:00"
```

环境变量分别为 `DL_STATISTICS_CACHE_ENABLED` 和 `DL_STATISTICS_USER_TIME_OFFSET`。

业务缓存先读本地，再读 Redis；Redis 访问等待上限 250 毫秒，失败后暂停访问 30 秒并回源数据库。
本地最多保留 256 个缓存项；Redis 值带有原始过期时间，读入本地不会重新延长其 TTL。
校验权限和学校有效性后才查缓存，缓存键包含版本、接口、学校及日期或排序维度。

已有数据库在部署前执行一次 [008_admin_dashboard.sql](migrations/008_admin_dashboard.sql)，仅新增统计查询索引。
新建数据库使用根目录 `db.sql`，已经包含这些索引；不要再重复执行 008。
本功能不新增业务表，不修改业务数据，也不会自动执行生产迁移。
MySQL DDL 会隐式提交，应安排适当的部署窗口。

业务查询由所属模块的公开统计服务提供，新模块 `dl-statistics` 负责聚合与鉴权，
`dl-boot` 已引入该模块，原有 Docker 多模块构建流程无需修改。

## 验证

新增测试覆盖权限与服务入口校验、学校筛选、空数据补零、北京时间跨日、个人/小组提交、
成绩发布状态、共享文件去重、学校分页、Redis 故障与缓存序列化、请求滑动窗口及异步完成计数。

```sh
mvn -pl dl-boot -am -Dtest=DashboardIntegrationTests,DashboardRuntimeTests,DashboardCacheTests,MapperConfigurationTests -Dsurefire.failIfNoSpecifiedTests=false test
```

接口集成测试使用 H2 MySQL 模式及隔离的测试表，不会连接部署数据库。
