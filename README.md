# 达梦数据库管理工具（dm-admin-tool）

轻量级 Java Swing 桌面工具，用于达梦数据库的日常管理操作。当前版本提供 **数据库连接管理**、**使用者与权限管理**、**DMP 批量导入**、**DMP 批量导出**、**SQL 更新/查询执行** 五个主要功能页签。

项目采用分层结构：`ui` 负责 Swing 界面，`service` 负责业务编排，`dao` 负责用户/权限 SQL，`pool` 负责 HikariCP 连接池，`dmp` 负责 DMP 导入执行与进度解析。

---

## 运行环境

- JDK 8+
- Maven 3.6+（建议）
- 达梦数据库 JDBC 驱动 `DmJdbcDriver18`
  - `pom.xml` 已配置 Maven 依赖：`com.dameng:DmJdbcDriver18`
  - 项目 `lib/` 目录也保留了 `DmJdbcDriver18.jar` 作为本地备用
- Windows 环境下如需 DMP 导入/导出，需要本机安装达梦数据库客户端/服务端工具：
  - 导入使用：`dimp.exe`
  - 导出使用：`dexp.exe`

---

## 快速开始

### 1. 编译打包

```bash
mvn clean package
```

打包后会生成：

```text
target/dm-admin-tool-1.0.0-SNAPSHOT.jar
target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar
```

通常运行带依赖的胖包即可。

### 2. 启动 GUI

```bash
java -jar target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar
```

或：

```bash
java -jar target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar gui
```

启动后会显示 5 个页签：

1. **连接**
2. **使用者**
3. **DMP 导入**
4. **DMP 导出**
5. **SQL更新**

初始状态下，只有「连接」页签可用；连接池注册成功或测试连接成功后，其余 4 个页签会自动解锁。

### 3. CLI 模式

当前代码实际支持的 CLI 命令：

```bash
# 显示帮助
java -cp "target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar" com.dmadmin.DmAdminApplication help

# 测试连接
java -cp "target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar" com.dmadmin.DmAdminApplication test-connection <id> <host> <port> <user> <password>
```

> 注意：`DmAdminApplication` 的帮助文本中仍包含 `demo-import` 字样，但当前版本并未实现该 CLI 分支。

---

## 功能说明

### 连接管理

「连接」页签用于创建并注册达梦数据库连接池。

主要字段：

- 主机：默认 `127.0.0.1`
- 端口：默认 `5236`
- 使用者：默认 `SYSDBA`
- 密码
- 达梦安装目录：用于自动推导 `bin/dimp.exe` 和 `bin/dexp.exe`

按钮行为：

- **连接数据库**：注册/更新 HikariCP 连接池，并写入 `SessionState`
- **测试连接**：注册/更新连接池后执行 `SELECT 1 FROM DUAL` 测试，支持配置重试

连接成功后，当前连接信息会同步到：

- 使用者页签
- DMP 导入页签
- DMP 导出页签
- SQL更新页签

---

### 使用者管理

「使用者」页签基于 `DBA_USERS`、`DBA_ROLE_PRIVS`、`DBA_SYS_PRIVS`、`DBA_TAB_PRIVS` 等字典视图查询用户和权限。

主要功能：

- 刷新用户列表
- 双击用户查看角色、系统权限、表级权限详情
- 复制用户名到剪贴板
- 单用户创建
- 基于配置文件的批量用户创建
- 单个用户角色授予/回收
- 按用户类别批量授予角色
- 删除用户，支持 `CASCADE`
- 查询指定用户的完整权限列表

单用户创建字段：

- 名称
- 密码
- 预设表空间，默认 `MAIN`
- 索引表空间

批量创建用户读取配置：

```properties
dm.user.categories=dev,analyst,dba
dm.user.category.dev.name=开发组
dm.user.category.dev.users=USER1,USER2,USER3
dm.user.category.dev.password=YourPassword
dm.user.category.dev.tablespace=MAIN
dm.user.category.dev.indexts=MAIN
```

规则：

- `dm.user.categories` 定义类别 key
- 每个类别可配置显示名、用户列表、密码、表空间、索引表空间
- 若类别未配置 `tablespace` / `indexts`，则使用界面上的默认表空间输入值
- 批量创建时逐个用户执行，成功/失败都会写入日志区域

---

### DMP 批量导入

「DMP 导入」页签用于扫描某个文件夹下的所有 `.dmp` 文件并逐个调用 `dimp.exe` 导入。

主要功能：

- 自动从连接页签同步主机、端口、用户名、密码
- 根据「达梦安装目录」自动推导 `bin/dimp.exe`
- 支持手动选择 `dimp.exe`
- 选择一个 DMP 文件夹，扫描其中所有 `.dmp` 文件
- 按 DMP 文件名推导目标用户：
  - 去掉 `.dmp` 后缀
  - 若包含 `_`，取第一个 `_` 前的部分作为目标用户名
- 每个 DMP 文件生成独立日志：`<用户名>_<yyyyMMdd_HHmmss>.log`
- 实时显示导入日志和总体进度
- 识别部分重复表/唯一性约束日志并输出提示

当前版本的实际执行参数在 `DmpImportExecutor` 中固定为：

```text
file=<dmp文件>
full=y
log=<日志文件>
TABLE_EXISTS_ACTION=TRUNCATE
IGNORE=Y
IGNORE_INIT_PARA=1
INDEXES=Y
CONSTRAINTS=Y
```

> 重要：当前导入逻辑中，`ImportMode`、schema、table、remap 以及界面上的部分导入选项主要用于预留和日志记录，并未全部真正参与 `dimp.exe` 命令行构造。

#### 导入前清理行为

当前版本在导入前会检查目标用户是否已有表：

- 用户不存在：视为无数据，继续导入
- 用户存在但没有表：继续导入
- 用户存在且已有表：当前代码会尝试执行 `dropUserTables(...)`，删除该用户下所有表后再导入

这与旧版 README 中“已有数据则跳过”的描述不一致。**当前行为具有破坏性**，生产环境使用前务必确认是否允许清空目标用户下的表。

---

### DMP 批量导出

「DMP 导出」页签用于对选中的一个或多个用户调用 `dexp.exe` 导出 DMP 文件。

主要功能：

- 自动从连接页签同步主机、端口、用户名、密码
- 根据「达梦安装目录」自动推导 `bin/dexp.exe`
- 支持手动选择 `dexp.exe`
- 从 `DBA_USERS` 加载用户列表
- 支持用户多选、全选、取消全选
- 默认输出目录为当前用户桌面
- 文件命名：`<用户名>_<yyyyMMdd_HHmmss>.dmp`
- 日志命名：`<用户名>_export_<yyyyMMdd_HHmmss>.log`
- 实时显示导出日志和总体进度

导出的核心参数：

```text
USERID=<user>/<password>@<host>:<port>
FILE=<dmp输出文件>
OWNER=<目标用户>
LOG=<导出日志文件>
```

---

### SQL更新

「SQL更新」页签用于在当前连接上执行任意 SQL。

主要行为：

- 自动显示当前连接的主机、端口、用户名
- 支持执行查询 SQL 和更新 SQL
- 支持点击「导入并运行SQL」选择 `.sql` 文件，读取后立即执行
- SQL 文件读取优先按 UTF-8 解码，失败时回退到 GB18030
- 查询结果以表格展示，最多读取前 5000 行
- 非查询 SQL 显示影响行数
- 执行耗时和错误信息会显示在消息区域

> 注意：该页签允许执行任意 SQL，包括 `DROP`、`TRUNCATE`、`ALTER` 等高危语句。生产环境请谨慎使用。

---

## 配置文件

默认配置文件：

```text
src/main/resources/application.properties
```

支持本地覆盖配置：

```text
dm-admin-local.properties
```

程序启动时先加载 classpath 中的 `application.properties`，再尝试加载当前工作目录下的 `dm-admin-local.properties`。本地文件中的相同 key 会覆盖默认配置。

`dm-admin-local.properties` 已被 `.gitignore` 忽略，适合放置本机路径、测试账号等不提交的信息。

### 常用配置项

```properties
# JDBC 驱动
dm.jdbc.driverClassName=dm.jdbc.driver.DmDriver

# 连接池参数
dm.pool.connectionTimeoutMs=30000
dm.pool.validationTimeoutMs=5000
dm.pool.idleTimeoutMs=600000
dm.pool.maxLifetimeMs=1800000
dm.pool.maximumPoolSize=10
dm.pool.minimumIdle=2

# 连接测试重试
dm.connection.testRetries=2
dm.connection.retryDelayMs=1000

# DMP 导入日志目录；若留空则使用 ./logs/dmp/
dm.dimp.log.dir=D:/dmdb/logs/dmp

# dimp/dexp 输出读取编码
dm.dimp.native.charset=GB18030

# 导入失败回滚标记（当前主要作为业务标志和预留）
dm.dimp.rollbackOnFailure=true

# 批量建用户配置
dm.user.categories=dev,analyst,dba
dm.user.category.dev.name=开发组
dm.user.category.dev.users=USER1,USER2,USER3
dm.user.category.dev.password=YourPassword
dm.user.category.dev.tablespace=MAIN
dm.user.category.dev.indexts=MAIN
```

> 路径配置请使用正斜杠 `/` 或双反斜杠 `\\`。单个反斜杠可能被 Java Properties 当作转义符处理。

### 达梦安装目录配置说明

当前代码中，`dm.home` 在 `application.properties` 里已被标记为废弃回退配置。

优先逻辑：

1. 使用「连接」页签中填写的「达梦安装目录」
2. 若连接页签未填写，则回退读取 `dm.home`

推导路径：

```text
<达梦安装目录>/bin/dimp.exe
<达梦安装目录>/bin/dexp.exe
```

---

## 日志

应用运行日志由 Logback 输出：

- 控制台
- 文件：`logs/dm-admin.log`
- 滚动文件：`logs/dm-admin.yyyy-MM-dd.log`

DMP 导入/导出日志：

- 默认目录由 `dm.dimp.log.dir` 配置
- 未配置时使用：`./logs/dmp/`

> 当前版本会通过 `DmpCommandLogMasker` 对 `dimp.exe` / `dexp.exe` 命令日志中的 `USERID` 密码进行脱敏，界面日志和通知日志中显示为 `user/******@host:port`。

---

## 项目结构

```text
com.dmadmin/
├── DmAdminApplication.java             # 入口：GUI / CLI 分发
├── model/
│   ├── DbConnectionProfile.java        # 数据库连接参数
│   ├── UserCreateRequest.java          # 用户创建请求，Builder 模式
│   ├── UserSummary.java                # 用户列表行
│   └── DmpImportOptions.java           # DMP 导入选项/预留参数
├── pool/
│   └── ConnectionPoolManager.java      # HikariCP 连接池单例
├── service/
│   ├── ConnectionManagementService.java # 连接注册与测试
│   ├── UserManagementService.java       # 用户 CRUD 与权限服务
│   ├── DmpImportService.java            # DMP 导入编排
│   └── DmpExportService.java            # DMP 导出编排
├── dao/
│   └── UserManagementDao.java          # 用户/角色/权限 SQL
├── dmp/
│   ├── ImportMode.java                 # 导入模式枚举，当前部分预留
│   ├── DmpImportContext.java           # 导入上下文
│   ├── DmpImportExecutor.java          # 调用 dimp.exe
│   ├── DmpCommandLogMasker.java        # DMP 命令日志密码脱敏
│   ├── ImportProgressListener.java     # 进度监听接口
│   ├── ImportProgressNotifier.java     # 日志/进度事件分发
│   └── ProgressParser.java             # 百分比日志解析
├── exception/
│   ├── DmAdminException.java           # 业务异常基类
│   ├── ConnectionFailureException.java # 连接失败
│   ├── ValidationException.java        # 参数校验失败
│   └── SqlExecutionException.java      # SQL 执行失败
├── util/
│   ├── AppProperties.java              # 配置加载
│   ├── PasswordStrengthValidator.java  # 密码强度校验
│   ├── SqlIdentifierValidator.java     # SQL 标识符白名单校验
│   ├── SqlScriptReader.java            # SQL 文件读取，UTF-8/GB18030 兼容
│   └── SwingComponents.java            # Swing 公共组件工厂
└── ui/
    ├── DmAdminSwingLauncher.java       # Swing 启动器
    ├── MainFrame.java                  # 主窗口，5 个页签
    ├── SessionState.java               # 跨页签连接状态
    ├── ConnectionPanel.java            # 连接页签
    ├── UserManagementPanel.java        # 使用者页签
    ├── DmpImportPanel.java             # DMP 导入页签
    ├── DmpExportPanel.java             # DMP 导出页签
    ├── SqlUpdatePanel.java             # SQL更新页签
    └── SetPasswordDialog.java          # 修改密码对话框，当前未挂接到主界面
```

---

## 架构与设计模式

| 模式/结构 | 应用 |
|---|---|
| 单例 | `ConnectionPoolManager` |
| 观察者 | `ImportProgressNotifier` 向 `ImportProgressListener` 广播日志与进度 |
| 构建者 | `UserCreateRequest.Builder` |
| 策略/枚举预留 | `ImportMode` 定义 TABLE / SCHEMA / FULL_DATABASE，但当前导入执行器未完整使用 |
| 分层 | `ui` → `service` → `dao` / `pool` / `dmp` |
| 后台任务 | Swing 界面通过 `SwingWorker` 执行连接、查询、导入、导出，避免阻塞 EDT |

---

## 安全设计

已有安全措施：

- SQL 标识符白名单校验：`SqlIdentifierValidator`
- 对象权限关键字白名单：仅允许 `SELECT`、`INSERT`、`UPDATE`、`DELETE`、`ALTER`、`DROP`、`REFERENCES`、`INDEX`
- 密码强度校验：最少 9 位，必须包含小写字母和数字
- JDBC 操作大量使用 `try-with-resources`
- 本地敏感配置可通过 `dm-admin-local.properties` 覆盖，避免提交仓库
- DMP 命令日志会对 `USERID` 中的密码进行脱敏

当前版本仍需注意：

- SQL更新页签允许执行任意 SQL
- DMP 导入前清理行为会删除目标用户已有表
- 配置文件中的批量用户密码为明文，建议只放在本地覆盖文件中

---

## 常见问题

| 现象 | 可能原因 | 处理方式 |
|---|---|---|
| 找不到 `dm.jdbc.driver.DmDriver` | 达梦 JDBC 驱动未加载 | 确认 Maven 依赖可下载，或检查 `lib/DmJdbcDriver18.jar` |
| 连接超时/网络通信异常 | 端口错误、防火墙、数据库未启动 | 确认端口，常见为 `5236`，也可能为本机自定义端口如 `15236` |
| 查询 `DBA_USERS` 失败 | 当前账号权限不足 | 使用 `SYSDBA` 或具备字典视图查询权限的账号 |
| `dimp.exe` / `dexp.exe` 找不到 | 达梦安装目录未配置 | 在「连接」页签选择达梦安装根目录，或在导入/导出页签手动选择 exe |
| DMP 导入后目标用户表被清空 | 当前导入逻辑会先删除已有表 | 确认是否接受该行为；生产环境建议先备份 |
| DMP 导入报 `Error Code:-6602` | 数据违反唯一性约束 | 检查源 DMP 数据与目标表现有数据是否冲突 |
| 配置中文路径乱码 | Properties 转义问题 | 路径使用 `/` 或 `\\` |
| SQL更新页签查询只显示部分数据 | 代码限制最多读取 5000 行 | 缩小查询范围或后续改造分页/导出 |

---

## 已知限制与待办

- 已补充基础自动化测试，默认执行 `mvn test` / `mvn package` 时会运行测试
- CLI 帮助中包含 `demo-import`，但未实现对应分支
- `SetPasswordDialog` 已存在，但主界面尚未挂接修改密码入口
- DMP 导入模式、schema/table/remap、部分导入选项未完整落地到 `dimp.exe` 参数
- README 已按当前代码修正为 5 页签结构；后续如调整功能，请同步更新本文档
