$ErrorActionPreference = 'Stop'

$base = 'http://127.0.0.1:8080/api'
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$dbHost = '127.0.0.1'
$dbPort = '3306'
$dbUser = 'root'
$dbPassword = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { '123456' }
$dbName = 'homestay_booking'
$origin = 'http://127.0.0.1:5173'

$results = [System.Collections.Generic.List[object]]::new()
$testSessionIds = [System.Collections.Generic.List[long]]::new()
$testBookingIds = [System.Collections.Generic.List[long]]::new()
$testCustomerIds = [System.Collections.Generic.List[long]]::new()
$testUserIds = [System.Collections.Generic.List[long]]::new()
$testRoomIds = [System.Collections.Generic.List[long]]::new()
$actorUserIds = [System.Collections.Generic.HashSet[long]]::new()
$roomStatusBefore = @{}
$statusTestRoomId = $null
$baselineLogId = 0
$baselineRoomLogId = 0
$baselineOnlineSessions = 0
$baselineSessionCount = 0

$runSuffix = [DateTime]::UtcNow.ToString('MMddHHmmssfff')
$random = Get-Random -Minimum 10000000 -Maximum 99999999
$tempGuestPhone = "139$random"
$boundCustomerPhone = "137$random"
$tempEmployeeName = "qa_employee_$runSuffix"
$tempCustomerPhone = "136$random"
$cleanupSucceeded = $false

$env:MYSQL_PWD = $dbPassword

function Add-Result([string]$name, [bool]$passed, [string]$detail = '') {
    $results.Add([pscustomobject]@{ Name = $name; Passed = $passed; Detail = $detail })
}

function Invoke-Sql([string]$sql) {
    $output = & $mysql --host=$dbHost --port=$dbPort --user=$dbUser --database=$dbName `
        --batch --skip-column-names "--execute=$sql"
    if ($LASTEXITCODE -ne 0) {
        throw "MySQL command failed with exit code $LASTEXITCODE"
    }
    return $output
}

function Scalar-Sql([string]$sql) {
    $output = @(Invoke-Sql $sql)
    if ($output.Count -eq 0) {
        return $null
    }
    return $output[0]
}

function Call-Api {
    param(
        [string]$Method,
        [string]$Path,
        $Body = $null,
        [string]$Token = '',
        [string]$RawBody = ''
    )
    $headers = @{ Origin = $origin }
    if ($Token) {
        $headers.Authorization = "Bearer $Token"
    }
    $params = @{
        Method = $Method
        Uri = "$base$Path"
        Headers = $headers
        UseBasicParsing = $true
        SkipHttpErrorCheck = $true
        TimeoutSec = 30
    }
    if ($RawBody) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = $RawBody
    } elseif ($null -ne $Body) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = ($Body | ConvertTo-Json -Depth 8 -Compress)
    }
    $response = Invoke-WebRequest @params
    $json = $null
    if ($response.Content) {
        try {
            $json = $response.Content | ConvertFrom-Json
        } catch {
            $json = $null
        }
    }
    return [pscustomobject]@{
        Status = [int]$response.StatusCode
        Json = $json
        Raw = $response.Content
    }
}

function Track-Login($response) {
    if ($response.Json?.data?.user?.sessionId) {
        $sessionId = [long]$response.Json.data.user.sessionId
        if (-not $testSessionIds.Contains($sessionId)) {
            $testSessionIds.Add($sessionId)
        }
        $userId = [long]$response.Json.data.user.id
        [void]$actorUserIds.Add($userId)
    }
}

function Track-TestUser([long]$userId) {
    if ($userId -gt 0 -and -not $testUserIds.Contains($userId)) {
        $testUserIds.Add($userId)
        [void]$actorUserIds.Add($userId)
    }
}

function Track-TestCustomer([long]$customerId) {
    if ($customerId -gt 0 -and -not $testCustomerIds.Contains($customerId)) {
        $testCustomerIds.Add($customerId)
    }
}

function Track-RoomStatus([long]$roomId) {
    if (-not $roomStatusBefore.ContainsKey($roomId)) {
        $status = Scalar-Sql "SELECT status FROM room WHERE id=$roomId"
        if ($status) {
            $roomStatusBefore[$roomId] = [string]$status
        }
    }
}

function Track-Booking($booking) {
    if ($booking?.id) {
        $bookingId = [long]$booking.id
        if (-not $testBookingIds.Contains($bookingId)) {
            $testBookingIds.Add($bookingId)
        }
    }
}

function Date-Offset([int]$days) {
    return (Get-Date).Date.AddDays($days).ToString('yyyy-MM-dd')
}

function Sql-IdList($ids) {
    $values = @($ids | Where-Object { $_ } | ForEach-Object { [long]$_ } | Select-Object -Unique)
    if ($values.Count -eq 0) {
        return '0'
    }
    return ($values -join ',')
}

try {
    $baselineLogId = [long](Scalar-Sql "SELECT COALESCE(MAX(id),0) FROM operation_log")
    $baselineRoomLogId = [long](Scalar-Sql "SELECT COALESCE(MAX(id),0) FROM room_status_log")
    $baselineOnlineSessions = [int](Scalar-Sql "SELECT COUNT(*) FROM login_session WHERE online_status='ONLINE'")
    $baselineSessionCount = [int](Scalar-Sql "SELECT COUNT(*) FROM login_session")

    $adminLogin = Call-Api POST '/auth/login' @{ username='admin'; password='Admin@123' }
    Track-Login $adminLogin
    $adminToken = $adminLogin.Json.data.token
    $adminUserId = [long]$adminLogin.Json.data.user.id
    Add-Result '管理员登录' ($adminLogin.Status -eq 200 -and $adminLogin.Json.code -eq 200)

    $employeeLogin = Call-Api POST '/auth/login' @{ username='employee'; password='Staff@123' }
    Track-Login $employeeLogin
    $employeeToken = $employeeLogin.Json.data.token
    Add-Result '员工登录' ($employeeLogin.Status -eq 200 -and $employeeLogin.Json.code -eq 200)

    $guestLogin = Call-Api POST '/guest/auth/login' @{ phone='13900002001'; password='Guest@123' }
    Track-Login $guestLogin
    $guestToken = $guestLogin.Json.data.token
    Add-Result '游客登录' ($guestLogin.Status -eq 200 -and $guestLogin.Json.code -eq 200)

    $wrongGuest = Call-Api POST '/guest/auth/login' @{ phone='13900002001'; password='wrong-password' }
    Add-Result '游客错误密码返回 HTTP 401' ($wrongGuest.Status -eq 401 -and $wrongGuest.Json.code -eq 401)

    $staffGuestLogin = Call-Api POST '/auth/login' @{ username='13900002001'; password='Guest@123' }
    Add-Result '游客不能进入员工登录入口' ($staffGuestLogin.Status -eq 403 -and $staffGuestLogin.Json.code -eq 403)

    $emptyGuest = Call-Api POST '/guest/auth/register' @{
        name='空字段测试'; phone=$null; password=$null; email='qa@example.com'
    }
    Add-Result '游客注册空手机号和密码返回 HTTP 400' ($emptyGuest.Status -eq 400 -and $emptyGuest.Json.code -eq 400)

    $malformedJson = Call-Api POST '/guest/auth/register' -RawBody '{"name":'
    Add-Result 'malformed JSON 返回 HTTP 400' ($malformedJson.Status -eq 400 -and $malformedJson.Json.code -eq 400)

    $missingParameters = Call-Api GET '/public/availability?propertyId=1'
    Add-Result '缺少查房参数返回 HTTP 400' ($missingParameters.Status -eq 400 -and $missingParameters.Json.code -eq 400)

    $badDate = Call-Api GET '/public/availability?propertyId=1&checkInDate=2026-12-10&checkOutDate=2026-12-09&guestCount=2'
    Add-Result '退房早于入住返回 HTTP 400' ($badDate.Status -eq 400 -and $badDate.Json.code -eq 400)

    $pastDate = Call-Api GET '/public/availability?propertyId=1&checkInDate=2020-01-01&checkOutDate=2020-01-03&guestCount=2'
    Add-Result '过去日期查房返回 HTTP 400' ($pastDate.Status -eq 400 -and $pastDate.Json.code -eq 400)

    $guestInternal = Call-Api GET '/bookings?current=1&size=1' $null $guestToken
    Add-Result '游客不能访问员工预订接口' ($guestInternal.Status -eq 403)

    $duplicateRegister = Call-Api POST '/guest/auth/register' @{
        name='重复游客'; phone='13900002001'; password='Guest@123'; email='dup@example.com'
    }
    Add-Result '重复手机号注册被拒绝' ($duplicateRegister.Status -eq 400 -and $duplicateRegister.Json.code -eq 400)

    $guestAccounts = Call-Api GET '/admin/guests?current=1&size=20' $null $adminToken
    $demoGuestAccount = $guestAccounts.Json.data.records |
        Where-Object { $_.phone -eq '13900002001' } |
        Select-Object -First 1
    $demoGuestUserId = [long]$demoGuestAccount.userId

    $updateGuestViaStaff = Call-Api PUT "/users/$demoGuestUserId" @{
        realName='不应成功'; phone='13900002001'; role='EMPLOYEE'; status=1
    } $adminToken
    $resetGuestViaStaff = Call-Api PUT "/users/$demoGuestUserId/password" @{ password='Hacked@123' } $adminToken
    $deleteGuestViaStaff = Call-Api DELETE "/users/$demoGuestUserId" $null $adminToken
    Add-Result '员工接口拒绝修改游客角色' ($updateGuestViaStaff.Status -eq 400 -and $updateGuestViaStaff.Json.code -eq 400)
    Add-Result '员工接口拒绝重置游客密码' ($resetGuestViaStaff.Status -eq 400 -and $resetGuestViaStaff.Json.code -eq 400)
    Add-Result '员工接口拒绝删除游客账号' ($deleteGuestViaStaff.Status -eq 400 -and $deleteGuestViaStaff.Json.code -eq 400)
    $demoGuestStillExists = [int](Scalar-Sql "SELECT COUNT(*) FROM sys_user WHERE id=$demoGuestUserId")
    $demoCustomerStillLinked = [int](Scalar-Sql "SELECT COUNT(*) FROM customer WHERE user_id=$demoGuestUserId")
    Add-Result '游客账号与客户档案保持完整' ($demoGuestStillExists -eq 1 -and $demoCustomerStillLinked -eq 1)

    $tempGuest = Call-Api POST '/guest/auth/register' @{
        name='自动化游客'; phone=$tempGuestPhone; password='Test@123'; email='qa-guest@example.com'
    }
    $tempGuestLogin = Call-Api POST '/guest/auth/login' @{ phone=$tempGuestPhone; password='Test@123' }
    Track-Login $tempGuestLogin
    $tempGuestToken = $tempGuestLogin.Json.data.token
    $tempGuestUserId = [long]$tempGuestLogin.Json.data.user.id
    Track-TestUser $tempGuestUserId
    $tempGuestCustomerId = [long](Scalar-Sql "SELECT id FROM customer WHERE user_id=$tempGuestUserId")
    Track-TestCustomer $tempGuestCustomerId
    Add-Result '新游客注册并登录' ($tempGuest.Status -eq 200 -and $tempGuestLogin.Status -eq 200)

    $testRoomA = Call-Api POST '/rooms' @{
        propertyId=1; roomTypeId=1; roomNo="QA${runSuffix}A"; floor=9; status='AVAILABLE'; notes='自动化测试房间 A'
    } $adminToken
    $testRoomB = Call-Api POST '/rooms' @{
        propertyId=1; roomTypeId=1; roomNo="QA${runSuffix}B"; floor=9; status='AVAILABLE'; notes='自动化测试房间 B'
    } $adminToken
    $testRoomC = Call-Api POST '/rooms' @{
        propertyId=1; roomTypeId=1; roomNo="QA${runSuffix}C"; floor=9; status='AVAILABLE'; notes='自动化测试房间 C'
    } $adminToken
    $testRoomAId = [long]$testRoomA.Json.data.id
    $testRoomBId = [long]$testRoomB.Json.data.id
    $testRoomCId = [long]$testRoomC.Json.data.id
    if ($testRoomAId -gt 0) { $testRoomIds.Add($testRoomAId) }
    if ($testRoomBId -gt 0) { $testRoomIds.Add($testRoomBId) }
    if ($testRoomCId -gt 0) { $testRoomIds.Add($testRoomCId) }
    Add-Result '创建隔离测试房间' (
        $testRoomA.Status -eq 200 -and $testRoomB.Status -eq 200 -and
        $testRoomC.Status -eq 200 -and
        $testRoomAId -gt 0 -and $testRoomBId -gt 0 -and $testRoomCId -gt 0
    )

    $staffCustomer = Call-Api POST '/customers' @{
        name='待绑定客户'; phone=$boundCustomerPhone; idCard='QA-BIND'; email='bind@example.com'; remark='自动化绑定测试'
    } $adminToken
    $staffCustomerId = [long]$staffCustomer.Json.data.id
    Track-TestCustomer $staffCustomerId
    $unboundCustomers = Call-Api GET '/admin/guests/unbound-customers' $null $adminToken
    $unboundFound = @($unboundCustomers.Json.data | Where-Object { $_.id -eq $staffCustomerId }).Count -eq 1
    $bindCustomer = Call-Api POST '/admin/guests/bind' @{
        customerId=$staffCustomerId; password='Bind@123'
    } $adminToken
    $boundUserId = [long](Scalar-Sql "SELECT id FROM sys_user WHERE username='$boundCustomerPhone'")
    Track-TestUser $boundUserId
    $boundCustomerLinked = [int](Scalar-Sql "SELECT COUNT(*) FROM customer WHERE id=$staffCustomerId AND user_id=$boundUserId")
    Add-Result '已有客户可开通游客账号并完成绑定' (
        $unboundFound -and $bindCustomer.Status -eq 200 -and $boundUserId -gt 0 -and $boundCustomerLinked -eq 1
    )

    $onlineBeforeBoundGuest = [int]((Call-Api GET '/dashboard/overview' $null $adminToken).Json.data.summary.onlineEmployees)
    $boundGuestLogin = Call-Api POST '/guest/auth/login' @{ phone=$boundCustomerPhone; password='Bind@123' }
    Track-Login $boundGuestLogin
    $boundGuestToken = $boundGuestLogin.Json.data.token
    $onlineAfterBoundGuest = [int]((Call-Api GET '/dashboard/overview' $null $adminToken).Json.data.summary.onlineEmployees)
    Add-Result '游客登录不影响在线员工统计' ($onlineBeforeBoundGuest -eq $onlineAfterBoundGuest)

    $guestSessions = Call-Api GET "/audit/sessions?current=1&size=10&keyword=$boundCustomerPhone" $null $adminToken
    Add-Result '员工会话列表不显示游客会话' ($guestSessions.Status -eq 200 -and $guestSessions.Json.data.total -eq 0)

    $boundProfile = Call-Api GET '/guest/profile' $null $boundGuestToken
    Add-Result '绑定客户可用原手机号登录游客端' (
        $boundGuestLogin.Status -eq 200 -and $boundProfile.Json.data.phone -eq $boundCustomerPhone
    )

    $guestOrders = Call-Api GET '/guest/bookings?current=1&size=20' $null $guestToken
    $demoBooking = $guestOrders.Json.data.records |
        Where-Object { $_.source -eq 'GUEST' } |
        Select-Object -First 1
    if ($demoBooking) {
        $crossCancel = Call-Api POST "/guest/bookings/$($demoBooking.id)/cancel" $null $tempGuestToken
        Add-Result '游客不能取消他人订单' ($crossCancel.Status -eq 403 -and $crossCancel.Json.code -eq 403)
    } else {
        Add-Result '游客不能取消他人订单' $false '没有可用的游客演示订单'
    }

    $stayStart = Date-Offset 30
    $stayEnd = Date-Offset 32
    $availableOne = Call-Api GET "/public/availability?propertyId=1&checkInDate=$stayStart&checkOutDate=$stayEnd&guestCount=2"
    $roomForMulti = $availableOne.Json.data | Where-Object { $_.roomId -eq $testRoomAId } | Select-Object -First 1
    Track-RoomStatus ([long]$roomForMulti.roomId)
    $bookingA = Call-Api POST '/guest/bookings' @{
        propertyId=1; roomId=$roomForMulti.roomId; checkInDate=$stayStart; checkOutDate=$stayEnd
        guestCount=2; remark="qa-multi-a-$runSuffix"
    } $tempGuestToken
    $bookingB = Call-Api POST '/guest/bookings' @{
        propertyId=1; roomId=$roomForMulti.roomId; checkInDate=(Date-Offset 35); checkOutDate=(Date-Offset 37)
        guestCount=2; remark="qa-multi-b-$runSuffix"
    } $tempGuestToken
    Track-Booking $bookingA.Json.data
    Track-Booking $bookingB.Json.data
    Add-Result '同一房间可创建不重叠未来订单' ($bookingA.Status -eq 200 -and $bookingB.Status -eq 200)

    [void](Call-Api POST "/guest/bookings/$($bookingA.Json.data.id)/cancel" $null $tempGuestToken)
    $roomAfterOneCancel = (Call-Api GET "/rooms?current=1&size=100&propertyId=1" $null $employeeToken).Json.data.records |
        Where-Object { $_.id -eq $roomForMulti.roomId }
    Add-Result '取消一个订单不会释放仍有其他订单的房间' ($roomAfterOneCancel.status -eq 'RESERVED')

    [void](Call-Api POST "/guest/bookings/$($bookingB.Json.data.id)/cancel" $null $tempGuestToken)
    $roomAfterAllCancel = (Call-Api GET "/rooms?current=1&size=100&propertyId=1" $null $employeeToken).Json.data.records |
        Where-Object { $_.id -eq $roomForMulti.roomId }
    Add-Result '全部有效订单取消后房间恢复空闲' ($roomAfterAllCancel.status -eq 'AVAILABLE')

    $parallelStart = Date-Offset 60
    $parallelEnd = Date-Offset 62
    $availableConcurrent = Call-Api GET "/public/availability?propertyId=1&checkInDate=$parallelStart&checkOutDate=$parallelEnd&guestCount=2"
    $roomConcurrent = $availableConcurrent.Json.data | Where-Object { $_.roomId -eq $testRoomAId } | Select-Object -First 1
    Track-RoomStatus ([long]$roomConcurrent.roomId)
    $payload = @{
        propertyId=1; roomId=$roomConcurrent.roomId; checkInDate=$parallelStart; checkOutDate=$parallelEnd
        guestCount=2; remark="qa-concurrent-$runSuffix"
    } | ConvertTo-Json -Compress
    $jobScript = {
        param($uri, $token, $body, $originHeader)
        $headers = @{ Authorization = "Bearer $token"; Origin = $originHeader }
        $response = Invoke-WebRequest -Method Post -Uri $uri -Headers $headers `
            -ContentType 'application/json; charset=utf-8' -Body $body -SkipHttpErrorCheck -TimeoutSec 30
        $json = $response.Content | ConvertFrom-Json
        [pscustomobject]@{
            Status = [int]$response.StatusCode
            Code = $json.code
            Id = $json.data.id
            BookingNo = $json.data.bookingNo
        }
    }
    $job1 = Start-Job -ScriptBlock $jobScript -ArgumentList "$base/guest/bookings", $tempGuestToken, $payload, $origin
    $job2 = Start-Job -ScriptBlock $jobScript -ArgumentList "$base/guest/bookings", $tempGuestToken, $payload, $origin
    Wait-Job $job1, $job2 | Out-Null
    $concurrentResults = @(Receive-Job $job1; Receive-Job $job2)
    Remove-Job $job1, $job2 -Force
    $concurrentResults | Where-Object { $_.Code -eq 200 } | ForEach-Object {
        if ($_.Id) { [void]$testBookingIds.Add([long]$_.Id) }
    }
    $successCount = @($concurrentResults | Where-Object { $_.Code -eq 200 }).Count
    $conflictCount = @($concurrentResults | Where-Object { $_.Code -eq 400 }).Count
    Add-Result '并发提交同一房间同日期仅一单成功' (
        $successCount -eq 1 -and $conflictCount -eq 1
    ) ($concurrentResults | ConvertTo-Json -Compress)
    $concurrentSuccess = $concurrentResults | Where-Object { $_.Code -eq 200 } | Select-Object -First 1
    if ($concurrentSuccess?.Id) {
        [void](Call-Api POST "/guest/bookings/$($concurrentSuccess.Id)/cancel" $null $tempGuestToken)
    }

    $bookedRoom = (Call-Api GET '/rooms?current=1&size=100' $null $employeeToken).Json.data.records |
        Where-Object { $_.hasBookings -eq $true } |
        Select-Object -First 1
    if ($bookedRoom) {
        $statusEdit = Call-Api PUT "/rooms/$($bookedRoom.id)" @{
            propertyId=$bookedRoom.propertyId; roomTypeId=$bookedRoom.roomTypeId; roomNo=$bookedRoom.roomNo
            floor=$bookedRoom.floor; status=($(if ($bookedRoom.status -eq 'CLEANING') { 'AVAILABLE' } else { 'CLEANING' }))
            notes=$bookedRoom.notes
        } $employeeToken
        $structureEdit = Call-Api PUT "/rooms/$($bookedRoom.id)" @{
            propertyId=$bookedRoom.propertyId; roomTypeId=$bookedRoom.roomTypeId; roomNo="QA$random"
            floor=$bookedRoom.floor; status=$bookedRoom.status; notes=$bookedRoom.notes
        } $employeeToken
        Add-Result '房间编辑不能直接修改房态' ($statusEdit.Status -eq 400 -and $statusEdit.Json.code -eq 400)
        Add-Result '有预订的房间不能修改门店房型或房号' (
            $structureEdit.Status -eq 400 -and $structureEdit.Json.code -eq 400
        )
    } else {
        Add-Result '房间编辑不能直接修改房态' $false '没有带预订的房间'
        Add-Result '有预订的房间不能修改门店房型或房号' $false '没有带预订的房间'
    }

    $statusRoom = (Call-Api GET '/rooms?current=1&size=100' $null $employeeToken).Json.data.records |
        Select-Object -First 1
    $statusTestRoomId = [long]$statusRoom.id
    Track-RoomStatus $statusTestRoomId
    $logsBefore = (Call-Api GET "/rooms/$statusTestRoomId/status-logs" $null $employeeToken).Json.data.Count
    $targetStatus = if ($statusRoom.status -eq 'CLEANING') { 'AVAILABLE' } else { 'CLEANING' }
    $statusChange = Call-Api PUT "/rooms/$statusTestRoomId/status" @{
        status=$targetStatus; notes='自动化测试房态日志'
    } $employeeToken
    $logsAfterResponse = Call-Api GET "/rooms/$statusTestRoomId/status-logs" $null $employeeToken
    $logsAfter = $logsAfterResponse.Json.data.Count
    $latestLog = $logsAfterResponse.Json.data | Select-Object -First 1
    Add-Result '房间调度会写入房态变更日志' (
        $statusChange.Status -eq 200 -and $logsAfter -eq ($logsBefore + 1) -and $latestLog.afterStatus -eq $targetStatus
    )

    $switchOldRoom = $null
    $switchNewRoom = $null
    $switchProperty = 1
    $switchStart = Date-Offset 80
    $switchEnd = Date-Offset 82
    $switchRooms = (Call-Api GET '/rooms?current=1&size=100&propertyId=1' $null $employeeToken).Json.data.records
    $switchOldRoom = $switchRooms | Where-Object { $_.id -eq $testRoomCId } | Select-Object -First 1
    $switchNewRoom = $switchRooms | Where-Object { $_.id -eq $testRoomBId } | Select-Object -First 1
    if ($switchOldRoom -and $switchNewRoom) {
        Track-RoomStatus ([long]$switchOldRoom.id)
        Track-RoomStatus ([long]$switchNewRoom.id)
        $switchCreate = Call-Api POST '/bookings' @{
            propertyId=$switchProperty; roomId=$switchOldRoom.id; customerId=$tempGuestCustomerId
            checkInDate=$switchStart; checkOutDate=$switchEnd; guestCount=2; remark="qa-room-switch-$runSuffix"
        } $employeeToken
        Track-Booking $switchCreate.Json.data
        $switchUpdate = Call-Api PUT "/bookings/$($switchCreate.Json.data.id)" @{
            propertyId=$switchProperty; roomId=$switchNewRoom.id; customerId=$tempGuestCustomerId
            checkInDate=$switchStart; checkOutDate=$switchEnd; guestCount=2; remark="qa-room-switch-updated-$runSuffix"
        } $employeeToken
        $roomsAfterSwitch = (Call-Api GET "/rooms?current=1&size=100&propertyId=$switchProperty" $null $employeeToken).Json.data.records
        $oldRoomAfter = $roomsAfterSwitch | Where-Object { $_.id -eq $switchOldRoom.id }
        $newRoomAfter = $roomsAfterSwitch | Where-Object { $_.id -eq $switchNewRoom.id }
        Add-Result '员工换房同步释放旧房并占用新房' (
            $switchCreate.Status -eq 200 -and $switchUpdate.Status -eq 200 -and
            $oldRoomAfter.status -eq 'AVAILABLE' -and $newRoomAfter.status -eq 'RESERVED'
        ) (
            "create=$($switchCreate.Status)/$($switchCreate.Json.code) " +
            "update=$($switchUpdate.Status)/$($switchUpdate.Json.code) " +
            "old=$($oldRoomAfter.status) new=$($newRoomAfter.status) " +
            "message=$($switchUpdate.Json.message)"
        )
    } else {
        Add-Result '员工换房同步释放旧房并占用新房' $false '没有两台同时可用的测试房间'
    }

    $tempEmployee = Call-Api POST '/users' @{
        username=$tempEmployeeName; password='Temp@123'; realName='联调员工'
        phone="135$random"; role='EMPLOYEE'
    } $adminToken
    $tempEmployeeId = [long]$tempEmployee.Json.data.id
    Track-TestUser $tempEmployeeId
    Add-Result '管理员新增临时员工' ($tempEmployee.Status -eq 200 -and $tempEmployeeId -gt 0)
    $tempEmployeeLogin = Call-Api POST '/auth/login' @{ username=$tempEmployeeName; password='Temp@123' }
    Track-Login $tempEmployeeLogin
    $tempEmployeeToken = $tempEmployeeLogin.Json.data.token
    $schedule = Call-Api POST '/schedules' @{
        userId=$tempEmployeeId; propertyId=1; workDate=(Date-Offset 120)
        shift='MORNING'; status='SCHEDULED'; remark="qa-schedule-$runSuffix"
    } $adminToken
    Add-Result '临时员工排班创建' ($schedule.Status -eq 200)
    $deleteEmployee = Call-Api DELETE "/users/$tempEmployeeId" $null $adminToken
    $oldEmployeeToken = Call-Api GET '/dashboard/overview' $null $tempEmployeeToken
    $scheduleCount = [int](Scalar-Sql "SELECT COUNT(*) FROM employee_schedule WHERE user_id=$tempEmployeeId")
    Add-Result '删除员工后旧令牌失效且排班清理' (
        $deleteEmployee.Status -eq 200 -and $oldEmployeeToken.Status -eq 401 -and $scheduleCount -eq 0
    )

    $employeeDeleteAdmin = Call-Api DELETE '/users/1' $null $employeeToken
    Add-Result '普通员工不能删除管理员' ($employeeDeleteAdmin.Status -eq 403)

    $demoTodayDate = Scalar-Sql "SELECT check_in_date FROM booking WHERE booking_no='DEMO-D0-A'"
    $demoTrendDate = Scalar-Sql "SELECT check_in_date FROM booking WHERE booking_no='DEMO-D13-A'"
    $expectedToday = (Get-Date).ToString('yyyy-MM-dd')
    $expectedTrend = (Get-Date).Date.AddDays(-14).ToString('yyyy-MM-dd')
    Add-Result '演示订单日期随启动日期刷新' (
        ([string]$demoTodayDate).StartsWith($expectedToday) -and
        ([string]$demoTrendDate).StartsWith($expectedTrend)
    )
} finally {
    try {
        if ($testBookingIds.Count -gt 0) {
            $bookingIds = Sql-IdList $testBookingIds
            [void](Invoke-Sql "UPDATE booking SET status='CANCELLED' WHERE id IN ($bookingIds)")
            [void](Invoke-Sql "DELETE FROM booking WHERE id IN ($bookingIds)")
        }
        if ($tempGuestCustomerId) {
            [void](Invoke-Sql "DELETE FROM booking WHERE customer_id=$tempGuestCustomerId")
        }
        if ($testRoomIds.Count -gt 0) {
            $testRoomIdsSql = Sql-IdList $testRoomIds
            [void](Invoke-Sql "DELETE FROM room_status_log WHERE room_id IN ($testRoomIdsSql)")
            [void](Invoke-Sql "DELETE FROM room WHERE id IN ($testRoomIdsSql)")
        }
        foreach ($roomId in $roomStatusBefore.Keys) {
            $status = $roomStatusBefore[$roomId]
            [void](Invoke-Sql "UPDATE room SET status='$status', updated_at=NOW() WHERE id=$roomId")
        }
        if ($statusTestRoomId) {
            [void](Invoke-Sql "DELETE FROM room_status_log WHERE id > $baselineRoomLogId AND room_id=$statusTestRoomId")
        }
        if ($testSessionIds.Count -gt 0) {
            [void](Invoke-Sql "DELETE FROM login_session WHERE id IN ($(Sql-IdList $testSessionIds))")
        }
        if ($testUserIds.Count -gt 0) {
            $testUserIdsSql = Sql-IdList $testUserIds
            [void](Invoke-Sql "DELETE FROM employee_schedule WHERE user_id IN ($testUserIdsSql)")
            [void](Invoke-Sql "DELETE FROM login_session WHERE user_id IN ($testUserIdsSql)")
        }
        if ($actorUserIds.Count -gt 0) {
            [void](Invoke-Sql "DELETE FROM operation_log WHERE id > $baselineLogId AND user_id IN ($(Sql-IdList $actorUserIds))")
        }
        if ($testCustomerIds.Count -gt 0) {
            [void](Invoke-Sql "DELETE FROM customer WHERE id IN ($(Sql-IdList $testCustomerIds))")
        }
        if ($testUserIds.Count -gt 0) {
            [void](Invoke-Sql "DELETE FROM sys_user WHERE id IN ($(Sql-IdList $testUserIds))")
        }
        if ($tempEmployeeName) {
            [void](Invoke-Sql "DELETE FROM employee_schedule WHERE user_id IN (SELECT id FROM sys_user WHERE username='$tempEmployeeName')")
            [void](Invoke-Sql "DELETE FROM login_session WHERE username='$tempEmployeeName'")
            [void](Invoke-Sql "DELETE FROM operation_log WHERE id > $baselineLogId AND username='$tempEmployeeName'")
            [void](Invoke-Sql "DELETE FROM sys_user WHERE username='$tempEmployeeName'")
        }
        foreach ($phone in @($tempGuestPhone, $boundCustomerPhone, $tempCustomerPhone)) {
            [void](Invoke-Sql "DELETE FROM login_session WHERE username='$phone'")
            [void](Invoke-Sql "DELETE FROM operation_log WHERE id > $baselineLogId AND username='$phone'")
            [void](Invoke-Sql "DELETE FROM customer WHERE phone='$phone'")
            [void](Invoke-Sql "DELETE FROM sys_user WHERE username='$phone'")
        }

        $remainingTestRows = [int](Scalar-Sql @"
SELECT
    (SELECT COUNT(*) FROM sys_user WHERE username IN ('$tempGuestPhone','$boundCustomerPhone','$tempEmployeeName')) +
    (SELECT COUNT(*) FROM customer WHERE phone IN ('$tempGuestPhone','$boundCustomerPhone','$tempCustomerPhone')) +
    (SELECT COUNT(*) FROM login_session WHERE id IN ($(Sql-IdList $testSessionIds))) +
    (SELECT COUNT(*) FROM booking WHERE id IN ($(Sql-IdList $testBookingIds))) +
    (SELECT COUNT(*) FROM room WHERE id IN ($(Sql-IdList $testRoomIds)))
"@)
        $onlineAfter = [int](Scalar-Sql "SELECT COUNT(*) FROM login_session WHERE online_status='ONLINE'")
        $sessionCountAfter = [int](Scalar-Sql "SELECT COUNT(*) FROM login_session")
        $logMaxAfter = [long](Scalar-Sql "SELECT COALESCE(MAX(id),0) FROM operation_log")
        $cleanupSucceeded = (
            $remainingTestRows -eq 0 -and
            $onlineAfter -eq $baselineOnlineSessions -and
            $sessionCountAfter -eq $baselineSessionCount -and
            $logMaxAfter -le $baselineLogId
        )
        Add-Result '测试数据、会话和审计日志完成隔离清理' $cleanupSucceeded (
            "remaining=$remainingTestRows online=$onlineAfter/$baselineOnlineSessions " +
            "sessions=$sessionCountAfter/$baselineSessionCount logs=$logMaxAfter/$baselineLogId"
        )
    } catch {
        Add-Result '测试数据、会话和审计日志完成隔离清理' $false $_.Exception.Message
    }

    $results | Format-Table -AutoSize -Wrap
    $failed = @($results | Where-Object { -not $_.Passed })
    "TOTAL=$($results.Count) PASSED=$($results.Count-$failed.Count) FAILED=$($failed.Count)"
    if ($failed.Count -gt 0) {
        exit 1
    }
}
