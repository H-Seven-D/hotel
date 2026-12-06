# 自动化测试

## 后端接口综合测试

先启动后端和 MySQL，再执行：

```powershell
pwsh -NoProfile -File D:\hotel\tests\api-comprehensive.ps1
```

该脚本覆盖登录、注册、权限隔离、日期边界、容量校验、并发预订、房态释放、游客停用和员工删除会话清理。测试创建的数据会在脚本结束时清理。

## 后端单元测试

```powershell
cd D:\hotel\backend
mvn test
```

单元测试位于 `backend/src/test`，覆盖员工换房房态同步和排班候选角色过滤。

## 前端浏览器测试

```powershell
cd D:\hotel\frontend
npm run visual:check
```

测试脚本位于 `frontend/scripts/visual-check.mjs`，截图输出到 `frontend/artifacts`。
