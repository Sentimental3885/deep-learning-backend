# Deep Learning 后端接口文档

适用范围为学生端产品需求，以及支撑学生完成流程的教师、管理员操作。第 2–9 节为当前后端接口。产品需求见 [Web 课设需求文档](web课设需求文档.docx)。

## 1. 通用约定

- 接口前缀为 `/api`。学校列表、登录、找回密码发码和验证码重置密码公开访问。刷新和登出使用 `Authorization: Bearer <refreshToken>`，其余接口使用 `Authorization: Bearer <accessToken>`。JSON 请求使用 `Content-Type: application/json`。
- 每个受保护的请求由服务端识别当前用户。角色编码为 `0` 超级管理员、`1` 学校管理员、`2` 教师、`3` 学生。学校管理员限本校，教师限本人授课的开课实例，学生限本人已加入的开课实例、小组与个人资源。管理员的教务权限本身不授予访问学生私有笔记和 AI 会话的权限。
- 正常响应为 HTTP `200` 和 `{"code":0,"msg":"cga","data":null,"timestamp":1796601600000}`。`data` 为表格中的响应字段或对象，`timestamp` 为 Unix 毫秒。错误沿用 `code/msg/data/timestamp`，前端按 HTTP 状态和 `code` 处理。
- 设计中的分页列表默认 `page=1&size=20`，返回 `{items,total,page,size}`，每页最多 100 条。第 9 节 AI 列表使用独立的游标约定。实体 ID 为正整数。日期为 `YYYY-MM-DD`，时间点使用带时区的 ISO 8601，课表、周边界与截止日按 `Asia/Shanghai` 解释，周从周一开始。
- 已实现的常见错误包括 `40000` 参数无效、`40102` 访问令牌无效、`40103` 访问令牌过期、`40104` 刷新令牌无效、`40105` 会话失效、`40300` 权限不足和 `40301` 需先改密。设计中的资源不可见返回 `404`，重复写入或状态冲突返回 `409`。领域业务码以对应实现为准。

表格中请求字段直接列在请求列。没有请求体的写操作以 `—` 标识。表格响应列为 `data`。查询范围通过路径中的学期、开课、作业或小组 ID 和当前账号共同确定。

## 2. 认证与账号管理（现有）

| 方法与路径 | 调用者 | 请求 | 响应 |
| --- | --- | --- | --- |
| `GET /api/auth/schools` | 公开 | — | `[{id,schoolName}]` |
| `POST /api/auth/login` | 公开 | `{schoolId,stid,password}` | `{tokenType,accessToken,refreshToken,expiresIn,refreshExpiresIn,user}` |
| `POST /api/auth/forgot-password/code` | 公开 | `{schoolId,stid,email}` | `null`，展示响应的 msg |
| `POST /api/auth/reset-password` | 公开 | `{schoolId,stid,email,code,newPassword}` | `null`，重新登录 |
| `POST /api/auth/refresh` | 已登录 | Bearer 刷新令牌 | `{tokenType,accessToken,refreshToken,expiresIn,refreshExpiresIn}` |
| `POST /api/auth/logout` | 已登录 | Bearer 刷新令牌 | `null` |
| `GET /api/auth/me` | 已登录 | — | `{userId,schoolId,stid,role,mustChangePassword,name,majorName,clazzName,emailBound,nickname,avatarUploadId,avatarUrl}` |
| `GET /api/system/me/profile` | 本人 | — | 个人资料 |
| `PATCH /api/system/me/profile` | 本人 | `{nickname?,bio?,gender?}` | 更新后的个人资料 |
| `PUT /api/system/me/avatar` | 本人 | `{uploadId}` | 更新后的个人资料 |
| `DELETE /api/system/me/avatar` | 本人 | — | 恢复默认头像后的个人资料 |
| `GET /api/system/me/security` | 本人 | — | `{emailBound,maskedEmail}` |
| `POST /api/auth/email/bind/code` | 本人 | `{currentPassword,email}` | `null` |
| `POST /api/auth/email/bind` | 本人 | `{email,code}` | `null` |
| `POST /api/auth/email/change/old-code` | 本人 | `{currentPassword}` | `null` |
| `POST /api/auth/email/change/new-code` | 本人 | `{oldCode,email}` | `null` |
| `PUT /api/auth/email` | 本人 | `{email,code}` | `null` |
| `POST /api/auth/change-password` | 已登录 | `{currentPassword,newPassword}` | `null` |
| `POST /api/system/schools` | 超级管理员 | `{schoolName}` | `{id,schoolName}` |
| `PUT /api/system/schools/{schoolId}` | 超级管理员 | `{schoolName}` | `{id,schoolName}` |
| `POST /api/system/schools/{schoolId}/admins` | 超级管理员 | `{stid,temporaryPassword}` | 新建学校管理员的用户 ID |
| `GET /api/system/schools/{schoolId}/admins` | 超级管理员 | `page,size` | 该校管理员分页，含禁用账号，条目为 `{userId,stid,role,status,name,clazzId}`，后两项为空 |
| `POST /api/system/schools/{schoolId}/accounts` | 管理员 | `{stid,name,role,clazzId,temporaryPassword}` | 账号 ID |
| `POST /api/system/schools/{schoolId}/accounts/import` | 管理员 | 上述创建对象的 JSON 数组，1–100 条 | 账号 ID 数组，与请求顺序一致 |
| `POST /api/system/schools/{schoolId}/accounts/{userId}/reset-password` | 管理员 | `{temporaryPassword}` | `null` |
| `PATCH /api/system/schools/{schoolId}/accounts/{userId}/status` | 管理员 | `{status}`，`0` 正常，`1` 禁用 | `null` |

登录响应的 `data.user` 和 `GET /api/auth/me` 的 `data` 均返回教务资料。学生的 `name`、`majorName`、`clazzName` 分别为真实姓名、所在专业和班级名称。教师仅提供姓名，管理员无教务资料。缺失或不适用的字段返回 `null`。资料变更后调用 `/api/auth/me` 即可获取最新值。

`stid` 为学工号，登录失败返回 `40101`，频繁登录返回 `42900`。`user` 和 `/me` 的字段相同，令牌有效期单位为秒。刷新成功后替换整组令牌，旧刷新令牌失效。首次登录或管理员重置后按 `mustChangePassword` 进入改密流程，改密成功后重新登录。新密码和临时密码至少 12 个字符，UTF-8 最长 72 字节。账号创建支持教师、学生两种角色，学生须提供本校班级 ID，教师的 `clazzId` 为空。批量导入在一笔事务内完成。

学校名称必填，最多 128 个字符，保存时去除首尾空白。重名返回 `40910`，原名重复保存成功。改名保留学校 ID 和所有关联数据。学校不存在返回 `40405`。

学校管理员通过 `/admins` 单独创建，服务端固定角色为 `1`，首次登录须改密。学工号为 1–64 个字符，不能包含首尾空白，同校任意角色占用该学工号时返回 `40906`。查询按用户 ID 升序分页。普通 `/accounts` 创建和导入仍限师生。

### 个人资料和头像

四个接口返回同一结构 `{userId,schoolId,schoolName,stid,role,name,majorName,clazzName,title,gender,nickname,bio,avatarUploadId,avatarUrl,emailBound,maskedEmail}`。不适用的字段为 null。教务姓名、学工号、学校、班级、职称和角色只读，邮箱走独立验证流程。首次强制改密期间不能操作个人中心。

- PATCH 至少提交一项。未传或 null 保持原值。昵称最多 32 字，简介最多 255 字，空白字符串清空。性别仅师生可改，0 未知、1 男、2 女。管理账号可编辑昵称、简介及头像。
- 按第 3 节完成上传后，提交本人未关联的 uploadId。支持 JPEG、PNG、WebP，最多 2 MiB，宽高各不超过 2048 像素，建议上传前裁剪为正方形。重复设置当前头像和重复删除均安全。旧头像解除引用后可恢复为草稿。
- 登录响应的 `data.user`、`GET /api/auth/me` 和以上四个个人资料接口均返回 `avatarUploadId` 与 `avatarUrl`。默认头像 ID 为 `-1`，自定义头像 ID 为正数。直接将 `avatarUrl` 用作图片地址，无需附带登录令牌。
- 头像地址为有效期 2 小时的 S3 预签名链接。链接过期后重新请求 `GET /api/auth/me`，修改头像后立即使用响应中的新地址。旧链接在到期前仍可能有效，请勿记录或分享完整链接。
- 存储暂不可用或头像记录失效时，`avatarUrl` 可为空，前端显示占位图。也可携带登录令牌请求 `GET /api/files/{avatarUploadId}/download?contextType=AVATAR&contextId={userId}&preview=true` 重试，该接口返回的 `downloadUrl` 仍有效 5 分钟。
- 恢复默认头像使用 `DELETE /api/system/me/avatar`，不要向 PUT 接口提交 `-1`。数据库保留 NULL，未创建个人资料的账号也会返回默认头像。
- 后端首次生成默认头像地址时将内置的 `avatars/default.jpg` 条件写入私有 S3 对象 `system/avatars/default-<SHA256>.jpg`。部署账号需要该前缀的 PutObject 和 GetObject 权限。替换打包图片后重新部署即可切换默认头像。

### 忘记密码与验证码重置

1. 登录页的“忘记密码？”入口引导填写学校、学工号和已绑定邮箱。发码请求受理后展示返回的 `msg`，开始 60 秒倒计时。后台只向启用且信息匹配的账号发送验证码。未绑定、信息不匹配、已禁用、发码冷却或邮件投递失败时，公开响应相同。未绑定或无法收信时请联系学校管理员。
2. 提交相同身份信息、六位数字字符串 `code` 和 `newPassword`。前端先核对两次输入的新密码。密码长度至少 12 个字符，UTF-8 最多 72 字节。格式错误不消耗验证码。不能复用当前密码，若校验通过后发现复用，需重新发码。
3. 默认 5 分钟有效，输错 5 次作废。验证码仅限该校该账号、该邮箱、当前认证版本及重置用途。无效、过期、使用过或身份不匹配均返回 `40020`。公开申请和重置分别按 IP 限流，超限返回 `42900`。验证码密钥未配置或发送任务队列已满时返回 `50305`。
4. 成功后清空本地令牌并返回登录页。原访问和刷新令牌失效。账号不再需要首次改密。管理员设置临时密码仍使用学校账号管理接口，仍要求首次改密。

### 邮箱绑定与换绑

四种角色均可操作本人的邮箱，强制改密期间需先改密。登录摘要和 `/api/auth/me` 返回 `emailBound`。安全信息中的 `maskedEmail` 未绑定时为空，已绑定时形如 `a***@example.org`。邮箱去除首尾空白、转小写，在同校内唯一。

1. 首次绑定先调用 `bind/code` 验证当前密码并发码，再向 `bind` 提交相同邮箱和验证码。成功后保持登录并刷新安全信息。
2. 换绑先调用 `change/old-code`，验证码发往账号原邮箱。再调用 `change/new-code` 提交原邮箱验证码和新地址。校验通过后向新邮箱发码。最后用 PUT 提交新地址和新验证码。成功后清除本地令牌，所有设备重新登录。系统向原邮箱发送变更通知，通知失败不回滚已完成的换绑。
3. 验证码是六位数字字符串，保留前导零，默认 5 分钟有效，60 秒冷却，错误 5 次失效。全流程在同一会话内完成。新验证码输错可直接重试最后一步。原验证码验证成功即消费，若新邮箱占用、发码失败或需要重新发码，从原邮箱验证开始。无法访问原邮箱时请联系学校管理员。

常见业务码包括 `40101` 密码错误、`42900` 密码校验次数超限、`40020` 验证码错误或过期、`40021` 邮箱相同、`40940` 已绑定、`40941` 尚未绑定、`40942` 本校邮箱已占用、`40907` 账号状态已变化、`42901` 发码限流和 `50305` 邮箱验证暂不可用。

## 3. 文件上传与业务访问

| 状态 | 方法与路径 | 请求 | 响应 |
| --- | --- | --- | --- |
| 现有 | `POST /api/files/uploads` | `{originalFilename,sha256,fileSize,mimeType}`，文件大小为字节，SHA-256 为 64 位十六进制字符串 | `{needUpload,uploadId,sessionId,uploadUrl,uploadHeaders,expireAt}` |
| 现有 | `POST /api/files/uploads/{sessionId}/complete` | — | 上传记录 ID |
| 现有 | `DELETE /api/files/uploads/{sessionId}` | — | `null` |
| 现有 | `DELETE /api/files/uploads/drafts/{uploadId}` | — | `null`，只允许本人移除未被引用的上传记录 |
| 现有 | `GET /api/files/{uploadId}/download?contextType=...&contextId=...` | `contextType` 支持 `MATERIAL`、`SUBMISSION`、`GROUP_ARTIFACT` 和 `AVATAR`。`contextId` 分别为资料、正式提交、共享成果或本人用户 ID | `{filename,mimeType,fileSize,downloadUrl,expiresAt}` |

1. `needUpload=false` 时直接使用返回的 `uploadId`。否则按 `uploadHeaders` 的每个值向 `uploadUrl` 执行 `PUT`，请求体为文件字节。服务端返回的签名头包括内容类型、校验算法和 SHA-256 校验和。应用登录令牌仅用于应用域名。直传成功后调用确认接口。
2. 服务端确认对象大小、内容类型和校验和。对象不匹配返回 `42201`，已在确认返回 `40901`，已成功的确认可重试获得相同 `uploadId`。取消接口用于未完成的上传会话。
3. 发布资料、共享成果或正式提交时传入 `uploadId`，相应业务接口校验后建立关联。下载接口默认签发下载地址。传入 `preview=true` 时，PDF 和受支持的位图会以浏览器内嵌方式打开，其余类型仍以附件下载。签发前须验证该业务记录确实引用此文件，以及调用人仍有访问权。草稿移除和定时清理由文件模块处理。已绑定的正式材料按业务记录保留。

## 4. 教务、课程、资料和课表（已实现）

`termId` 表示学期，`courseId` 表示课程定义，`offeringId` 表示某学期的开课实例。同一课程可在多个学期开设。

| 方法与路径 | 调用者 | 请求 | 响应 |
| --- | --- | --- | --- |
| `GET /api/system/schools/{schoolId}/accounts` | 管理员 | `role,status,keyword,page,size` | 账号页，条目含 `userId,stid,name,role,clazzId,status` |
| `GET, POST /api/system/schools/{schoolId}/majors` | 管理员 | GET 分页，POST `{name}` | 专业页或新建专业 |
| `GET, POST /api/system/schools/{schoolId}/classes` | 管理员 | GET `majorId,page,size`，POST `{majorId,name,enrollmentYear}` | 班级页或新建班级 |
| `PUT /api/system/schools/{schoolId}/majors/{majorId}`、`PUT /api/system/schools/{schoolId}/classes/{clazzId}` | 管理员 | 对应创建字段 | 更新后的记录 |
| `GET, POST /api/academic/terms` | GET 校内用户，POST 管理员 | POST `{name,startDate,endDate,current}` | 学期列表或新建学期 |
| `PUT /api/academic/terms/{termId}` | 管理员 | `{name,startDate,endDate,current}` | 学期 |
| `GET, POST /api/academic/courses` | 管理员 | GET `keyword,page,size`，POST `{code,name,description}` | 课程页或新建课程 |
| `PUT /api/academic/courses/{courseId}` | 管理员 | `{code,name,description}` | 课程 |
| `GET, POST /api/academic/offerings` | 管理员 | GET `termId,page,size`，POST `{termId,courseId,teacherIds}` | 开课页或新建开课 |
| `PATCH /api/academic/offerings/{offeringId}` | 管理员 | `{teacherIds}` | 开课 |
| `PUT /api/academic/offerings/{offeringId}/join-code` | 授课教师 | `{enabled,expiresAt}`，启用时生成或更新课程码 | `{joinCode,enabled,expiresAt}` |
| `GET /api/academic/offerings/{offeringId}/enrollments` | 管理员、授课教师 | `keyword,page,size` | 选课学生页 |
| `POST /api/academic/enrollments` | 学生 | `{joinCode}` | `{offeringId,termId,enrolledAt,alreadyEnrolled}` |
| `GET /api/academic/my-offerings` | 学生、教师 | `termId,page,size` | 选课或授课课程页，条目含 `id,courseName,termId,termName,teachers`，学生另含 `pendingAssignmentCount` |
| `GET /api/academic/offerings/{offeringId}` | 课程成员、管理员 | — | 开课详情 |
| `GET, PUT /api/academic/offerings/{offeringId}/schedule` | 管理员、授课教师 | PUT `{slots:[{dayOfWeek,startSection,endSection,startWeek,endWeek,weekPattern,classroom}]}` | 该开课的排课规则 |
| `GET /api/academic/my-timetable` | 学生 | `termId,weekStart` | `{termId,weekStart,days}`，排课项含课程名、教室、节次、时间和所属开课 ID |
| `GET, POST /api/academic/offerings/{offeringId}/materials` | GET 课程成员，POST 授课教师 | GET `type,page,size`，POST `{type,title,description,teachingWeek,uploadIds,questionCount,knowledgePoints}` | 资料页或新建草稿 |
| `GET, PUT /api/academic/offerings/{offeringId}/materials/{materialId}` | GET 课程成员，PUT 授课教师 | PUT 使用创建字段 | 资料详情，含可访问附件 |
| `PATCH /api/academic/offerings/{offeringId}/materials/{materialId}/visibility` | 授课教师 | `{published}` | 更新后的资料 |

同一学生重复使用有效课程码只返回原选课记录。无效、禁用、过期或其他学校的课程码应返回可处理的原因。课表按学期和指定周过滤，`weekPattern` 为 `ALL`、`ODD` 或 `EVEN`，同周无排课返回空项。“本周”由前端传入当地周一，返回课程时保留所选学期。资料类型为 `SYLLABUS`、`SLIDES`、`QUESTION_BANK`。学生仅看已发布的资料，课程大纲支持简介与附件，PPT 按教学周组织，题库中的题集返回题量与知识点范围。

## 5. 作业发布、批改与反馈

个人作业和小组作业共用发布、批改和反馈接口。创建后锁定作业类型，发布后锁定作业和评分的对应编辑操作。小组正式提交通过第 6 节总提交接口完成。

| 方法与路径 | 调用者 | 请求 | 响应 |
| --- | --- | --- | --- |
| `GET /api/academic/offerings/{offeringId}/assignments` | 课程成员 | `type,page,size` | 作业页，条目含 `id,title,type,dueAt,submissionStatus,feedbackAvailable,groupSummary` 中适用的字段 |
| `POST /api/academic/offerings/{offeringId}/assignments`、`PUT /api/academic/offerings/{offeringId}/assignments/{assignmentId}` | 授课教师 | `{type,title,requirements,submissionInstructions,gradingInstructions,dueAt,maxScore}` | 作业详情 |
| `GET /api/academic/offerings/{offeringId}/assignments/{assignmentId}` | 课程成员 | — | 作业详情，含适用的提交状态与权限 |
| `POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/publish` | 授课教师 | — | 已发布作业 |
| `GET /api/academic/offerings/{offeringId}/assignments/{assignmentId}/my-submission` | 学生 | — | 本人或本组正式提交，未提交时返回 `null` |
| `POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/my-submission` | 学生 | `{clientRequestId,description,uploadIds}` | 正式个人提交 |
| `GET /api/academic/offerings/{offeringId}/assignments/{assignmentId}/submissions`、`GET /api/academic/offerings/{offeringId}/assignments/{assignmentId}/submissions/{submissionId}` | 授课教师 | 列表支持 `page,size` | 正式提交页或详情，含提交对象、附件及评分状态 |
| `PUT /api/academic/offerings/{offeringId}/assignments/{assignmentId}/submissions/{submissionId}/grade` | 授课教师 | `{score,comment}` | 评分草稿 |
| `POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/submissions/{submissionId}/grade/publish` | 授课教师 | — | 已发布评分 |
| `GET /api/academic/offerings/{offeringId}/assignments/{assignmentId}/my-feedback` | 学生 | — | `{submissionId,score,maxScore,comment,publishedAt}`，未发布时返回 `null` |

作业类型为 `INDIVIDUAL` 或 `GROUP`。个人列表分别显示 `NOT_SUBMITTED`、`SUBMITTED` 和 `GRADED`。提交包含 `id,assignmentId,submitterUserId,groupId,description,attachments,submittedAt`。说明与附件至少提供一项，最多 3 个附件，支持 PDF、Office、ZIP 和图片，单文件默认上限按原型暂定为 20 MB。服务端只接受未截止且已发布的作业。重试用同一 UUID `clientRequestId`，内容一致时复用原结果，内容冲突时返回 `409`。每个作业的个人或小组仅有一份正式提交，未发布评分仅教师可见。评分发布后，首页、作业详情和通知读取同一份反馈。

## 6. 小组分工、共享空间与总提交

| 方法与路径 | 调用者 | 请求 | 响应 |
| --- | --- | --- | --- |
| `GET, POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups` | 授课教师 | POST `{name}` | 分组列表或新小组 |
| `PUT /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/members/{userId}` | 授课教师 | —，添加本课程学生 | 小组摘要 |
| `GET /api/academic/offerings/{offeringId}/assignments/{assignmentId}/my-group` | 学生 | — | `{id,name,leaderUserId,members,completedTasks,totalTasks,submissionStatus}`，未分组时为 `null` |
| `GET, POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/tasks` | GET 同组成员及授课教师，POST 组长及授课教师 | POST `{title,assigneeUserId}` | 任务列表或任务 |
| `PATCH /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/tasks/{taskId}/assignee` | 组长 | `{assigneeUserId}`，必须为本组成员 | 任务 |
| `PATCH /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/tasks/{taskId}/status` | 任务负责人 | `{status}` 为 `PENDING` 或 `COMPLETED` | 任务 |
| `PUT /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/leader` | 现任组长 | `{newLeaderUserId}`，必须为本组成员 | 更新后的小组摘要 |
| `GET, POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/artifacts` | 同组成员 | GET 分页，POST `{taskId,uploadId}`，任务须由本人负责 | 共享成果页或成果，含 `id,taskId,uploaderUserId,attachment,createdAt` |
| `DELETE /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/artifacts/{artifactId}` | 上传者本人或现任组长，须在本组 | 无请求体，`artifactId` 取共享成果的 `id` | 成功返回 200，`data=null`。普通组员移除他人成果返回 403，跨组或成果不存在返回 404，已被正式提交引用返回 409（`40910`） |
| `GET, POST /api/academic/offerings/{offeringId}/assignments/{assignmentId}/groups/{groupId}/submission` | GET 同组成员，POST 现任组长 | POST `{clientRequestId,description,uploadIds,artifactIds}`，可从本组共享成果选择最终附件 | 同一份小组正式提交，未提交时 GET 返回 `null` |

移除后，该成果从共享列表消失，不能再用该成果 ID 申请下载。未被其他业务引用的上传记录恢复为上传者的草稿，移除操作不删除原始文件，也不影响其他业务引用。

第一个入组成员在同一事务中成为组长。同一学生每项作业只能加入一个小组，正式提交后锁定成员名单。移交后原组长仍能查看提交，组长权限立即更新。任务改派后状态恢复为 `PENDING`。共享成果和分工进度独立于正式提交。快捷总提交和正式提交页调用同一接口，对 `uploadIds` 和选中的 `artifactIds` 合计应用第 5 节附件规则。全组共享正式提交和已发布的评分。跨组查看成果、任务或文件返回 `404`。

## 7. 学习乐园与学习中心

| 方法与路径 | 请求 | 响应 |
| --- | --- | --- |
| `GET /api/learning/home` | `weekStart` | `{weekStart,days,counts,upcomingAssignments,todos,recentFeedback}` |
| `GET /api/search` | `q,type,page,size`，类型为 `COURSE` 或 `ASSIGNMENT`，省略时查两种 | 条目含 `type,id,title,offeringId,assignmentId` 中适用的跳转字段 |
| `GET /api/learning/calendar` | `weekStart` | 7 天的 `[{date,capacityMinutes,plannedMinutes,overCapacity,plans,assignmentDeadlines}]` |
| `POST /api/learning/plans` | `{title,date,estimatedMinutes}` | 新计划 |
| `GET, PUT /api/learning/day-capacity` | PUT `{weekdayMinutes,weekendMinutes}` | 当前容量配置 |
| `GET, POST /api/learning/todos` | GET `page,size`，POST `{content}` | 待办页另含 `incompleteCount`，POST 返回新待办 |
| `PATCH /api/learning/todos/{todoId}` | `{completed}` | `{todo,incompleteCount}` |
| `GET, POST /api/learning/notebooks` | GET `page,size`，POST `{offeringId}` | 笔记本页或笔记本，含 `id,offeringId,courseName,noteCount` |
| `GET, POST /api/learning/notebooks/{notebookId}/notes` | GET 分页，POST `{title,content}` | 笔记目录页或笔记详情 |
| `GET, PUT /api/learning/notebooks/{notebookId}/notes/{noteId}` | PUT `{title,content,starred,version}` | `{id,title,content,starred,version,updatedAt}`，版本冲突返回 `409` |

以上接口使用学生身份。首页的 `days` 提供每日截止数，`counts` 含 `pendingSubmission,nearDeadline,graded,incompleteTodo`。临近截止按时间升序，默认取未来 7 天内未提交的作业。每条作业给出 `offeringId,assignmentId,type,groupId,submissionStatus` 中适用的字段，前端据此进入个人提交或小组分工。最近反馈以发布时间排序，可跳转至本人或本组的正式提交和反馈。首页和学习中心读取同一份个人待办，首页最多展示 10 条。

计划日历的容量按工作日和周末配置，默认分别为 120 和 180 分钟，允许配置 0–1440 分钟。容量只合计本人计划用时，课程截止独立展示。每个学生在每个开课实例下只有一个笔记本，重复创建返回现有笔记本。笔记正文保存源内容，编辑、源码、阅读、双栏以及目录和大纲切换由前端处理，切换笔记或返回前提交更新。提交失败时前端保留表单和正文，供用户重试。

## 8. 课程答疑、论坛和通知

| 方法与路径 | 调用者 | 请求 | 响应 |
| --- | --- | --- | --- |
| `GET, POST /api/academic/offerings/{offeringId}/questions` | GET 课程成员，POST 学生 | GET `status,page,size`，POST `{title,description}` | 问题页或新问题 |
| `GET /api/academic/offerings/{offeringId}/questions/{questionId}` | 课程成员 | — | `{id,title,description,authorName,status,reply,createdAt}` |
| `PUT /api/academic/offerings/{offeringId}/questions/{questionId}/reply` | 授课教师 | `{content}` | 已回复的问题 |
| `GET, POST /api/academic/offerings/{offeringId}/faqs`、`PUT /api/academic/offerings/{offeringId}/faqs/{faqId}` | GET 课程成员，写入为授课教师 | 写入 `{title,answer,sortOrder}` | 常见答疑列表或条目 |
| `GET, POST /api/forum/categories` | GET 校内用户，POST 管理员 | POST `{name}` | 分类列表或新分类 |
| `GET, POST /api/forum/posts` | GET 校内用户，POST 管理员 | GET `categoryId,page,size`，POST `{categoryId,title,content}` | 论坛帖子页或新帖子 |
| `GET /api/forum/posts/{postId}` | 校内用户 | — | 帖子详情 |
| `GET /api/notifications` | 已登录 | `unreadOnly,page,size` | 通知页，条目含 `id,type,title,readAt,createdAt,target` |
| `GET /api/notifications/unread-count` | 已登录 | — | `{unreadCount}` |
| `PUT /api/notifications/{notificationId}/read` | 通知接收人 | — | `{id,readAt}` |
| `PUT /api/notifications/read-all` | 已登录 | — | `{unreadCount}` |

学生提问后状态为 `PENDING`，教师回复后为 `ANSWERED`，同问题的回复通知定位到原问题。评分发布通知面向个人提交者或当次发布时的小组成员。通知类型为 `QUESTION_REPLIED`、`GRADE_PUBLISHED`，`target` 按类型返回 `offeringId,questionId,assignmentId,submissionId` 中适用的字段。通知只对接收人可见，业务跳转仍检查资源权限。重复提交相同发布动作时复用原通知。

## 9. AI 学习助手（已实现）

仅学生可调用，历史按当前登录学生隔离。请求和返回采用文本问答。一条记录包括一条用户问题及其对应的助手回复。

| 方法与路径 | 请求 | 响应 |
| --- | --- | --- |
| `GET /api/ai/quick-prompts` | — | 快捷提问字符串数组，点击后由前端填入输入框 |
| `POST /api/ai/conversations` | 无请求体 | `{id,title,createdAt,updatedAt}`，初始标题为“新对话”，首个问题生成会话标题 |
| `GET /api/ai/conversations` | `beforeId,limit` | `{items,nextBeforeId}`，会话按创建 ID 倒序 |
| `GET /api/ai/conversations/{conversationId}/messages` | `beforeId,limit` | `{items,nextBeforeId}`，每页按消息 ID 正序，加载旧页后插入列表顶部 |
| `POST /api/ai/conversations/{conversationId}/messages` | `{clientRequestId,content}` | `{id,clientRequestId,question,answer,model,status,createdAt,updatedAt}` |

首次加载省略 `beforeId`，后续使用上一页的 `nextBeforeId`，为 `null` 时读完。默认 20 条，允许 1–50 条。未生成回复时 `answer`、`model` 为 `null`。历史中的状态为 `PENDING`、`COMPLETED`、`FAILED`。访问其他学生的会话与访问不存在的 ID 均返回 `40404`。

每次新问题由前端生成一个 UUID，`content` 非空且最多 4,000 个 UTF-16 代码单元。

```json
{
  "clientRequestId": "3a45a882-fae2-4f69-9a37-9e0eca9a03cd",
  "content": "请帮我理解 HTTP 缓存的基本原理。"
}
```

每个会话同时生成一条回复。请求超时或失败后，保留输入和 UUID 重试。同一 UUID 对应相同问题时，已成功的请求直接返回历史结果，已失败的请求重新生成，问题和回复各保存一份。已有请求处理中返回 `40908`，同一 UUID 用于不同内容返回 `40909`。同一会话上下文按配置读取此前已完成的最近若干轮，完整历史保存在数据库中。

| HTTP / 业务码 | 含义 |
| --- | --- |
| `400 / 40000` | 消息内容、UUID 或分页参数有误 |
| `404 / 40404` | 会话不存在或不可见 |
| `409 / 40908` | 会话正在生成回复，稍后刷新历史或重试 |
| `409 / 40909` | 请求 UUID 与题目不匹配 |
| `502 / 50200` | DeepSeek 请求或响应异常 |
| `503 / 50302` | 缺少服务端 DeepSeek API Key |
| `503 / 50303` | DeepSeek 限流，稍后用同一 UUID 重试 |
| `504 / 50400` | DeepSeek 请求超时，用同一 UUID 重试 |

### DeepSeek 配置与库表

配置位于 `dl.ai.deepseek`，`application.yaml` 从运行环境读取下列变量。API Key 只在服务端配置。文件 [.env.example](../.env.example) 提供变量样例，启动进程须实际注入变量。

| 环境变量 | 对应配置 | 默认值与用途 |
| --- | --- | --- |
| `DEEPSEEK_API_KEY` | `api-key` | 空。用于调用服务商，留空时其他模块及历史接口仍可访问 |
| `DEEPSEEK_MODEL` | `model` | `deepseek-flash`，可改为账号支持的模型 ID |
| `DEEPSEEK_BASE_URL` | `base-url` | `https://api.deepseek.com`，客户端在后面追加 `/chat/completions`。使用 HTTPS，本机测试允许 HTTP |
| `DEEPSEEK_CONNECT_TIMEOUT` | `connect-timeout` | `5s` |
| `DEEPSEEK_REQUEST_TIMEOUT` | `request-timeout` | `60s`，至少等于连接超时，最长 10 分钟 |
| `DEEPSEEK_MAX_OUTPUT_TOKENS` | `max-output-tokens` | `2048`，实际可用上限受模型限制 |
| `DEEPSEEK_CONTEXT_TURNS` | `context-turns` | `12`，允许 0–50，设为 0 时每次只传系统提示和本轮问题 |

后端使用 DeepSeek Chat Completions 的非流式文本接口，关闭思考模式，保存助手正文。请求发送已选取的会话上下文。参考 [DeepSeek Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/)。

空库执行 [db.sql](../db.sql)，其中已包含账号认证字段和 AI 会话表。已有库缺少 AI 会话表时，执行一次 [002_ai_conversations.sql](migrations/002_ai_conversations.sql) 进行升级。会话历史保留周期待产品确认，当前实现持续保存。

## 10. 联调顺序与需求边界

1. **认证、课程、资料与课表**。创建并启用师生账号，学生改密后登录。管理员安排学期和开课，教师发放课程码并发布资料。学生加入后在对应学期查到课程和周课表，可访问大纲、课件和题集范围。
2. **个人作业与评分**。教师发布作业，学生从课程和首页进入同一份作业，上传并确认附件后正式提交。验证重复请求返回原结果，作业与首页统计同步，评分发布前后可见性正确，通知可跳转反馈。
3. **小组协作**。分组、建任务、调整分工、上传阶段成果、移交组长，再由新组长提交，教师批改并发布。普通成员看到同一份正式材料和成绩，用另一个小组验证跨组文件不可读。
4. **学习中心与互动**。保存个人计划与容量、添加并勾选待办、建立及编辑课程笔记。检查两处待办一致，课程截止独立展示，教师回复后通知准确定位，论坛可读取帖子与分类。
5. **AI 助手**。用快捷问题开启新会话，继续追问后从历史恢复，验证同 UUID 的错误重试与成功重放，并用第二个学生验证会话隔离。

文档未明确的迟交与重交方式、评分修订、学生自助分组、课程问题的进一步可见范围、论坛学生发帖和评论、题库答题与自动计分、外刊学习助手，以及 AI 历史保留周期，仍需产品确认。搜索范围和论坛管理员录入是当前联调设计。


## 11. 超级管理员系统总览

以下接口全部仅限 `SUPER_ADMIN`。

| 接口 | 功能 |
| --- | --- |
| `GET /api/admin/dashboard/overview` | 核心指标，支持学校筛选 |
| `GET /api/admin/dashboard/trends` | 按北京时间分日的业务趋势 |
| `GET /api/admin/dashboard/distributions` | 用户、作业和批改状态分布 |
| `GET /api/admin/dashboard/schools` | 学校业务规模排行与分页 |
| `GET /api/admin/dashboard/resources` | 文件容量和 AI 使用统计 |
| `GET /api/admin/dashboard/runtime` | JVM、依赖健康与请求监控 |

字段、统计口径、分页与筛选、响应示例、监控窗口及部署步骤见 [超级管理员仪表盘接口](admin-dashboard-api.md)。已有数据库需执行一次 [008_admin_dashboard.sql](migrations/008_admin_dashboard.sql)，新库 `db.sql` 已包含对应索引。
