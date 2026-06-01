# 达梦数据库管理工具（dm-admin-tool）

轻量级 Java Swing 桌面工具，提供 **多连接池管理**、**使用者与权限管理**、**DMP 批量导入**、**DMP 批量导出** 四大功能模块。采用分层架构，集成 FlatLaf 现代外观。

## 环境需求

- JDK 8+
- Maven 3.6+
- 达梦 JDBC 驱动 `DmJdbcDriver18.jar`（Maven 依赖已配置，无需手动放置）

## 快速开始

### 1. 编译

```bash
cd dm-admin-tool
mvn clean package
```

### 2. 启动 GUI

```bash
java -jar target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar
```

启动后显示四页签界面：**连接**、**使用者**、**DMP 导入**、**DMP 导出**。

> 使用者、DMP 导入、DMP 导出页签初始为锁定状态，需先在连接页签成功连接数据库后自动解锁。

---

## 功能模块

### 连接管理

- 注册命名连接池（HikariCP），可同时管理多个数据库连接
- 测试连接（`SELECT 1 FROM DUAL`，支持可配置重试）
- 连接成功后自动解锁「使用者」「DMP 导入」「DMP 导出」页签，断开连接则重新锁定

### 使用者管理

- **用户列表**：查询 `DBA_USERS`，双击可查看角色、系统权限、表级权限详情
- **单用户创建**：设置用户名、密码、表空间；可选密码策略和 Profile
- **批量创建**：在配置文件中按类别定义用户，一键批量创建
- **角色管理**：授予/回收角色，支持按类别批量授予
- **删除用户**：支持 CASCADE 级联删除
- **权限查询**：查询指定用户的角色、系统权限、表级权限完整列表

### DMP 批量导入

- **文件夹扫描**：选择一个文件夹，自动扫描其中所有 `.dmp` 文件并逐一导入
- **导入前校验**：每个 DMP 文件导入前检查目标用户在数据库中是否已有数据，有则跳过并记录日志
- **日志自动管理**：日志目录从配置读取，每个 DMP 文件自动生成独立日志（`<用户名>_<时间戳>.log`）
- **实时进度**：进度条按文件数推进，日志区实时显示每个文件的导入过程
- **连接信息自动填充**：连接页签成功后，切换到 DMP 导入页签时自动填入主机、端口、用户、密码
- **唯一性约束冲突检测**：导入过程中自动识别 Error Code -6602 重复表冲突并记录详情

### DMP 批量导出

- **用户多选**：从 `DBA_USERS` 动态加载用户列表，支持全选/取消全选
- **批量导出**：对选中的每个用户逐一调用 `dexp.exe` 生成 DMP 文件
- **文件命名规范**：`<用户名>_<yyyyMMdd_HHmmss>.dmp`
- **实时进度**：按完成用户数更新进度条，日志区显示每个用户的导出过程与百分比
- **连接信息自动填充**：从会话状态自动填入连接参数

---

## 配置文件

主配置文件：`src/main/resources/application.properties`

```properties
# JDBC 驱动
dm.jdbc.driverClassName=dm.jdbc.driver.DmDriver

# 连接池参数
dm.pool.connectionTimeoutMs=30000
dm.pool.maximumPoolSize=10
dm.pool.minimumIdle=2
dm.pool.idleTimeoutMs=600000
dm.pool.maxLifetimeMs=1800000

# 连接测试重试
dm.connection.testRetries=2
dm.connection.retryDelayMs=1000

# DMP 导入配置（路径请使用正斜杠 /）
dm.home=D:/dmdbms
dm.dimp.log.dir=D:/dmdbms/logs/dmp
dm.dimp.native.charset=GB18030
dm.dimp.rollbackOnFailure=true

# 批量建用户配置
dm.user.categories=dev,analyst,dba
dm.user.category.dev.name=开发组
dm.user.category.dev.users=USER1,USER2,USER3
dm.user.category.dev.password=YourPassword
dm.user.category.dev.tablespace=MAIN
```

> **注意**：配置值中的路径请使用正斜杠 `/` 或双反斜杠 `\\`，单个 `\` 会被 Java Properties 当作转义符吃掉。

本地覆盖配置：在项目根目录创建 `dm-admin-local.properties`，其中的键值会覆盖默认配置（该文件已被 `.gitignore` 忽略）。

---

## 项目结构

```
com.dmadmin/
├── DmAdminApplication.java           # 入口（GUI / CLI 分发）
├── model/                            # 数据模型
│   ├── DbConnectionProfile.java      # 连接参数（不可变）
│   ├── UserCreateRequest.java        # 用户创建请求（Builder 模式）
│   ├── UserSummary.java              # 用户列表行
│   └── DmpImportOptions.java         # 导入选项
├── pool/
│   └── ConnectionPoolManager.java    # HikariCP 连接池单例
├── service/
│   ├── ConnectionManagementService.java  # 连接注册与测试
│   ├── UserManagementService.java        # 用户 CRUD 与权限管理
│   ├── DmpImportService.java             # DMP 导入编排（调用 dimp.exe）
│   └── DmpExportService.java             # DMP 导出编排（调用 dexp.exe）
├── dao/
│   └── UserManagementDao.java        # 用户相关 SQL（DBA_USERS 等）
├── dmp/
│   ├── ImportMode.java               # 导入模式枚举（TABLE/SCHEMA/FULL）
│   ├── DmpImportContext.java         # 导入上下文
│   ├── DmpImportExecutor.java        # dimp.exe ProcessBuilder 执行器
│   ├── ImportProgressListener.java   # 进度观察者接口
│   ├── ImportProgressNotifier.java   # 进度事件分发
│   └── ProgressParser.java           # 输出日志百分比解析
├── exception/                        # 统一异常体系
│   ├── DmAdminException.java         # 基类
│   ├── ConnectionFailureException.java
│   ├── ValidationException.java
│   └── SqlExecutionException.java
├── util/
│   ├── AppProperties.java            # 配置加载（UTF-8 + 本地覆盖）
│   ├── PasswordStrengthValidator.java    # 密码强度校验
│   ├── SqlIdentifierValidator.java       # SQL 注入防护
│   └── SwingComponents.java             # Swing 组件工厂方法
└── ui/
    ├── DmAdminSwingLauncher.java     # GUI 启动（FlatLaf）
    ├── MainFrame.java                # 主窗口（四页签）
    ├── SessionState.java             # 跨页签会话状态
    ├── ConnectionPanel.java          # 连接页签
    ├── UserManagementPanel.java      # 使用者页签
    ├── DmpImportPanel.java           # DMP 批量导入页签
    └── DmpExportPanel.java           # DMP 批量导出页签
```

---

## 设计模式

| 模式 | 应用 |
|------|------|
| 单例 | `ConnectionPoolManager` |
| 观察者 | `ImportProgressNotifier` → `ImportProgressListener` 广播日志与进度 |
| 构建者 | `UserCreateRequest.Builder` |
| 策略 | `ImportMode` 枚举控制导入行为 |

---

## 安全措施

- SQL 标识符白名单校验（`SqlIdentifierValidator`），防注入
- 权限关键字规范化过滤（仅允许 SELECT/INSERT/UPDATE/DELETE/ALTER/DROP/REFERENCES/INDEX）
- 密码强度校验（最少 9 位，含小写字母和数字）
- 所有 JDBC 操作使用 `try-with-resources`

---

## 命令行模式

```bash
# 显示帮助
java -cp "target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar" com.dmadmin.DmAdminApplication help

# 测试连接
java -cp "target/dm-admin-tool-1.0.0-SNAPSHOT-jar-with-dependencies.jar" com.dmadmin.DmAdminApplication test-connection <id> <host> <port> <user> <password>
```

---

## 常见问题

| 现象 | 可能原因 | 处理方式 |
|------|----------|----------|
| 找不到 dm.jdbc.driver.DmDriver | 达梦 JDBC 驱动缺失 | 确认 pom.xml 中 DmJdbcDriver18 依赖正常，重新 `mvn clean package` |
| 连接超时 | 防火墙、端口错误 | 确认端口（默认 5236）和网络可达性 |
| DMP 导入跳过所有文件 | 目标用户在数据库中已有数据 | 检查用户是否已有表（正常保护行为，可清空后重试） |
| DMP 导入报 Error Code:-6602 | 表数据违反唯一性约束 | 检查 DMP 文件数据与目标表数据是否有主键/唯一键冲突 |
| 配置中文路径乱码 | 使用反斜杠被转义 | 改用正斜杠 `/` 或双反斜杠 `\\` |
| 查询 DBA_USERS 失败 | 权限不足 | 使用 SYSDBA 或具有字典视图查询权限的账户 |
| dexp.exe / dimp.exe 找不到 | dm.home 路径配置不正确 | 检查 `dm.home` 配置项，确保指向达梦安装根目录（exe 自动从 `dm.home/bin/` 查找） |
