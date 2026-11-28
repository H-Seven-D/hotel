<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Message, Phone, User } from '@element-plus/icons-vue'
import http from '../../api/http'

const loading = ref(false)
const saving = ref(false)
const formRef = ref()
const phone = ref('')
const form = reactive({ name: '', email: '', remark: '' })
const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const response = await http.get('/guest/profile')
    phone.value = response.data.phone
    Object.assign(form, {
      name: response.data.name,
      email: response.data.email,
      remark: response.data.remark
    })
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await http.put('/guest/profile', form)
    ElMessage.success('个人资料已更新')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="guest-account-page guest-profile-page">
    <div class="guest-account-heading">
      <div>
        <span class="guest-kicker">PROFILE</span>
        <h1>个人资料</h1>
        <p>手机号同时作为登录账号，暂时不能在这里修改。</p>
      </div>
    </div>
    <div v-loading="loading" class="guest-profile-card">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="手机号">
          <el-input :model-value="phone" :prefix-icon="Phone" disabled size="large" />
        </el-form-item>
        <el-form-item label="姓名" prop="name">
          <el-input v-model="form.name" :prefix-icon="User" size="large" />
        </el-form-item>
        <el-form-item label="电子邮箱" prop="email">
          <el-input v-model="form.email" :prefix-icon="Message" size="large" />
        </el-form-item>
        <el-form-item label="住宿偏好与备注">
          <el-input v-model="form.remark" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </el-form-item>
        <el-button type="primary" size="large" :loading="saving" @click="save">保存个人资料</el-button>
      </el-form>
    </div>
  </section>
</template>
