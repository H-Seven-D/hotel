<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { House, Lock, Phone } from '@element-plus/icons-vue'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const formRef = ref()
const loading = ref(false)
const form = reactive({ phone: '13900002001', password: 'Guest@123' })
const rules = {
  phone: [{ required: true, message: '请输入手机号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await auth.guestLogin(form)
    ElMessage.success('登录成功')
    router.replace(String(route.query.redirect || '/guest/orders'))
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="guest-auth-page">
    <router-link class="guest-auth-brand" to="/">
      <span class="brand__mark"><el-icon><House /></el-icon></span>
      <span><strong>yeu</strong><small>游客预订端</small></span>
    </router-link>
    <section class="guest-auth-card">
      <span class="guest-kicker">WELCOME BACK</span>
      <h1>登录后查看和提交预订</h1>
      <p>使用手机号和密码登录你的游客账号。</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" :prefix-icon="Phone" size="large" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" :prefix-icon="Lock" type="password" show-password size="large" placeholder="请输入密码" />
        </el-form-item>
        <el-button class="guest-auth-submit" type="primary" size="large" :loading="loading" @click="submit">游客登录</el-button>
      </el-form>
      <div class="guest-auth-switch">
        <span>还没有游客账号？</span>
        <router-link to="/guest/register">立即注册</router-link>
      </div>
      <div class="guest-auth-demo">演示账号：13900002001 / Guest@123</div>
    </section>
    <div class="guest-auth-links">
      <router-link to="/">返回住宿首页</router-link>
      <router-link to="/admin/login">员工登录</router-link>
    </div>
  </div>
</template>
