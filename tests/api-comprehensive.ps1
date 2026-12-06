$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8080/api'
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$results = [System.Collections.Generic.List[object]]::new()
$testBookings = [System.Collections.Generic.List[string]]::new()
$tempGuestPhone = '13900008888'
$tempEmployeeName = 'qa_employee'

function Add-Result([string]$name, [bool]$passed, [string]$detail = '') {
    $results.Add([pscustomobject]@{ Name = $name; Passed = $passed; Detail = $detail })
}

function Call-Api {
    param([string]$Method, [string]$Path, $Body = $null, [string]$Token = '', [string]$Origin = 'http://127.0.0.1:5173')
    $headers = @{ Origin = $Origin }
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    $params = @{ Method = $Method; Uri = "$base$Path"; Headers = $headers; UseBasicParsing = $true; SkipHttpErrorCheck = $true; TimeoutSec = 30 }
    if ($null -ne $Body) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = ($Body | ConvertTo-Json -Depth 8 -Compress)
    }
    $response = Invoke-WebRequest @params
    $json = $null
    if ($response.Content) { try { $json = $response.Content | ConvertFrom-Json } catch {} }
    return [pscustomobject]@{ Status = [int]$response.StatusCode; Json = $json; Raw = $response.Content }
}

try {
    $adminLogin = Call-Api POST "/auth/login" @{ username='admin'; password='Admin@123' }
    $adminToken = $adminLogin.Json.data.token
   Add-Result '管理员登录' ($adminLogin.Status -eq 200 -and $adminLogin.Json.code -eq 200)

    $employeeLogin = Call-Api POST "/auth/login" @{ username='employee'; password='Staff@123' }
    $employeeToken = $employeeLogin.Json.data.token
    Add-Result '员工登录' ($employeeLogin.Status -eq 200 -and $employeeLogin.Json.code -eq 200)

    $guestLogin = Call-Api POST "/guest/auth/login" @{ phone='13900002001'; password='Guest@123' }
    $guestToken = $guestLogin.Json.data.token
    Add-Result '游客登录' ($guestLogin.Status -eq 200 -and $guestLogin.Json.code -eq 200)

    $wrongGuest = Call-Api POST "/guest/auth/login" @{ phone='13900002001'; password='wrong-password' }
    Add-Result '游客错误密码被拒绝' ($wrongGuest.Json.code -eq 401)

    $staffGuestLogin = Call-Api POST "/auth/login" @{ username='13900002001'; password='Guest@123' }
    Add-Result '游客不能进入员工登录入口' ($staffGuestLogin.Json.code -eq 403)

    $guestInternal = Call-Api GET "/bookings?current=1&size=1" $null $guestToken
    Add-Result '游客不能访问员工预订接口' ($guestInternal.Status -eq 403)

    $guestConfirm = Call-Api POST "/bookings/1/confirm" $null $guestToken
    Add-Result '游客不能确认订单' ($guestConfirm.Status -eq 403)

    $unauthProfile = Call-Api GET "/guest/profile"
    Add-Result '未登录不能访问游客资料' ($unauthProfile.Status -eq 401)

    $properties = Call-Api GET "/public/properties"
    Add-Result '匿名浏览营业门店' ($properties.Status -eq 200 -and $properties.Json.data.Count -ge 1)

    $badDate = Call-Api GET "/public/availability?propertyId=1&checkInDate=2026-12-10&checkOutDate=2026-12-09&guestCount=2"
    Add-Result '退房早于入住被拒绝' ($badDate.Json.code -eq 400)

    $pastDate = Call-Api GET "/public/availability?propertyId=1&checkInDate=2020-01-01&checkOutDate=2020-01-03&guestCount=2"
    Add-Result '过去日期查房被拒绝' ($pastDate.Json.code -eq 400)

    $duplicateRegister = Call-Api POST "/guest/auth/register" @{ name='重复游客'; phone='13900002001'; password='Guest@123'; email='dup@example.com' }
    Add-Result '重复手机号注册被拒绝' ($duplicateRegister.Json.code -eq 400)

    $guestAccounts = Call-Api GET "/admin/guests?current=1&size=20" $null $adminToken
    $demoGuestAccount = $guestAccounts.Json.data.records | Where-Object { $_.phone -eq '13900002001' } | Select-Object -First 1
    $deleteGuestCustomer = Call-Api DELETE "/customers/$($demoGuestAccount.customerId)" $null $adminToken
    Add-Result '游客关联客户档案不能直接删除' ($deleteGuestCustomer.Json.code -eq 400)

    $tempGuest = Call-Api POST "/guest/auth/register" @{ name='越权测试游客'; phone=$tempGuestPhone; password='Test@123'; email='qa-guest@example.com' }
    $tempGuestLogin = Call-Api POST "/guest/auth/login" @{ phone=$tempGuestPhone; password='Test@123' }
    $tempGuestToken = $tempGuestLogin.Json.data.token
    Add-Result '新游客注册并登录' ($tempGuest.Status -eq 200 -and $tempGuestLogin.Json.code -eq 200)

    $guestOrders = Call-Api GET "/guest/bookings?current=1&size=20" $null $guestToken
    $demoBooking = $guestOrders.Json.data.records | Where-Object { $_.source -eq 'GUEST' } | Select-Object -First 1
    $crossCancel = Call-Api POST "/guest/bookings/$($demoBooking.id)/cancel" $null $tempGuestToken
    Add-Result '游客不能取消他人订单' ($crossCancel.Json.code -eq 403)

    $tempGuestAccount = (Call-Api GET "/admin/guests?current=1&size=20" $null $adminToken).Json.data.records | Where-Object { $_.phone -eq $tempGuestPhone } | Select-Object -First 1
    $disableGuest = Call-Api PUT "/admin/guests/$($tempGuestAccount.userId)/status" @{ status=0 } $adminToken
    $disabledProfile = Call-Api GET "/guest/profile" $null $tempGuestToken
    Add-Result '停用游客后旧令牌立即失效' ($disableGuest.Json.code -eq 200 -and $disabledProfile.Status -eq 401)
    [void](Call-Api PUT "/admin/guests/$($tempGuestAccount.userId)/status" @{ status=1 } $adminToken)

    $pastBooking = Call-Api POST "/guest/bookings" @{ propertyId=1; roomId=1; checkInDate='2020-01-01'; checkOutDate='2020-01-03'; guestCount=2; remark='qa-past' } $guestToken
    Add-Result '游客不能预订过去日期' ($pastBooking.Json.code -eq 400)

    $capacityBooking = Call-Api POST "/guest/bookings" @{ propertyId=1; roomId=1; checkInDate='2027-01-20'; checkOutDate='2027-01-22'; guestCount=8; remark='qa-capacity' } $guestToken
    Add-Result '超过房型容量被拒绝' ($capacityBooking.Json.code -eq 400)

    $mismatchBooking = Call-Api POST "/guest/bookings" @{ propertyId=2; roomId=1; checkInDate='2027-01-20'; checkOutDate='2027-01-22'; guestCount=2; remark='qa-mismatch' } $guestToken
    Add-Result '房间与门店不匹配被拒绝' ($mismatchBooking.Json.code -eq 400)

    $availableOne = Call-Api GET "/public/availability?propertyId=2&checkInDate=2027-02-10&checkOutDate=2027-02-12&guestCount=2"
    $roomForMulti = $availableOne.Json.data | Select-Object -First 1
    $bookingA = Call-Api POST "/guest/bookings" @{ propertyId=2; roomId=$roomForMulti.roomId; checkInDate='2027-02-10'; checkOutDate='2027-02-12'; guestCount=2; remark='qa-multi-a' } $guestToken
    $bookingB = Call-Api POST "/guest/bookings" @{ propertyId=2; roomId=$roomForMulti.roomId; checkInDate='2027-03-10'; checkOutDate='2027-03-12'; guestCount=2; remark='qa-multi-b' } $guestToken
    if ($bookingA.Json.code -eq 200) { $testBookings.Add($bookingA.Json.data.bookingNo) }
    if ($bookingB.Json.code -eq 200) { $testBookings.Add($bookingB.Json.data.bookingNo) }
    Add-Result '同一房间可创建不重叠未来订单' ($bookingA.Json.code -eq 200 -and $bookingB.Json.code -eq 200)
    [void](Call-Api POST "/guest/bookings/$($bookingA.Json.data.id)/cancel" $null $guestToken)
    $roomAfterOneCancel = (Call-Api GET "/rooms?current=1&size=20&propertyId=2" $null $employeeToken).Json.data.records | Where-Object { $_.id -eq $roomForMulti.roomId }
    Add-Result '取消一个订单不会释放仍有其他订单的房间' ($roomAfterOneCancel.status -eq 'RESERVED')
    [void](Call-Api POST "/guest/bookings/$($bookingB.Json.data.id)/cancel" $null $guestToken)
    $roomAfterAllCancel = (Call-Api GET "/rooms?current=1&size=20&propertyId=2" $null $employeeToken).Json.data.records | Where-Object { $_.id -eq $roomForMulti.roomId }
    Add-Result '全部有效订单取消后房间恢复空闲' ($roomAfterAllCancel.status -eq 'AVAILABLE')

    $availableConcurrent = Call-Api GET "/public/availability?propertyId=1&checkInDate=2027-04-10&checkOutDate=2027-04-12&guestCount=2"
    $roomConcurrent = $availableConcurrent.Json.data | Select-Object -First 1
    $payload = @{ propertyId=1; roomId=$roomConcurrent.roomId; checkInDate='2027-04-10'; checkOutDate='2027-04-12'; guestCount=2; remark='qa-concurrent' } | ConvertTo-Json -Compress
    $jobScript = {
        param($uri, $token, $body)
        try {
            $headers = @{ Authorization = "Bearer $token"; Origin = 'http://127.0.0.1:5173' }
            $r = Invoke-RestMethod -Method Post -Uri $uri -Headers $headers -ContentType 'application/json; charset=utf-8' -Body $body -TimeoutSec 30
            [pscustomobject]@{ Code = $r.code; BookingNo = $r.data.bookingNo; Status = $r.data.status }
        } catch {
            [pscustomobject]@{ Code = $_.Exception.Response.StatusCode.value__; BookingNo = $null; Status = 'HTTP_ERROR' }
        }
    }
    $job1 = Start-Job -ScriptBlock $jobScript -ArgumentList "$base/guest/bookings", $guestToken, $payload
    $job2 = Start-Job -ScriptBlock $jobScript -ArgumentList "$base/guest/bookings", $guestToken, $payload
    Wait-Job $job1, $job2 | Out-Null
    $concurrentResults = @(Receive-Job $job1; Receive-Job $job2)
    Remove-Job $job1, $job2 -Force
    $concurrentResults | Where-Object { $_.Code -eq 200 -and $_.BookingNo } | ForEach-Object { $testBookings.Add($_.BookingNo) }
    $successCount = ($concurrentResults | Where-Object { $_.Code -eq 200 }).Count
    $conflictCount = ($concurrentResults | Where-Object { $_.Code -eq 400 }).Count
    Add-Result '并发提交同一房间同日期仅一单成功' ($successCount -eq 1 -and $conflictCount -eq 1) (($concurrentResults | ConvertTo-Json -Compress))

    $staffOptions = Call-Api GET "/schedules/employees" $null $employeeToken
    Add-Result '排班候选只包含内部员工' (($staffOptions.Json.data | Where-Object { $_.role -eq 'GUEST' }).Count -eq 0)

    $switchOldRoom = $null
    $switchNewRoom = $null
    $switchProperty = $null
    foreach ($property in @(1, 2)) {
        $available = Call-Api GET "/public/availability?propertyId=$property&checkInDate=2027-06-10&checkOutDate=2027-06-12&guestCount=2"
        $availableIds = @($available.Json.data | ForEach-Object { $_.roomId })
        $availableRoomRows = (Call-Api GET "/rooms?current=1&size=100&propertyId=$property&status=AVAILABLE" $null $employeeToken).Json.data.records
        $eligible = @($availableRoomRows | Where-Object { $availableIds -contains $_.id })
        if ($eligible.Count -ge 2) {
            $switchProperty = $property
            $switchOldRoom = $eligible[0]
            $switchNewRoom = $eligible[1]
            break
        }
    }
    if ($switchOldRoom -and $switchNewRoom) {
        $switchCreate = Call-Api POST '/bookings' @{ propertyId=$switchProperty; roomId=$switchOldRoom.id; customerId=1; checkInDate='2027-06-10'; checkOutDate='2027-06-12'; guestCount=2; remark='qa-room-switch' } $employeeToken
        if ($switchCreate.Json.code -eq 200) { $testBookings.Add($switchCreate.Json.data.bookingNo) }
        $switchUpdate = Call-Api PUT "/bookings/$($switchCreate.Json.data.id)" @{ propertyId=$switchProperty; roomId=$switchNewRoom.id; customerId=1; checkInDate='2027-06-10'; checkOutDate='2027-06-12'; guestCount=2; remark='qa-room-switch-updated' } $employeeToken
        $roomsAfterSwitch = (Call-Api GET "/rooms?current=1&size=100&propertyId=$switchProperty" $null $employeeToken).Json.data.records
        $oldRoomAfter = $roomsAfterSwitch | Where-Object { $_.id -eq $switchOldRoom.id }
        $newRoomAfter = $roomsAfterSwitch | Where-Object { $_.id -eq $switchNewRoom.id }
        Add-Result '员工换房同步释放旧房并占用新房' ($switchCreate.Json.code -eq 200 -and $switchUpdate.Json.code -eq 200 -and $oldRoomAfter.status -eq 'AVAILABLE' -and $newRoomAfter.status -eq 'RESERVED')
        [void](Call-Api POST "/bookings/$($switchCreate.Json.data.id)/cancel" $null $employeeToken)
    } else {
        Add-Result '员工换房同步释放旧房并占用新房' $false '没有两台同时可用的测试房间'
    }
    $tempEmployee = Call-Api POST "/users" @{ username=$tempEmployeeName; password='Temp@123'; realName='联调员工'; phone='13700008888'; role='EMPLOYEE' } $adminToken
    $tempEmployeeId = $tempEmployee.Json.data.id
    Add-Result '管理员新增临时员工' ($tempEmployee.Json.code -eq 200 -and $tempEmployeeId -gt 0)
    $tempEmployeeLogin = Call-Api POST "/auth/login" @{ username=$tempEmployeeName; password='Temp@123' }
    $tempEmployeeToken = $tempEmployeeLogin.Json.data.token
    $schedule = Call-Api POST "/schedules" @{ userId=$tempEmployeeId; propertyId=1; workDate='2027-05-01'; shift='MORNING'; status='SCHEDULED'; remark='qa-schedule' } $adminToken
    Add-Result '临时员工排班创建' ($schedule.Json.code -eq 200)
    $deleteEmployee = Call-Api DELETE "/users/$tempEmployeeId" $null $adminToken
    $oldEmployeeToken = Call-Api GET "/dashboard/overview" $null $tempEmployeeToken
    $scheduleCount = [int](& $mysql --host=127.0.0.1 --port=3306 --user=root --password=123456 --database=homestay_booking --skip-column-names --execute="SELECT COUNT(*) FROM employee_schedule WHERE user_id=$tempEmployeeId;")
    Add-Result '删除员工后旧令牌失效且排班清理' ($deleteEmployee.Json.code -eq 200 -and $oldEmployeeToken.Status -eq 401 -and $scheduleCount -eq 0)

    $employeeDeleteAdmin = Call-Api DELETE "/users/1" $null $employeeToken
    Add-Result '普通员工不能删除管理员' ($employeeDeleteAdmin.Status -eq 403)
}
finally {
    $cleanupSql = @()
    if ($testBookings.Count -gt 0) {
        $quoted = ($testBookings | ForEach-Object { "'$_'" }) -join ','
        $cleanupSql += "DELETE FROM booking WHERE booking_no IN ($quoted);"
    }
    $cleanupSql += "DELETE FROM employee_schedule WHERE user_id IN (SELECT id FROM sys_user WHERE username='$tempEmployeeName');"
    $cleanupSql += "DELETE FROM login_session WHERE username IN ('$tempGuestPhone','$tempEmployeeName');"
    $cleanupSql += "DELETE FROM operation_log WHERE username IN ('$tempGuestPhone','$tempEmployeeName');"
    $cleanupSql += "DELETE FROM customer WHERE phone='$tempGuestPhone';"
    $cleanupSql += "DELETE FROM sys_user WHERE username IN ('$tempGuestPhone','$tempEmployeeName');"
    $cleanup = $cleanupSql -join ' '
    & $mysql --host=127.0.0.1 --port=3306 --user=root --password=123456 --database=homestay_booking --execute=$cleanup | Out-Null
    $results | Format-Table -AutoSize -Wrap
    $failed = @($results | Where-Object { -not $_.Passed })
    "TOTAL=$($results.Count) PASSED=$($results.Count-$failed.Count) FAILED=$($failed.Count)"
    if ($failed.Count -gt 0) { exit 1 }
}


