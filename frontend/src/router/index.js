import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    {
      path: '/',
      component: () => import('../layouts/GuestLayout.vue'),
      children: [
        { path: '', name: 'guestHome', component: () => import('../views/guest/GuestHomeView.vue'), meta: { title: '发现住宿' } },
        { path: 'stay/:id', name: 'guestProperty', component: () => import('../views/guest/GuestPropertyView.vue'), meta: { title: '住宿详情' } },
        { path: 'guest/orders', name: 'guestOrders', component: () => import('../views/guest/GuestOrdersView.vue'), meta: { title: '我的订单', guestOnly: true } },
        { path: 'guest/profile', name: 'guestProfile', component: () => import('../views/guest/GuestProfileView.vue'), meta: { title: '个人资料', guestOnly: true } }
      ]
    },
    { path: '/guest/login', name: 'guestLogin', component: () => import('../views/guest/GuestLoginView.vue'), meta: { title: '游客登录' } },
    { path: '/guest/register', name: 'guestRegister', component: () => import('../views/guest/GuestRegisterView.vue'), meta: { title: '游客注册' } },
    { path: '/admin/login', name: 'adminLogin', component: () => import('../views/LoginView.vue'), meta: { title: '员工登录' } },
    {
      path: '/admin',
      component: () => import('../layouts/MainLayout.vue'),
      meta: { requiresAuth: true, staffOnly: true },
      children: [
        { path: '', redirect: '/admin/dashboard' },
        { path: 'dashboard', name: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '运营总览' } },
        { path: 'properties', name: 'properties', component: () => import('../views/PropertiesView.vue'), meta: { title: '门店管理' } },
        { path: 'rooms', name: 'rooms', component: () => import('../views/RoomsView.vue'), meta: { title: '房型房间' } },
        { path: 'bookings', name: 'bookings', component: () => import('../views/BookingsView.vue'), meta: { title: '预订入住' } },
        { path: 'customers', name: 'customers', component: () => import('../views/CustomersView.vue'), meta: { title: '客户档案' } },
        { path: 'schedules', name: 'schedules', component: () => import('../views/SchedulesView.vue'), meta: { title: '排班调度' } },
        { path: 'employees', name: 'employees', component: () => import('../views/EmployeesView.vue'), meta: { title: '员工管理', adminOnly: true } },
        { path: 'guests', name: 'guestAccounts', component: () => import('../views/GuestAccountsView.vue'), meta: { title: '游客账号', adminOnly: true } },
        { path: 'audit', name: 'audit', component: () => import('../views/AuditView.vue'), meta: { title: '审计中心', adminOnly: true } }
      ]
    },
    { path: '/login', redirect: '/admin/login' },
    { path: '/dashboard', redirect: '/admin/dashboard' },
    { path: '/properties', redirect: '/admin/properties' },
    { path: '/rooms', redirect: '/admin/rooms' },
    { path: '/bookings', redirect: '/admin/bookings' },
    { path: '/customers', redirect: '/admin/customers' },
    { path: '/schedules', redirect: '/admin/schedules' },
    { path: '/employees', redirect: '/admin/employees' },
    { path: '/audit', redirect: '/admin/audit' },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  document.title = `${to.meta.title || 'yeu'} · yeu`

  if (to.meta.requiresAuth && !auth.token) {
    return { name: 'adminLogin', query: { redirect: to.fullPath } }
  }
  if (to.meta.staffOnly && !auth.isStaff) {
    auth.clearSession()
    return { name: 'adminLogin', query: { redirect: to.fullPath } }
  }
  if (to.meta.adminOnly && !auth.isAdmin) {
    return { name: 'dashboard' }
  }
  if (to.meta.guestOnly && !auth.isGuest) {
    return { name: 'guestLogin', query: { redirect: to.fullPath } }
  }
  if (to.name === 'adminLogin' && auth.isStaff) {
    return { name: 'dashboard' }
  }
  if (to.name === 'guestLogin' && auth.isGuest) {
    return { name: 'guestOrders' }
  }
  return true
})

export default router
