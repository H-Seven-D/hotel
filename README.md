# yeu 民宿酒店预订管理系统

一个面向民宿与酒店的前后端分离系统，包含游客预订端和员工管理端。系统采用蓝白色视觉主题，游客可以浏览住宿、查房、提交和取消预订，普通员工与管理员负责日常运营，管理员额外拥有员工和游客账号管理及操作审计权限。

## 技术栈

| 层级 | 技术 |
| --- | --- |
| 开发工具 | IntelliJ IDEA |
| 后端语言 | Java 17 |
| 后端框架 | Spring Boot 3.3.5、Spring Security、Spring AOP |
| 数据访问 | MyBatis-Plus 3.5.7 |
| 数据库 | MySQL 8 |
| 身份认证 | JWT + BCrypt |
| 接口文档 | Springdoc OpenAPI / Swagger UI |
| 前端框架 | Vue 3.5、Vite 5 |
| UI 组件 | Element Plus |
| 图表 | ECharts |
| 包管理 | Maven、npm |

## 功能范围

游客可以：

- 无需登录浏览营业中的民宿和酒店。
- 选择入住日期和人数查询空闲房间。
- 注册游客账号并登录。
- 提交预订、查看订单状态和取消自己的订单。
- 修改个人姓名、邮箱和住宿备注。

普通员工可以：

- 管理民宿或酒店基础资料。
- 管理房型、房间和实时房态。
- 创建和修改预订，办理入住、退房与取消。
- 对清洁中、维护中的房间进行状态调度。
- 维护客户档案。
- 查看和安排员工排班。
- 查看运营总览。

管理员在拥有普通员工权限的基础上，还可以：

- 新增、修改、停用和删除员工账号。
- 重置员工登录密码。
- 查看所有员工的登录时间、下线时间、在线状态与 IP。
- 查看所有业务操作日志，包括操作模块、操作内容、请求地址和执行结果。

## 项目结构

```text
D:\hotel
├─ backend/                         Spring Boot 后端
│  ├─ src/main/java/com/homestay/   业务代码
│  ├─ src/main/resources/
│  │  ├─ application.yml            应用配置
│  │  └─ db/
│  │     ├─ schema.sql              建库建表脚本
│  │     └─ data.sql                演示数据
│  └─ pom.xml
├─ frontend/                        Vue 3 前端
│  ├─ src/
│  └─ package.json
├─ docs/
│  ├─ 毕业设计说明.md
│  └─ 开题报告素材.md
└─ README.md
```

## 演示账号

| 角色 | 账号 | 初始密码 |
| --- | --- | --- |
| 管理员 | `admin` | `Admin@123` |
| 普通员工 | `employee` | `Staff@123` |
| 普通员工 | `zhangmin` | `Staff@123` |
| 游客 | `13900002001` | `Guest@123` |

首次启动时，后端会把演示数据里的初始密码自动转换为 BCrypt 哈希。正式使用前应修改演示密码。

## 数据库配置

默认配置位于 `backend/src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/homestay_booking?createDatabaseIfNotExist=true&...
    username: root
    password: 123456
```

当前默认连接为：

- 地址：`127.0.0.1`
- 端口：`3306`
- 数据库：`homestay_booking`
- 用户名：`root`
- 密码：`123456`

后端启动时会自动创建数据库和数据表，并执行演示数据初始化。已有数据库会自动执行 `guest_portal_migration.sql`，增加游客账号关联和订单来源字段。也可以通过环境变量覆盖：

```powershell
$env:DB_URL="jdbc:mysql://127.0.0.1:3306/homestay_booking?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="你的密码"
```

手动初始化数据库时，按顺序执行：

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4 --execute="SOURCE D:/hotel/backend/src/main/resources/db/schema.sql; SOURCE D:/hotel/backend/src/main/resources/db/data.sql;"
```

## 启动后端

1. 在 IDEA 中打开 `D:\hotel\backend`。
2. 将 Project SDK 设置为 JDK 17。
3. 等待 Maven 下载依赖。
4. 运行 `com.homestay.HomestayApplication`。

命令行启动：

```powershell
$env:JAVA_HOME="C:\Users\MR\.jdks\ms-17.0.19"
cd D:\hotel\backend
mvn spring-boot:run
```

如果本机 Maven 默认仓库目录不可写，可额外使用：

```powershell
mvn "-Dmaven.repo.local=D:\hotel\.m2\repository" spring-boot:run
```

后端地址：`http://127.0.0.1:8080`

接口文档：`http://127.0.0.1:8080/swagger-ui.html`

健康检查：`http://127.0.0.1:8080/api/health`

## IDEA 一键启动

项目根目录的 `.run/一键启动.run.xml` 已配置共享运行方案。IDEA 完成文件同步后，在右上角运行配置下拉框中选择：

```text
一键启动
```

点击绿色运行按钮后，启动器会依次执行：

1. IDEA 使用 JDK 17 编译并启动 Spring Boot。
2. 后端完成数据库连接并监听 `8080`。
3. Spring Boot 自动选择可用的本地端口启动 Vite。
4. Vite 自动打开默认浏览器并显示游客住宿首页。

直接运行现有的 `HomestayApplication` 配置也具有相同效果，不一定必须使用“一键启动”名称。系统默认打开游客端；员工管理入口为 `http://127.0.0.1:5173/admin/login`。点击 IDEA 的红色停止按钮会同时结束后端和前端进程。

如果在运行配置下拉框中暂时没有看到“一键启动”，刷新项目文件或重启一次 IDEA。

## 启动前端

```powershell
cd D:\hotel\frontend
npm install
npm run dev:frontend
```

前端地址：`http://127.0.0.1:5173`

Vite 已将 `/api` 代理到 `http://127.0.0.1:8080`，本地开发无需额外配置跨域地址。

## 构建项目

后端：

```powershell
cd D:\hotel\backend
mvn "-DskipTests" package
```

可执行文件为：

```text
backend/build-app/homestay-booking-1.0.0-exec.jar
```

前端：

```powershell
cd D:\hotel\frontend
npm run build
```

构建产物位于 `frontend/dist`。

## 权限与审计设计

- 登录成功后生成 JWT，同时在 `login_session` 中记录本次会话。
- JWT 只保存在当前浏览器标签页的 `sessionStorage`，新打开项目时必须重新登录。
- 启动时会清理旧版本保存在 `localStorage` 中的持久化登录信息。
- JWT 中携带会话编号，服务端会校验会话是否仍为 `ONLINE`。
- 主动退出时更新下线时间并将会话改为 `OFFLINE`。
- 关键业务接口使用 `@AuditAction` 注解，由 AOP 统一记录操作模块、操作内容、请求方式、IP、时间和执行结果。
- 管理员接口在 Spring Security 中统一限制为 `ROLE_ADMIN`。
- 用户密码使用 BCrypt 加密，不在接口响应中返回密码字段。
- 后端会阻止删除当前登录账号、删除最后一个管理员，以及删除仍有关联预订的客户或房间。

## 文档

- [毕业设计说明](D:/hotel/docs/毕业设计说明.md)
- [开题报告素材](D:/hotel/docs/开题报告素材.md)

## 已验证内容

- MySQL 8 数据库 `homestay_booking` 已创建。
- 10 张业务表及演示数据已初始化。
- 后端 63 个 Java 源文件编译成功。
- 可执行 JAR 打包成功。
- 前端 2247 个模块完成生产构建。
- 管理员登录、仪表盘、员工、门店与审计接口已通过真实 MySQL 联调。
- 普通员工访问管理员接口返回 HTTP `403`，权限隔离有效。
- 重复日期预订返回业务码 `400`，取消预订后房间恢复为空闲。
- 游客端首页、住宿详情、查房、注册登录、订单和个人资料页面均可正常使用。
- 游客提交订单后为待确认状态，员工确认后转为已确认，游客可在入住前取消自己的订单。
- 管理员可以为尚未绑定线上账号的已有客户开通游客账号，手机号继续作为登录账号。
- 管理员 9 个业务页面均可打开，普通员工访问游客账号、员工管理和审计页面会自动回到仪表盘。
- 桌面和移动端无横向溢出、按钮裁切、控制台错误，ECharts 图表画布有效。
- 37 项接口边界测试全部通过，包括重复注册、错误密码、HTTP 400/401/403、游客账号越权管理、错误日期、并发预订、房态日志和关联删除保护。
- 同一房间并发提交相同日期时，只有一单成功，另一单被冲突校验拦截。
- 取消一个未来订单时，如果房间仍有其他有效订单，不会错误释放房态。
- 员工停用、降权、改密或删除后，旧 JWT 立即失效；删除员工会清理其排班。
- 仓库内提供 13 个 JUnit 单元测试和 37 项综合接口测试脚本。
- 综合接口测试使用唯一测试数据，结束时恢复房态并清理测试账号、会话、订单和审计日志。
- 游客或员工会话失效时会分别跳转到游客登录页和员工登录页。
- 切换游客端和员工端登录时会主动结束旧会话，旧令牌随即失效。
- 演示订单和演示排班日期会在后端启动时按当前日期刷新。

页面自动化检查命令：

```powershell
cd D:\hotel\frontend
npm run visual:check
```

后端单元测试命令：`cd backend`、`mvn test`。接口综合测试脚本位于 `tests/api-comprehensive.ps1`，测试说明见 `tests/README.md`。

检查截图输出在 `frontend/artifacts`，包括登录页、桌面仪表盘、房型房间、预订入住、移动端仪表盘和移动端导航。





