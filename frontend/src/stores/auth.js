import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import http from '../api/http'

const TOKEN_KEY = 'homestay_token'
const USER_KEY = 'homestay_user'

function clearLegacyPersistentSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

clearLegacyPersistentSession()

export const useAuthStore = defineStore('auth', () => {
  const token = ref(sessionStorage.getItem(TOKEN_KEY) || '')
  const user = ref(readUser())

  const isAdmin = computed(() => user.value?.role === 'ADMIN')
  const isEmployee = computed(() => user.value?.role === 'EMPLOYEE')
  const isStaff = computed(() => isAdmin.value || isEmployee.value)
  const isGuest = computed(() => user.value?.role === 'GUEST')
  const displayName = computed(() => {
    if (user.value?.role === 'GUEST') return user.value?.realName || '游客'
    return user.value?.realName || user.value?.username || '员工'
  })

  function readUser() {
    try {
      return JSON.parse(sessionStorage.getItem(USER_KEY) || 'null')
    } catch {
      return null
    }
  }

  function persistSession(data) {
    token.value = data.token
    user.value = data.user
    sessionStorage.setItem(TOKEN_KEY, token.value)
    sessionStorage.setItem(USER_KEY, JSON.stringify(user.value))
  }

  async function endActiveSession() {
    if (!token.value) return
    try {
      await http.post('/auth/logout')
    } catch {
      // The local session still has to be replaced when the server copy already expired.
    } finally {
      clearSession()
    }
  }

  async function staffLogin(credentials) {
    await endActiveSession()
    const response = await http.post('/auth/login', credentials)
    if (response.data.user.role === 'GUEST') {
      throw new Error('请使用游客入口登录')
    }
    persistSession(response.data)
    return user.value
  }

  async function guestLogin(credentials) {
    await endActiveSession()
    const response = await http.post('/guest/auth/login', credentials)
    if (response.data.user.role !== 'GUEST') {
      throw new Error('游客账号信息不正确')
    }
    persistSession(response.data)
    return user.value
  }

  async function registerGuest(form) {
    await http.post('/guest/auth/register', form)
    return guestLogin({ phone: form.phone, password: form.password })
  }

  async function logout() {
    try {
      if (token.value) {
        await http.post('/auth/logout')
      }
    } finally {
      clearSession()
    }
  }

  function clearSession() {
    token.value = ''
    user.value = null
    sessionStorage.removeItem(TOKEN_KEY)
    sessionStorage.removeItem(USER_KEY)
    clearLegacyPersistentSession()
  }

  return {
    token,
    user,
    isAdmin,
    isEmployee,
    isStaff,
    isGuest,
    displayName,
    login: staffLogin,
    staffLogin,
    guestLogin,
    registerGuest,
    logout,
    clearSession
  }
})
