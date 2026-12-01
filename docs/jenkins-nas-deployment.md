# 飞牛 NAS Jenkins 部署指南

本文档用于将 `git@github.com:beishan/aibook.git` 的所选分支部署到飞牛 NAS
上的 Docker。Jenkins 本身也运行在该 NAS 的 Docker 中，并且已经能够执行
`docker` 命令和通过 SSH 拉取 GitHub 仓库。

## 一、部署结构

Jenkins Pipeline 会完成以下工作：

1. 从 GitHub 检出本次选择的发版分支，默认是 `main`。
2. 运行后端测试。
3. 构建带 Jenkins 构建号和 Git 提交号的前后端镜像。
4. 使用 Docker Compose 更新服务。
5. 检查全部容器及局域网访问地址。
6. 部署失败时恢复上一版本前后端镜像。

数据库与文件备份由系统设置中的“数据备份”任务独立运行，不在部署前同步执行。

生产容器如下：

| 容器 | 用途 | 默认对外端口 |
|---|---|---:|
| `aibook-frontend` | Web 前端与 API 反向代理 | `8291` |
| `aibook-backend` | Spring Boot API | `8292` |
| `aibook-postgres` | PostgreSQL 16 | 不对外暴露 |

书籍元数据刮削结果缓存在后端进程内，使用 Caffeine 保存 7 天且最多保留
10,000 条。后端重启会清空缓存，但不会影响 PostgreSQL 中的书籍数据。

## 二、Jenkins 前置条件

你现有的 Jenkins 已经成功部署过其他 Docker 项目，通常只需确认：

```bash
git --version
docker version
docker compose version
curl --version
```

如果 `docker compose version` 不可用，部署脚本也会尝试旧命令
`docker-compose`。

后端测试和正式构建都在 `maven:3.9-eclipse-temurin-21` 镜像内运行，因此
Jenkins 容器不需要额外安装 Maven 或 Java 21，也不会受 Jenkins 自身 Java
版本影响。

Jenkins 容器需要能够控制 NAS 的 Docker。常见做法是挂载：

```text
/var/run/docker.sock:/var/run/docker.sock
```

该挂载具有很高权限，只应允许可信 Jenkins 管理员使用。

## 三、创建 NAS 数据目录

在飞牛 NAS 上创建主书籍目录，例如：

```text
/vol1/docker/aibook/books
```

不同飞牛 NAS 的存储路径可能不同，应以文件管理器显示的真实绝对路径为准。
`BOOKS_PATH` 是 Docker 宿主机路径，不是 Jenkins 容器内路径。主目录固定映射
到容器内的 `/scanfolder`。

后端以非 root 用户运行。为避免依赖容器 UID，部署使用书库目录的宿主机用户组
GID 授权。先查询目录的数字 GID：

```bash
stat -c '%g' /vol1/docker/aibook/books
```

将输出填写到生产环境文件的 `BOOKS_GID`，然后授予该组递归读取和目录进入
权限，并让以后新增的内容继承权限：

```bash
sudo setfacl -R -m g:BOOKS_GID:rX,m::rX /vol1/docker/aibook/books
sudo setfacl -m d:g:BOOKS_GID:rX,d:m::rX /vol1/docker/aibook/books
```

把命令中的 `BOOKS_GID` 替换为实际数字，例如 `1001`。如果应用需要修改书库
原文件，可将 `rX` 改成 `rwX`；仅扫描和阅读时建议保持只读权限。新增书籍目录
时，优先放在 `BOOKS_PATH` 下，以自动继承默认 ACL。

如果书籍分布在不同宿主机目录或存储卷，可以通过 Jenkins 的
`BOOKS_MOUNTS` 多行参数增加任意数量的附加挂载：

```text
/vol1/1000/novels:/scanfolder/novels:ro
/vol1/1000/history:/scanfolder/history:ro
/vol2/1000/comics:/scanfolder/comics:ro
```

每行格式为：

```text
宿主机绝对路径:容器绝对路径[:ro|rw]
```

- 容器路径必须是 `/scanfolder/` 下的独立子目录，不能重复。
- 未填写模式时默认为 `ro`；仅扫描和阅读时建议保持只读。
- 部署脚本禁止根目录、相对路径和包含 `..` 的路径。
- 使用长格式 bind mount，宿主机目录不存在时部署会失败，不会静默创建空目录。

附加目录与主目录 GID 不同时，把所需数字 GID 使用逗号填写到
`BOOKS_GIDS`，例如：

```text
1001,1002,1003
```

每个附加目录仍需在 NAS 上配置对应的 ACL。部署后可在“设置 → 扫描目录”
中添加 `/scanfolder/novels`、`/scanfolder/history` 等容器路径。

### 可选字体目录

字体既可以在网页中上传，也可以从 NAS 目录扫描。若需要扫描 NAS 字体，设置
`FONTS_PATH` 和 `FONTS_GID`，主字体目录会只读映射到 `/fontfolder`：

```text
FONTS_PATH=/vol1/docker/aibook/fonts
FONTS_GID=1001
```

字体目录不需要配置时，将两个参数同时留空即可，部署和网页上传字体功能不受
影响。部署脚本只在配置主字体目录后动态生成挂载和附加组配置，并会对主书库、
附加书库和字体目录的 GID 统一去重，因此基础 Compose 配置不依赖任何字体变量。
`docker/docker-compose.fonts.yml` 仍可用于不经过部署脚本的手动 Compose 启动。
字体文件只需读取权限，建议在 NAS 上配置组 ACL：

```bash
sudo setfacl -R -m g:FONTS_GID:rX,m::rX /vol1/docker/aibook/fonts
sudo setfacl -m d:g:FONTS_GID:rX,d:m::rX /vol1/docker/aibook/fonts
```

多个字体目录通过 `FONT_MOUNTS` 和 `FONT_GIDS` 配置：

```text
/vol1/1000/fonts-cn:/fontfolder/chinese:ro
/vol2/1000/fonts-en:/fontfolder/latin:ro
```

- 容器路径必须位于 `/fontfolder/` 下且不能重复。
- 字体挂载始终只读；省略模式时默认 `ro`，显式填写 `rw` 会被拒绝。
- 宿主机和容器路径必须是绝对路径，不能是根目录或包含 `..` 路径段。
- `FONTS_GID`、`FONT_GIDS` 只接受有效数字 GID。
- 使用长格式 bind mount；宿主机目录不存在时部署失败，不会自动创建空目录。

附加字体目录所需的组 GID 使用逗号填写，例如
`FONT_GIDS=1001,1002`。部署后在“设置 → 字体管理”中配置 `/fontfolder` 或
`/fontfolder/chinese` 等容器内扫描路径。

应用的 PostgreSQL、上传文件、采集数据和部署状态使用以下
Docker Volume：

```text
aibook-postgres-data
aibook-uploads-data
aibook-deploy-state
```

更新应用或执行 Jenkins `cleanWs()` 不会删除这些 Volume。
备份目录使用 Jenkins 参数 `BACKUP_PATH` 指定的 NAS 物理目录，并映射至
`/app/backups`，因此可直接在 NAS 文件管理器中查看备份。

## 四、创建生产环境凭据

1. 复制仓库中的 `docker/.env.production.example`。
2. 替换所有中文占位值，填写 NAS 的真实 `BOOKS_PATH` 和书库组的数字
   `BOOKS_GID`。附加目录也可以填写到 `BOOKS_MOUNTS` 和 `BOOKS_GIDS`；
   环境文件中多个挂载使用分号分隔。需要扫描 NAS 字体时再填写
   `FONTS_PATH`、`FONTS_GID`、`FONT_MOUNTS` 和 `FONT_GIDS`。
3. 在 Jenkins 打开：
   `Manage Jenkins → Credentials → System → Global credentials`。
4. 新增 `Secret file` 类型凭据。
5. 上传填写完成的环境文件。
6. 将凭据 ID 设置为：

```text
aibook-production-env
```

建议使用随机值生成密码和 JWT 密钥，例如：

```bash
openssl rand -base64 48
```

生产环境文件不要提交到 Git。流水线只在运行阶段读取 Jenkins 提供的临时
凭据文件，任务结束后执行 `cleanWs()`。

## 五、创建 Jenkins Pipeline

新建 Pipeline 任务，可以选择以下任一方式。

### 推荐：Pipeline script from SCM

- SCM：Git
- Repository URL：`git@github.com:beishan/aibook.git`
- Branch Specifier：`*/main`
- Script Path：`Jenkinsfile`
- SSH Credentials：使用当前已经能够拉取 `beishan/dog.git` 的凭据

仓库中的 `Jenkinsfile` 自身也会检出：

```text
git@github.com:beishan/aibook.git
```

本流水线使用 Scripted Pipeline。可在 Jenkins 2.516.3 环境试用，分支列表使用已修复权限校验问题的 [Git Parameter 插件](https://plugins.jenkins.io/git-parameter/)（例如 `462.463.v496a_59f698e5`，最低要求 Jenkins 2.479.3）。试用时将 Branch Specifier 设为 `*/fix/jenkins-scripted-pipeline`，从试用分支读取 Jenkinsfile。实际发版分支由构建参数决定。

在 Jenkins 任务的「Configure → General」勾选「Do not allow concurrent builds」，避免两个构建同时操作同一 NAS 实例。若需继续保留最近 20 个构建，在任务中打开「Discard old builds」，将最大保留数设为 20。

勾选「This project is parameterized」，保留原任务的部署参数和值。新增或检查以下 Git Parameter 配置，保存后即可从「参数化构建」选分支：

- Name：`DEPLOY_BRANCH`
- Parameter Type：`Branch`
- Branch Filter：`origin/(.+)`
- Default Value：`main`
- Selected Value：`DEFAULT`
- Sort Mode：`ASCENDING`
- Quick Filter：勾选

列表使用任务的 Git SCM 配置与凭据查询 GitHub。若只出现默认项，检查 Jenkins 到 GitHub 的连接与凭据。未提供分支时流水线默认部署 `main`。试用此改动时选择 `fix/jenkins-scripted-pipeline`，构建详情会显示检出的分支、版本和提交号。

发布任意分支都会更新同一 NAS 上的 `aibook` 实例，并使用现有数据卷。部署功能分支前请确认该分支的数据库兼容性。

下表是任务参数。新建任务时，`BOOKS_MOUNTS` 和 `FONT_MOUNTS` 使用多行文本，`AUTO_AUTHORIZE_BOOKS` 和 `SKIP_TESTS` 使用布尔参数，其余普通参数使用字符串。保留当前 NAS 所用的挂载路径和 GID。

| 参数 | 默认值 | 说明 |
|---|---|---|
| `DEPLOY_BRANCH` | `main` | 从 GitHub 动态加载的发版分支，可搜索 |
| `NPM_REGISTRY` | 留空 | 前端构建 npm 源；非空参数优先，其次 Secret file 配置，最后使用官方源 |
| `NAS_HOST` | `192.168.31.155` | Jenkins 用于访问部署结果的 NAS 地址 |
| `FRONTEND_PORT` | `8291` | Web 前端端口 |
| `BACKEND_PORT` | `8292` | 后端健康检查端口 |
| `BOOKS_PATH` | `/vol1/1000/books` | 主书库宿主机路径，映射到 `/scanfolder` |
| `BACKUP_PATH` | `/vol1/docker/aibook/backups` | NAS 备份目录物理路径，映射到后端 `/app/backups` |
| `BACKUP_GID` | `1001` | 备份目录数字 GID，后端进程需有目录写权限 |
| `BOOKS_GID` | `1001` | 主书库目录的数字 GID |
| `BOOKS_MOUNTS` | 空 | 附加书库多行挂载配置 |
| `BOOKS_GIDS` | 空 | 附加目录 GID，多个值用逗号分隔 |
| `AUTO_AUTHORIZE_BOOKS` | `false` | 勾选后递归授权附加书库所属组读取及进入，并设置默认 ACL |
| `FONTS_PATH` | 空 | 可选主字体目录，只读映射到 `/fontfolder` |
| `FONTS_GID` | 空 | 主字体目录的数字 GID；配置路径时必填 |
| `FONT_MOUNTS` | 空 | 可选附加字体目录多行挂载配置，始终只读 |
| `FONT_GIDS` | 空 | 附加字体目录 GID，多个值用逗号分隔 |
| `SKIP_TESTS` | `false` | 仅在紧急发布时跳过后端测试 |

非空 Jenkins 参数会覆盖 Secret file 中同名配置。`BOOKS_MOUNTS` 留空时会读取
Secret file 中的单行分号格式，便于固定配置；临时发版也可以直接在 Jenkins
多行输入框中调整。`BOOKS_MOUNTS` 和 `BOOKS_GIDS` 的默认值由任务配置管理。单次构建输入只用于该次构建。清空参数会回退读取 Secret file 中的对应配置，如需移除挂载也要清除该配置。字体参数的 Secret file 回退规则相同；`FONTS_PATH`、`FONTS_GID` 都留空
时不会生成字体挂载，也不会出现 Compose 缺少变量的错误。端口被其他应用占用
时，在执行构建时修改参数即可。

### 附加书库自动授权

在 Jenkins 发版参数中填写 `BOOKS_MOUNTS` 和 `BOOKS_GIDS` 后，可勾选
`AUTO_AUTHORIZE_BOOKS`。如果 Jenkins 构建页面尚未显示该选项，先在任务配置中添加布尔参数。部署阶段使用临时容器在 Docker 守护进程所在主机访问
附加书库；逐个检查目录所属的数字 GID，只有它等于 `BOOKS_GID` 或出现在
`BOOKS_GIDS` 中且不为 0 时才授权。未填写模式的挂载仍为只读；临时授权容器
需要写入 ACL，授权不改变书籍内容。主书库、字体目录和备份目录不在授权范围。

授权会递归修改附加书库内目录和普通文件的 ACL，并给已有目录设置默认 ACL；
不跟随符号链接、不包含嵌套挂载。ACL 掩码可能重算，影响其他已有组条目的
有效权限，请先确认共享目录的权限策略。默认 ACL 通常可供之后新建内容继承，
但由其他程序显式设置的权限或 ACL 可能覆盖它。开关默认关闭，取消勾选或部署
回滚不会撤销已经写入的 ACL；运行失败也可能只完成部分修改。文件系统需要支持
POSIX ACL，Docker 服务需允许辅助容器修改文件的 ACL。

例如此前的 `/vol2/1000/妙妙/语音故事:/scanfolder/yystory`，在
`BOOKS_GIDS` 填写 `1001` 并勾选该开关后重新发版；完成后在应用中选择
`/scanfolder/yystory`。如果失败，请查看 Jenkins 日志，不要反复勾选尝试，先
检查目录所属 GID、ACL 支持及容器权限。

## 六、首次部署

首次运行 Pipeline 时没有旧应用和数据库，因此：

- 数据库备份阶段会提示跳过，这是正常现象。
- 自动回滚没有上一版本可用。
- Compose 会创建网络和持久化 Volume。
- Maven 和 Docker 首次下载依赖、基础镜像会耗时较长。

部署完成后访问：

```text
http://192.168.31.155:8291/
http://192.168.31.155:8292/actuator/health
```

Actuator 只公开健康检查端点，不公开环境变量或其他管理信息。

## 七、GitHub 自动触发

如果 GitHub 能访问 Jenkins：

1. 在 Jenkins 任务中启用 GitHub hook trigger。
2. 在 GitHub 仓库打开 `Settings → Webhooks`。
3. 添加 Jenkins Webhook 地址，通常为：

```text
https://你的Jenkins地址/github-webhook/
```

4. Content type 选择 `application/json`。
5. 只选择 Push events。

如果 Jenkins 只在家庭局域网可访问，GitHub 无法直接调用 Webhook。可以在
Jenkins 任务中使用 `Poll SCM`，例如每五分钟检查一次：

```text
H/5 * * * *
```

## 八、查看日志

在 Jenkins 工作区或手动检出的仓库内，准备好生产环境文件后执行：

```bash
./scripts/deploy.sh logs /path/to/aibook-production.env
```

也可以直接查看单个容器：

```bash
docker logs --tail=200 aibook-backend
docker logs --tail=200 aibook-frontend
```

所有服务都配置了 Docker 日志轮转，默认单文件 10 MB，保留 3 个文件。
Jenkins 部署成功并通过内外部健康检查后，只保留 `aibook-backend` 和
`aibook-frontend` 当前运行的镜像，自动删除这两个仓库中的所有历史版本。不会
执行影响其他项目的全局镜像清理。新构建镜像带有项目专用标签，因此还会清理这
两个服务产生的悬空镜像（Docker 中显示为 `<none>`），其他项目的悬空镜像不会
受影响。部署失败发生在成功清理之前，因此流水线仍可使用部署前镜像自动回滚；
一次部署已经成功完成清理后，上一版本镜像不再保留，不能再执行跨版本手动回滚。

Jenkins 会从 `frontend/package.json` 读取应用版本，前后端镜像标签统一为
`应用版本-构建号-提交短哈希`，例如 `aibook-backend:1.0.2-128-a1b2c3d4e5f6` 和
`aibook-frontend:1.0.2-128-a1b2c3d4e5f6`。应用版本便于识别发布内容，构建号和提交哈希
保证同一应用版本重复构建时仍使用唯一标签。

## 九、手动回滚

自动部署会把上一版本镜像信息存入 `aibook-deploy-state` Volume，供本次部署失败
时自动回滚。由于成功部署后会删除所有历史应用镜像，以下手动回滚命令只适用于
旧镜像尚未被成功清理的场景：

```bash
./scripts/rollback.sh /path/to/aibook-production.env
```

回滚只替换前后端应用镜像，不会删除数据库或上传文件。

查看当前镜像：

```bash
docker inspect --format '{{.Config.Image}}' aibook-backend
docker inspect --format '{{.Config.Image}}' aibook-frontend
```

## 十、数据库备份与恢复

系统设置 → 数据备份中可以创建多条独立任务。每条任务可选择 PostgreSQL
数据库、主书库文件、用户上传文件和采集数据文件，并单独设置 Cron 定时规则；
也可立即执行。执行记录显示内容、详情、状态、文件数、大小、NAS 物理路径及时间。

Jenkins 参数 `BACKUP_PATH` 指定 NAS 上的绝对路径，该目录映射到后端容器
`/app/backups`。首次发版前在 NAS 创建目录并授予 `BACKUP_GID` 对应组写权限，例如：

```bash
sudo mkdir -p /vol1/docker/aibook/backups
sudo chgrp 1001 /vol1/docker/aibook/backups
sudo chmod 2770 /vol1/docker/aibook/backups
```

后端使用 PostgreSQL 16 官方 `pg_dump` 工具写出 custom-format 数据库归档。
发版本身不会执行数据库或文件备份。

列出容器内备份文件：

```bash
docker exec aibook-backend ls -lah /app/backups
```

恢复数据库属于高风险操作，应先停止后端并再次确认备份文件名。基本流程为：

```bash
docker stop aibook-backend
docker run --rm \
  --network aibook-network \
  -v /vol1/docker/aibook/backups:/backups:ro \
  -e PGPASSWORD='数据库密码' \
  postgres:16-alpine \
  pg_restore --clean --if-exists \
    -h postgres -U aibook -d aibook \
    /backups/aibook-时间戳-执行编号/database.dump
docker start aibook-backend
```

数据库密码不要写入 Jenkins 日志。实际恢复前还应确认应用版本与数据库结构
兼容。

## 十一、常见问题

### `BOOKS_PATH` 或 `BOOKS_MOUNTS` 挂载失败

确认配置的是 NAS 宿主机绝对路径。即使 Jenkins 容器中不存在该路径，只要
Docker 守护进程所在的 NAS 宿主机存在即可。

如果日志出现 `AccessDeniedException: /scanfolder`，确认后端已经加入配置的
附加组，并检查宿主机 ACL：

```bash
docker exec aibook-backend id
getfacl -p /vol1/docker/aibook/books
docker exec aibook-backend ls /scanfolder
docker inspect --format '{{range .Mounts}}{{println .Source "->" .Destination "RW=" .RW}}{{end}}' aibook-backend
```

ACL 中应存在与 `BOOKS_GID` 对应且有效权限为 `r-x` 的组条目。修改
`BOOKS_GID` 或 `BOOKS_GIDS` 后必须重新创建后端容器，单纯重启不会更新附加组。
如果部署脚本提示宿主机路径不存在，应检查路径拼写以及该路径是否真实存在于
Docker 守护进程所在的 NAS，而不是只存在于 Jenkins 容器内。

### `FONTS_PATH` 或 `FONT_MOUNTS` 挂载失败

字体目录与书库目录使用相同的组权限机制，但始终以只读方式挂载。先确认
`FONTS_PATH` 和 `FONTS_GID` 已同时配置，再检查容器内权限和实际挂载：

```bash
docker exec aibook-backend id
docker exec aibook-backend ls -la /fontfolder
docker inspect --format '{{range .Mounts}}{{if eq .Destination "/fontfolder"}}{{println .Source "->" .Destination "RW=" .RW}}{{end}}{{end}}' aibook-backend
```

预期 `RW=false`。修改 `FONTS_GID` 或 `FONT_GIDS` 后需要重新创建后端容器。

### 健康检查一直是 `starting`

查看：

```bash
docker inspect aibook-backend
docker logs --tail=200 aibook-backend
```

重点检查数据库密码和 NAS 目录权限。

### 前端正常但 API 不通

确认 `aibook-backend` 健康，并确认前后端都连接到 `aibook-network`。前端
Nginx 通过容器服务名 `backend:8080` 访问后端，不使用 NAS 的映射端口。

### 端口冲突

在 Jenkins 构建参数中修改 `FRONTEND_PORT` 或 `BACKEND_PORT`。

### GitHub 连接超时后 Stage View 只剩一个步骤

应用源码统一在命名的 `Checkout` 阶段检出。该阶段最多运行 10 分钟，失败时会清理工作区并重试，最多尝试 3 次。构建日志会显示当前检出的发版分支。

使用 `Pipeline script from SCM` 时，Jenkins 在执行仓库中的 Jenkinsfile 之前，仍必须
先从 SCM 读取 Jenkinsfile。这个启动检出发生在流水线代码生效之前，Jenkinsfile
自身无法捕获或重试；若它失败，该次构建仍可能没有完整阶段图。建议在 Jenkins：

1. 打开 `Manage Jenkins → System`，将 `SCM checkout retry count` 设置为 `2` 或 `3`。
2. 打开任务配置的 `Pipeline → SCM`，启用 `Lightweight checkout`，减少启动检出的
   数据量与超时概率。
3. 检查 Jenkins 容器到 `github.com:22` 的 DNS、路由与 SSH keepalive；网络不稳定时
   可配置可靠代理或改用具备凭据的 HTTPS 仓库地址。

如果要求即使 GitHub 完全不可达也始终生成完整 Stage View，只能把流水线定义改为
Jenkins 本地保存的 `Pipeline script`（或本地共享库），因为远程 Jenkinsfile 尚未读取
时，Jenkins 无法知道仓库中定义了哪些阶段。

### 前端 npm ci 下载超时（ETIMEDOUT）

如果构建停在 `frontend builder` 的 `npm ci`，并显示下载某个 `.tgz` 超时，
这是 Docker 构建网络到 npm 源的连接失败，尚未进入前端编译；npm 的升级提示
不是本次失败原因。先重新运行构建；网络短暂抖动会由下载重试及持久缓存缓解。

前端构建复用 BuildKit 的 `/root/.npm` 下载缓存，优先使用已缓存且通过锁文件
完整性校验的包；每个下载请求最多重试 5 次，退避 10–60 秒、单次请求超时
5 分钟，并将下载并发限制为 5。持续断网或源不可达仍会构建失败。

若官方源在 NAS 网络中持续超时，在 Jenkins 的构建参数 `NPM_REGISTRY` 中
填写你信任且 NAS 可访问的 npm 镜像源，再执行构建；也可在 Secret file 中
配置 `NPM_REGISTRY`，Jenkins 参数留空时沿用该值。两处都未配置时仍使用
`https://registry.npmjs.org`，不会自动切换到第三方源。

直接构建时可传入同名构建参数：

```bash
docker build --build-arg NPM_REGISTRY=https://registry.npmjs.org -t aibook-frontend ./frontend
```

将示例地址替换为所选源。仍保留 `npm ci`、锁定版本和完整性校验，无需删除
`package-lock.json` 或升级 Vue/npm。若换源后仍然超时，应检查 NAS 的 DNS、
出站网络及 Docker 构建网络；宿主机能联网不代表构建容器一定能连接同一地址。
配置 HTTP/HTTPS 代理时应使用 Docker 支持的构建代理参数，不要将代理凭据
写进 Dockerfile 或提交到仓库。镜像构建成功后再按正常部署流程更新服务。
