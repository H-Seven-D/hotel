# 自动化测试

## 后端接口综合测试

先启动后端和 MySQL，再执行：

```powershell
pwsh -NoProfile -File D:\hotel\tests\api-comprehensive.ps1
```

该脚本覆盖登录、注册、HTTP 400/401/403 边界、员工与游客账号隔离、已有客户绑定游客账号、日期边界、并发预订、房态日志、游客停用和员工删除会话清理。

每次运行会生成唯一测试手机号、员工账号、客户和临时房间。脚本结束时只删除本次创建的数据，恢复临时房间状态，并校验测试会话、预订、房间和审计日志没有残留。

## 后端单元测试

```powershell
cd D:\hotel\backend
mvn test
```

单元测试位于 `backend/src/test`，覆盖员工换房房态同步、游客账号隔离、房间编辑约束、已有客户绑定和排班候选角色过滤。

## 前端浏览器测试

```powershell
cd D:\hotel\frontend
npm run visual:check
```

测试脚本位于 `frontend/scripts/visual-check.mjs`，截图输出到 `frontend/artifacts`。脚本会验证桌面与移动端布局、路由权限、图表渲染、跨游客/员工入口登录，并在结束时注销测试会话。
