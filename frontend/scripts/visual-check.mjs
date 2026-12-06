import { mkdir } from 'node:fs/promises'
import { chromium } from 'playwright-core'

const edgePath = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const baseUrl = process.env.VISUAL_BASE_URL || 'http://127.0.0.1:5173'
const outputDir = 'artifacts'
await mkdir(outputDir, { recursive: true })

const browser = await chromium.launch({ headless: true, executablePath: edgePath })
const consoleErrors = []
const pageErrors = []

function watch(page, options = {}) {
  page.on('console', (message) => {
    if (message.type() !== 'error') return
    if (options.allow401 && message.text().includes('401')) return
    consoleErrors.push(message.text())
  })
  page.on('pageerror', (error) => pageErrors.push(error.message))
}

async function layoutMetrics(page) {
  return page.evaluate(() => {
    const visibleButtons = Array.from(document.querySelectorAll('button')).filter((button) => {
      const rect = button.getBoundingClientRect()
      const style = window.getComputedStyle(button)
      return rect.width > 0 && rect.height > 0 && style.visibility !== 'hidden'
    })
    return {
      viewportWidth: window.innerWidth,
      documentWidth: document.documentElement.scrollWidth,
      horizontalOverflow: Math.max(document.documentElement.scrollWidth - window.innerWidth, 0),
      clippedButtons: visibleButtons
        .filter((button) => button.scrollWidth > button.clientWidth + 2 || button.scrollHeight > button.clientHeight + 2)
        .map((button) => button.innerText.trim()).filter(Boolean)
    }
  })
}

async function logoutSession(page) {
  await page.evaluate(async () => {
    const token = sessionStorage.getItem('homestay_token')
    if (token) {
      try {
        await fetch('/api/auth/logout', {
          method: 'POST',
          headers: { Authorization: `Bearer ${token}` }
        })
      } catch {
        // Session cleanup is best effort for the visual test.
      }
    }
    sessionStorage.removeItem('homestay_token')
    sessionStorage.removeItem('homestay_user')
  })
}

try {
  const guestContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const page = await guestContext.newPage()
  watch(page)
  await page.addInitScript(() => {
    localStorage.setItem('homestay_token', 'legacy-token')
    localStorage.setItem('homestay_user', JSON.stringify({ id: 1, role: 'ADMIN', username: 'legacy' }))
  })

  await page.goto(`${baseUrl}/guest/orders`, { waitUntil: 'networkidle' })
  await page.waitForURL((url) => url.pathname === '/guest/login')
  const legacySessionCleared = await page.evaluate(() => !localStorage.getItem('homestay_token') && !localStorage.getItem('homestay_user'))

  await page.goto(baseUrl, { waitUntil: 'networkidle' })
  await page.getByRole('heading', { name: /住进想去的地方/ }).waitFor()
  const heroImageLoaded = await page.locator('.guest-hero__media img').evaluate((img) => img.complete && img.naturalWidth > 0)
  await page.screenshot({ path: `${outputDir}/guest-home-desktop.png`, fullPage: true })
  const guestHomeLayout = await layoutMetrics(page)

  await page.goto(`${baseUrl}/stay/1`, { waitUntil: 'networkidle' })
  await page.locator('.stay-hero h1').waitFor()
  await page.getByRole('button', { name: '查询空闲房间' }).click()
  await page.waitForTimeout(500)
  await page.screenshot({ path: `${outputDir}/guest-stay-desktop.png`, fullPage: true })
  const stayLayout = await layoutMetrics(page)

  const bookButton = page.getByRole('button', { name: '预订此房' }).first()
  await bookButton.click()
  await page.waitForURL((url) => url.pathname === '/guest/login')
  await page.getByRole('button', { name: '游客登录' }).click()
  await page.waitForURL((url) => url.pathname === '/stay/1')
  await page.waitForLoadState('networkidle')
  const guestSessionAfterLogin = await page.evaluate(() => ({ token: Boolean(sessionStorage.getItem('homestay_token')), user: sessionStorage.getItem('homestay_user') }))
  const guestLoginWorks = page.url().includes('/stay/1')
  await page.goto(`${baseUrl}/guest/orders`, { waitUntil: 'networkidle' })
  await page.waitForTimeout(1200)
  if (!page.url().includes('/guest/orders')) {
    throw new Error(`orders redirect failed: ${page.url()}; session=${JSON.stringify(guestSessionAfterLogin)}`)
  }
  await page.getByRole('heading', { name: '我的预订' }).waitFor()
  await page.screenshot({ path: `${outputDir}/guest-orders-desktop.png`, fullPage: true })
  const guestOrdersLayout = await layoutMetrics(page)
  await page.goto(`${baseUrl}/guest/profile`, { waitUntil: 'networkidle' })
  await page.getByRole('heading', { name: '个人资料' }).waitFor()
  await logoutSession(page)

  const adminContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const adminPage = await adminContext.newPage()
  watch(adminPage)
  await adminPage.goto(`${baseUrl}/admin/login`, { waitUntil: 'networkidle' })
  await adminPage.getByPlaceholder('请输入账号').fill('admin')
  await adminPage.getByPlaceholder('请输入密码').fill('Admin@123')
  await adminPage.getByRole('button', { name: '登录系统' }).click()
  await adminPage.waitForURL('**/admin/dashboard')
  await adminPage.getByRole('heading', { name: '运营总览', level: 1 }).waitFor()
  await adminPage.waitForTimeout(1000)
  await adminPage.screenshot({ path: `${outputDir}/admin-dashboard-desktop.png`, fullPage: true })
  const adminDashboardLayout = await layoutMetrics(adminPage)
  const adminMenuVisible = await adminPage.getByRole('button', { name: '游客账号' }).isVisible()
  const routeChecks = {}
  for (const route of [
    ['properties', '门店管理'], ['rooms', '房型房间'], ['bookings', '预订入住'],
    ['customers', '客户档案'], ['schedules', '排班调度'], ['employees', '员工管理'],
    ['guests', '游客账号'], ['audit', '审计中心']
  ]) {
    await adminPage.goto(`${baseUrl}/admin/${route[0]}`, { waitUntil: 'networkidle' })
    await adminPage.getByRole('heading', { name: route[1], level: 1 }).waitFor()
    routeChecks[route[0]] = 'ok'
  }
  await adminPage.goto(`${baseUrl}/admin/guests`, { waitUntil: 'networkidle' })
  const guestBindButtonVisible = await adminPage.getByRole('button', { name: '为已有客户开通' }).isVisible()
  await adminPage.getByRole('button', { name: '为已有客户开通' }).click()
  await adminPage.getByRole('dialog').getByText('为已有客户开通游客账号', { exact: true }).waitFor()
  const guestBindDialogVisible = await adminPage.getByRole('dialog').getByText('为已有客户开通游客账号', { exact: true }).isVisible()
  await adminPage.getByRole('dialog').getByRole('button', { name: '取消' }).click()
  await adminPage.goto(`${baseUrl}/admin/bookings`, { waitUntil: 'networkidle' })
  await adminPage.screenshot({ path: `${outputDir}/admin-bookings-desktop.png`, fullPage: true })

  const employeeContext = await browser.newContext({ viewport: { width: 1280, height: 900 } })
  const employeePage = await employeeContext.newPage()
  watch(employeePage)
  await employeePage.goto(`${baseUrl}/admin/login`, { waitUntil: 'networkidle' })
  await employeePage.getByPlaceholder('请输入账号').fill('employee')
  await employeePage.getByPlaceholder('请输入密码').fill('Staff@123')
  await employeePage.getByRole('button', { name: '登录系统' }).click()
  await employeePage.waitForURL('**/admin/dashboard')
  const employeeGuestMenuVisible = await employeePage.getByRole('button', { name: '游客账号' }).isVisible()
  await employeePage.goto(`${baseUrl}/admin/guests`, { waitUntil: 'networkidle' })
  await employeePage.waitForURL('**/admin/dashboard')
  const employeeRouteRedirected = employeePage.url().endsWith('/admin/dashboard')
  await logoutSession(employeePage)

  const switchContext = await browser.newContext({ viewport: { width: 1100, height: 800 } })
  const switchPage = await switchContext.newPage()
  watch(switchPage, { allow401: true })
  await switchPage.goto(`${baseUrl}/guest/login`, { waitUntil: 'networkidle' })
  await switchPage.getByRole('button', { name: '游客登录' }).click()
  await switchPage.waitForURL('**/guest/orders')
  const oldGuestToken = await switchPage.evaluate(() => sessionStorage.getItem('homestay_token'))
  await switchPage.goto(`${baseUrl}/admin/login`, { waitUntil: 'networkidle' })
  await switchPage.getByPlaceholder('请输入账号').fill('employee')
  await switchPage.getByPlaceholder('请输入密码').fill('Staff@123')
  await switchPage.getByRole('button', { name: '登录系统' }).click()
  await switchPage.waitForURL('**/admin/dashboard')
  const oldGuestTokenStatus = await switchPage.evaluate(async (token) => {
    const response = await fetch('/api/guest/profile', {
      headers: { Authorization: `Bearer ${token}` }
    })
    return response.status
  }, oldGuestToken)
  const oldStaffToken = await switchPage.evaluate(() => sessionStorage.getItem('homestay_token'))
  await switchPage.goto(`${baseUrl}/guest/login`, { waitUntil: 'networkidle' })
  await switchPage.getByRole('button', { name: '游客登录' }).click()
  await switchPage.waitForURL('**/guest/orders')
  const oldStaffTokenStatus = await switchPage.evaluate(async (token) => {
    const response = await fetch('/api/dashboard/overview', {
      headers: { Authorization: `Bearer ${token}` }
    })
    return response.status
  }, oldStaffToken)
  await logoutSession(switchPage)
  await switchContext.close()
  const crossPortalSessionsClosed = oldGuestTokenStatus === 401 && oldStaffTokenStatus === 401

  const mobileContext = await browser.newContext({ viewport: { width: 390, height: 844 } })
  const mobilePage = await mobileContext.newPage()
  watch(mobilePage)
  await mobilePage.goto(baseUrl, { waitUntil: 'networkidle' })
  await mobilePage.getByRole('heading', { name: /住进想去的地方/ }).waitFor()
  await mobilePage.screenshot({ path: `${outputDir}/guest-home-mobile.png`, fullPage: true })
  const guestMobileLayout = await layoutMetrics(mobilePage)
  await mobilePage.locator('.guest-mobile-menu').click()
  await mobilePage.locator('.guest-mobile-panel').waitFor()
  await mobilePage.screenshot({ path: `${outputDir}/guest-mobile-menu.png`, fullPage: true })

  const guestExpiredContext = await browser.newContext({ viewport: { width: 1100, height: 800 } })
  const guestExpiredPage = await guestExpiredContext.newPage()
  watch(guestExpiredPage, { allow401: true })
  await guestExpiredPage.addInitScript(() => {
    sessionStorage.setItem('homestay_token', 'expired-guest-token')
    sessionStorage.setItem('homestay_user', JSON.stringify({ id: 999, role: 'GUEST', username: 'expired' }))
  })
  await guestExpiredPage.goto(`${baseUrl}/guest/orders`, { waitUntil: 'domcontentloaded' })
  await guestExpiredPage.waitForURL((url) => url.pathname === '/guest/login')
  const guestExpiredRedirect = guestExpiredPage.url().startsWith(`${baseUrl}/guest/login`)
  await guestExpiredContext.close()

  const staffExpiredContext = await browser.newContext({ viewport: { width: 1100, height: 800 } })
  const staffExpiredPage = await staffExpiredContext.newPage()
  watch(staffExpiredPage, { allow401: true })
  await staffExpiredPage.addInitScript(() => {
    sessionStorage.setItem('homestay_token', 'expired-staff-token')
    sessionStorage.setItem('homestay_user', JSON.stringify({ id: 998, role: 'EMPLOYEE', username: 'expired' }))
  })
  await staffExpiredPage.goto(`${baseUrl}/admin/dashboard`, { waitUntil: 'domcontentloaded' })
  await staffExpiredPage.waitForURL((url) => url.pathname === '/admin/login')
  const staffExpiredRedirect = staffExpiredPage.url().startsWith(`${baseUrl}/admin/login`)
  await staffExpiredContext.close()
  await adminPage.goto(`${baseUrl}/admin/dashboard`, { waitUntil: 'networkidle' })
  await adminPage.getByRole('heading', { name: '运营总览', level: 1 }).waitFor()
  await adminPage.waitForTimeout(1000)
  const chartPixelCheck = await adminPage.locator('canvas').first().evaluate((canvas) => {
    const ctx = canvas.getContext('2d')
    const data = ctx.getImageData(0, 0, canvas.width, canvas.height).data
    let visible = 0
    for (let i = 3; i < data.length; i += 400) if (data[i] > 0) visible += 1
    return { width: canvas.width, height: canvas.height, visible }
  })
  await logoutSession(adminPage)

  const result = {
    guestHome: 'ok', guestStay: 'ok', guestOrders: 'ok', guestProfile: 'ok',
    legacySessionCleared, guestLoginWorks, guestSessionAfterLogin, heroImageLoaded, adminMenuVisible,
    guestBindButtonVisible, guestBindDialogVisible,
    employeeGuestMenuVisible, employeeRouteRedirected, guestExpiredRedirect, staffExpiredRedirect,
    crossPortalSessionsClosed, oldGuestTokenStatus, oldStaffTokenStatus, routeChecks,
    layouts: { guestHome: guestHomeLayout, guestStay: stayLayout, guestOrders: guestOrdersLayout, adminDashboard: adminDashboardLayout, guestMobile: guestMobileLayout },
    chartPixelCheck, consoleErrors, pageErrors
  }
  console.log(JSON.stringify(result, null, 2))

  const layouts = Object.values(result.layouts)
  const invalidLayout = layouts.some((layout) => layout.horizontalOverflow > 1 || layout.clippedButtons.length > 0)
  if (!legacySessionCleared || !guestLoginWorks || !heroImageLoaded || !adminMenuVisible ||
      !guestBindButtonVisible || !guestBindDialogVisible ||
      employeeGuestMenuVisible || !employeeRouteRedirected || !guestExpiredRedirect || !staffExpiredRedirect ||
      !crossPortalSessionsClosed || chartPixelCheck.visible === 0 ||
      invalidLayout || consoleErrors.length || pageErrors.length) process.exitCode = 1
} finally {
  await browser.close()
}







