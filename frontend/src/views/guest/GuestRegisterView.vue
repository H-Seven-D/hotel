<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { House, Lock, Message, Phone, User } from '@element-plus/icons-vue'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = reactive({ name: '', phone: '', password: '', confirmPassword: '', email: '' })
const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ required: true, pattern: /^1\d{10}$/, message: '请输入正确的 11 位手机号', trigger: 'blur' }],
  password: [{ required: true, min: 8, message: '密码至少需要 8 个字符', trigger: 'blur' }],
  confirmPassword: [{
    validator: (_, value, callback) => value === form.password ? callback() : callback(new Error('两次密码不一致')),
    trigger: 'blur'
  }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await auth.registerGuest(form)
    ElMessage.success('注册成功，已自动登录')
    router.replace('/guest/orders')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="guest-auth-page guest-auth-page--register">
    <router-link class="guest-auth-brand" to="/">
      <span class="brand__mark"><el-icon><House /></el-icon></span>
      <span><strong>yeu</strong><small>游客预订端</small></span>
    </router-link>
    <section class="guest-auth-card guest-auth-card--wide">
      <span class="guest-kicker">CREATE ACCOUNT</span>
      <h1>注册游客账号</h1>
      <p>手机号将作为登录账号，注册后可以直接提交预订。</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-grid">
          <el-form-item label="姓名" prop="name">
            <el-input v-model="form.name" :prefix-icon="User" size="large" placeholder="请输入姓名" />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="form.phone" :prefix-icon="Phone" size="large" placeholder="11 位手机号" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" :prefix-icon="Lock" type="password" show-password size="large" placeholder="至少 8 个字符" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input v-model="form.confirmPassword" :prefix-icon="Lock" type="password" show-password size="large" placeholder="再次输入密码" />
          </el-form-item>
          <el-form-item class="span-2" label="电子邮箱" prop="email">
            <el-input v-model="form.email" :prefix-icon="Message" size="large" placeholder="可选，用于联系" />
          </el-form-item>
        </div>
        <el-button class="guest-auth-submit" type="primary" size="large" :loading="loading" @click="submit">注册并登录</el-button>
      </el-form>
      <div class="guest-auth-switch">
        <span>已经有账号？</span>
        <router-link to="/guest/login">返回登录</router-link>
      </div>
    </section>
    <div class="guest-auth-links"><router-link to="/">返回住宿首页</router-link></div>
  </div>
</template>
