# Docker Compose 部署

在安装了 Docker Engine 和 Docker Compose 的主机上，从仓库根目录执行以下步骤。镜像会在容器内使用 Maven 和 Java 21 构建。

## 首次启动

1. 将根目录的 [.env.example](../.env.example) 复制为 `.env`。填写 `DL_MYSQL_PASSWORD`、`DL_MYSQL_ROOT_PASSWORD` 和 `DL_REDIS_PASSWORD`，给每项使用独立的随机密码。保留 `DL_MYSQL_USERNAME=dl_app`，后端使用该数据库账号。Compose 优先读取当前 Shell 中的同名环境变量，部署前请检查这些变量与 `.env` 的取值是否一致。
2. 为 `DL_AUTH_JWT_SECRET` 生成至少 32 个随机字节并使用 Base64 编码，例如 `openssl rand -base64 32`。更新应用时保留该值，避免使已有令牌失效。
3. 根据需要填写 `DL_AMAZON_BUCKET`、`DL_AMAZON_REGION` 和 `DEEPSEEK_API_KEY`。使用 S3 静态凭据时，同时填写 `DL_AMAZON_ACCESS_KEY_ID` 和 `DL_AMAZON_SECRET_ACCESS_KEY`。使用 AWS 工作负载身份时，让容器能够访问相应的凭据提供方。浏览器直传需要在 S3 桶的 CORS 中允许前端来源发起 `PUT` 和 `GET`。
4. 如需自动创建首个超级管理员，先按[初始化超级管理员](#初始化超级管理员)填写 `.env`，再校验配置并启动。

```sh
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

后端默认通过 `http://127.0.0.1:8080` 访问。修改 `DL_BACKEND_PORT` 可以避开宿主机端口冲突。需要从另一台机器直连时，可将 `DL_BACKEND_BIND` 设为 `0.0.0.0`。公网部署可由宿主机的 HTTPS 反向代理转发到默认监听地址。MySQL 和 Redis 使用 Compose 内部网络，分别将数据写入 `mysql-data` 和 `redis-data`，Redis 开启 AOF 持久化。

MySQL 首次使用空数据卷时创建 `DL_MYSQL_DATABASE` 指定的库，并执行 [db.sql](../db.sql)。该脚本已包含 001–007 的表结构。MySQL 完成初始化且 Redis 可以通过认证后，Compose 才启动后端。对已有数据库，请先备份，再根据实际表结构补齐缺失的 [迁移](migrations/)，应用的启停和重建可以复用现有数据卷。

### 个人资料和头像

复用 007 的 user_profile 表，无需新增迁移。头像关联使用 avatar_upload_id，旧师生表的 avatar 字段不参与读写。后端必须能读取 S3 中的已确认文件以验证图片，浏览器使用短期签名链接展示头像。部署后用测试账号完成一次上传、绑定、预览和恢复默认，确认 S3 读取权限和预览地址可达。

### 邮箱验证码

已完成 006 的存量库单独执行一次 [007 账号安全迁移](migrations/007_account_security.sql)。原账号无需回填邮箱或个人资料。新库直接使用 db.sql，勿重复运行迁移。

在环境变量中设置以下参数，Compose 已转发这些配置。

- `DL_MAIL_HOST`、`DL_MAIL_USERNAME`、`DL_MAIL_PASSWORD`、`DL_MAIL_FROM` 分别填写 SMTP 主机、登录名、授权码和服务商允许的发件邮箱。请勿提交真实凭据。
- 默认使用 465 端口和隐式 TLS。使用 587 端口时同时设置 `DL_MAIL_PORT=587`、`DL_MAIL_SSL=false` 和 `DL_MAIL_STARTTLS=true`。两种加密方式只能选择一种。
- `DL_EMAIL_CODE_SECRET` 使用独立的随机密钥，例如用 `openssl rand -base64 32` 生成。多实例共用，轮换后旧验证码失效。留空时原有登录仍然可用，验证码服务拒绝调用。

部署前先升级到 007。登录和个人摘要查询已读取邮箱绑定状态。已登录用户可以使用[邮箱绑定与换绑接口](api.md#邮箱绑定与换绑)。[忘记密码](api.md#忘记密码与验证码重置)无需登录，发码申请由进程内有界线程池异步处理。受理成功不保证邮件送达，服务重启时未完成的请求需重新申请。联调时检查实际收件及后台发信失败日志。

验证码按用途、学校、用户 ID、认证版本和目标邮箱隔离，绑定与换绑额外校验登录会话。EmailVerificationService.send 发送邮件，verifyAndConsume 原子校验并消费。账号更新在事务内检查版本和有效状态，并写入安全操作日志。

默认六位数字，300 秒有效，60 秒冷却，累计错误 5 次失效。跨用途共用邮箱和 IP 的一小时计数窗口，分别上限 10、30 次。发送失败解除本次冷却并撤销本次验证码，保留小时计数。参数对应 `dl.email-code` 下的 `ttl-seconds`、`cooldown-seconds`、`attempts`、`email-hourly-limit`、`ip-hourly-limit`。Redis 脚本使用单机多键操作。设置 `DL_EMAIL_TEST_REDIS_PORT` 指向本机隔离、免密 Redis 后执行 Maven test 可启用验证码集成测试。邮件测试不会外发邮件。

### 使用已有的 MySQL 或 Redis

外部 MySQL 使用完整的 `DL_MYSQL_URL` 和已有库的账号密码。外部 Redis 配置 `DL_REDIS_HOST`、`DL_REDIS_PORT` 和 `DL_REDIS_PASSWORD`，使用 TLS 时将 `DL_REDIS_SSL_ENABLED` 设为 `true`。连接地址需要能从容器内访问。

两者均在外部时，使用 `docker compose up -d --build --no-deps backend`。只将其中一项放在外部时，先执行 `docker compose up -d --wait mysql` 或 `docker compose up -d --wait redis` 启动所需的容器依赖，再用上述 `--no-deps` 命令启动后端。

## 初始化超级管理员

默认关闭。首次部署或已有数据库缺少超级管理员时，在 `.env` 中设置以下变量。将密码项填为独立的随机临时密码，留空会导致首次创建失败。可用 `openssl rand -base64 24` 生成。

```dotenv
DL_INIT_ADMIN_ENABLED=true
DL_INIT_ADMIN_SCHOOL=演示学校
DL_INIT_ADMIN_STID=admin
DL_INIT_ADMIN_PASSWORD=
```

学校名称最多 128 个字符，学工号最多 64 个字符，两者都不能为空或带首尾空白。密码至少 12 个字符，UTF-8 编码最多 72 字节。使用 IDE 或直接运行 JAR 时，将这四项设为进程环境变量。仅在仓库根目录放置 `.env` 不会让 Java 自动读取它。

后端启动时检查全库。已有超级管理员（含禁用账号）时直接跳过，不修改密码、状态或学校。否则复用同名学校或自动建校，创建 `role=0` 的账号并保存 BCrypt 哈希。学校是登录时的归属信息，超级管理员可跨校管理。配置无效或本校学工号已占用时，初始化事务回滚且后端启动失败。修正配置后重新创建后端容器，已有账号不会被提权。

1. 执行首次启动命令。已部署当前版本时可执行 `docker compose up -d --no-deps backend` 应用配置。
2. 用 `GET /api/auth/schools` 查询学校 ID，向 `POST /api/auth/login` 提交 `schoolId`、`stid` 和临时密码 `password`。确认 `data.user.role` 为 `0` 且 `mustChangePassword` 为 `true`。
3. 用访问令牌调用 `POST /api/auth/change-password`，提交 `currentPassword` 和 `newPassword`，然后使用新密码重新登录。详见[认证接口](api.md)。
4. 将 `DL_INIT_ADMIN_ENABLED` 改回 `false`，清空 `DL_INIT_ADMIN_PASSWORD`，同时清理 Shell 中的同名变量。执行 `docker compose up -d --no-deps --force-recreate backend`，从容器环境中移除临时密码。不要提交 `.env`。

## 创建学校和学校管理员

超级管理员改密并重新登录后，先通过 `GET /api/auth/schools` 查找学校。已有学校直接复用其 ID，缺少时调用 `POST /api/system/schools` 创建并读取 `data.id`。通过 `GET /api/system/schools/{schoolId}/admins` 确认管理员列表，再用同一路径的 POST 接口创建账号。新管理员首次登录须改密。详见[账号管理接口](api.md#2-认证与账号管理现有)。

### 新库手动初始化学校管理员（可选）

新库建表后，使用已安装 `bcrypt` 包的 Python 3 在可信机器上生成临时密码的 BCrypt 哈希。建议临时密码使用至少 12 个字符，最多 72 个 UTF-8 字节。

```sh
python3 -c 'import bcrypt, getpass; password = getpass.getpass("Temporary password: ").encode(); print(bcrypt.hashpw(password, bcrypt.gensalt(rounds=12, prefix=b"2a")).decode())'
```

对于 Compose 内置的 MySQL，可在交互终端中执行 `docker compose exec mysql sh -ec 'exec mysql --user="$MYSQL_USER" --password "$MYSQL_DATABASE"'`，按提示输入 `DL_MYSQL_PASSWORD`。替换下方的学校名称、管理员学工号和哈希，再执行 SQL。`role=1` 为学校管理员，`must_change_password=1` 要求首次登录后改密。

```sql
START TRANSACTION;
INSERT INTO school (school_name) VALUES ('演示学校');
SET @school_id = LAST_INSERT_ID();
INSERT INTO `user` (school_id, stid, password_hash, role, must_change_password)
VALUES (@school_id, 'school-admin', '<BCrypt 哈希>', 1, 1);
COMMIT;
```

如果学校已存在，查询该学校的 `id` 并赋给 `@school_id`，从创建账号开始执行。首次改密使用 `POST /api/auth/change-password`，新密码至少 12 个字符。

## 验收

1. 查看 `docker compose ps` 和 `docker compose logs --tail=100 backend`，确认数据库依赖健康且后端完成启动。
2. 请求 `GET /api/auth/schools`，确认业务响应成功，且初始化后能列出该学校。使用学校 ID 和管理员学工号登录，改密后用新密码重新登录，再以刷新令牌作为 Bearer Token 调用 `POST /api/auth/refresh`，确认 Redis 会话可用。 [认证接口](api.md)
3. 在验收环境用 `docker compose up -d --force-recreate` 重建容器，启动后确认学校仍存在，并用重建前尚未使用的刷新令牌验证 Redis 会话仍可刷新。刷新成功后应保存返回的新令牌。
4. 配置 S3 后，以有业务权限的账号上传文件、确认上传、关联资料或作业并下载。配置 DeepSeek 后，以学生账号发送一条对话消息并检查会话历史。 [接口文档](api.md)

## 更新、备份与恢复

更新代码后执行 `docker compose up -d --build`。涉及表结构变更时，先停止后端、备份目标库、执行缺失迁移，再启动新版本。外部依赖部署继续使用 `--no-deps backend`。常规停止使用 `docker compose down`，它会保留命名卷。附加 `-v` 会删除 Compose 管理的 MySQL 和 Redis 数据卷。

下面的备份和恢复命令适用于部署主机的 POSIX Shell 和 Compose 内置的 MySQL。在 PowerShell 环境中执行启动、查看状态等 Compose 命令时可直接使用相同命令。

```sh
umask 077
mkdir -p backups
backup="backups/dl-$(date +%Y%m%d-%H%M%S).sql"
docker compose exec -T mysql sh -ec '
  export MYSQL_PWD="$MYSQL_PASSWORD"
  exec mysqldump --single-transaction --quick --no-tablespaces --set-gtid-purged=OFF \
    --user="$MYSQL_USER" "$MYSQL_DATABASE"
' > "$backup.tmp" && mv "$backup.tmp" "$backup"
```

在独立的恢复环境中先验证备份。还原到原部署会用备份覆盖目标库中的表，执行前确认目标和备份文件。以下示例假定 `backup` 已指向待恢复的文件。

```sh
docker compose stop backend
docker compose exec -T mysql sh -ec '
  export MYSQL_PWD="$MYSQL_PASSWORD"
  exec mysql --user="$MYSQL_USER" "$MYSQL_DATABASE"
' < "$backup" && docker compose up -d backend
```

对象文件保存在 S3，应按该桶的保留和备份策略管理。Redis 会话通过独立数据卷持久化，MySQL 的 SQL 备份只包含关系数据。
