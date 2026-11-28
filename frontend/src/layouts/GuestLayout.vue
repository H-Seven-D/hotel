<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Calendar, House, Menu, OfficeBuilding, SwitchButton, User } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileOpen = ref(false)

const navItems = computed(() => {
  const items = [
    { path: '/', label: '发现住宿', icon: House },
    { path: '/guest/orders', label: '我的订单', icon: Calendar }
  ]
  return items
})

function navigate(path) {
  router.push(path)
  mobileOpen.value = false
}

async function logout() {
  await ElMessageBox.confirm('退出当前游客账号吗？', '退出登录', {
    confirmButtonText: '退出',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await auth.logout()
  router.push('/')
}
</script>

<template>
  <div class="guest-shell">
    <header class="guest-header">
      <button class="guest-brand" type="button" @click="navigate('/')">
        <span class="brand__mark"><el-icon><House /></el-icon></span>
        <span>
          <strong>yeu</strong>
          <small>住进想去的地方</small>
        </span>
      </button>

      <nav class="guest-nav">
        <button
          v-for="item in navItems"
          :key="item.path"
          type="button"
          :class="{ active: route.path === item.path }"
          @click="navigate(item.path)"
        >
          {{ item.label }}
        </button>
      </nav>

      <div class="guest-header__actions">
        <template v-if="auth.isGuest">
          <el-dropdown trigger="click">
            <button class="guest-user" type="button">
              <span>{{ auth.displayName.slice(0, 1) }}</span>
              <strong>{{ auth.displayName }}</strong>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item :icon="User" @click="navigate('/guest/profile')">个人资料</el-dropdown-item>
                <el-dropdown-item :icon="Calendar" @click="navigate('/guest/orders')">我的订单</el-dropdown-item>
                <el-dropdown-item :icon="SwitchButton" divided @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <router-link class="guest-text-link" to="/guest/login">登录</router-link>
          <router-link class="guest-solid-link" to="/guest/register">注册</router-link>
        </template>
        <router-link class="staff-entry" to="/admin/login">
          <el-icon><OfficeBuilding /></el-icon>
          员工入口
        </router-link>
        <el-button class="guest-mobile-menu" :icon="Menu" circle @click="mobileOpen = true" />
      </div>
    </header>

    <el-drawer v-model="mobileOpen" direction="rtl" size="280px" :with-header="false">
      <div class="guest-mobile-panel">
        <div class="guest-brand guest-brand--drawer">
          <span class="brand__mark"><el-icon><House /></el-icon></span>
          <span><strong>yeu</strong><small>住进想去的地方</small></span>
        </div>
        <button v-for="item in navItems" :key="item.path" type="button" @click="navigate(item.path)">
          <el-icon><component :is="item.icon" /></el-icon>{{ item.label }}
        </button>
        <button v-if="auth.isGuest" type="button" @click="navigate('/guest/profile')">
          <el-icon><User /></el-icon>个人资料
        </button>
        <button v-if="auth.isGuest" type="button" @click="logout"><el-icon><SwitchButton /></el-icon>退出登录</button>
        <button v-if="!auth.isGuest" type="button" @click="navigate('/guest/login')">游客登录</button>
        <button v-if="!auth.isGuest" type="button" @click="navigate('/guest/register')">游客注册</button>
        <button type="button" @click="navigate('/admin/login')">员工入口</button>
      </div>
    </el-drawer>

    <main>
      <router-view />
    </main>

    <footer class="guest-footer">
      <div>
        <strong>yeu</strong>
        <p>面向小型民宿与酒店的预订和管理系统。</p>
      </div>
      <div class="guest-footer__links">
        <router-link to="/">发现住宿</router-link>
        <router-link to="/guest/orders">我的订单</router-link>
        <router-link to="/admin/login">员工入口</router-link>
      </div>
    </footer>
  </div>
</template>

