<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Link, Plus, Refresh, Search, SwitchButton } from '@element-plus/icons-vue'
import http from '../api/http'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const bindVisible = ref(false)
const bindFormRef = ref()
const customerOptions = ref([])
const query = reactive({ current: 1, size: 10, keyword: '', status: null })
const bindForm = reactive({ customerId: null, password: '' })
const bindRules = {
  customerId: [{ required: true, message: '请选择客户档案', trigger: 'change' }],
  password: [{ required: true, min: 8, message: '初始密码至少需要 8 个字符', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const response = await http.get('/admin/guests', { params: query })
    rows.value = response.data.records
    total.value = response.data.total
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function loadUnboundCustomers() {
  try {
    const response = await http.get('/admin/guests/unbound-customers')
    customerOptions.value = response.data
  } catch (error) {
    ElMessage.error(error.message)
  }
}

async function openBind() {
  Object.assign(bindForm, { customerId: null, password: '' })
  await loadUnboundCustomers()
  bindVisible.value = true
}

async function submitBind() {
  await bindFormRef.value.validate()
  saving.value = true
  try {
    await http.post('/admin/guests/bind', bindForm)
    ElMessage.success('游客账号已开通')
    bindVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function search() {
  query.current = 1
  load()
}

function reset() {
  Object.assign(query, { current: 1, size: 10, keyword: '', status: null })
  load()
}

async function toggle(row) {
  const target = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      target === 0 ? `确定停用游客“${row.realName}”吗？其在线会话会立即结束。` : `确定恢复游客“${row.realName}”的账号吗？`,
      target === 0 ? '停用游客账号' : '恢复游客账号',
      { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
    )
    await http.put(`/admin/guests/${row.userId}/status`, { status: target })
    ElMessage.success(target === 0 ? '游客账号已停用' : '游客账号已恢复')
    load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="游客账号" description="查看游客注册信息、预订数量并管理账号状态。">
      <el-button type="primary" :icon="Plus" @click="openBind">为已有客户开通</el-button>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </PageHeader>
    <section class="panel">
      <div class="panel__body">
        <div class="toolbar">
          <el-input v-model="query.keyword" placeholder="按姓名或手机号搜索" :prefix-icon="Search" clearable style="width: 250px" @keyup.enter="search" />
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </div>
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="realName" label="游客姓名" min-width="130" />
          <el-table-column prop="phone" label="登录手机号" min-width="140" />
          <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
          <el-table-column prop="bookingCount" label="预订数量" width="100" />
          <el-table-column label="账号状态" width="105">
            <template #default="{ row }"><StatusTag kind="account" :value="row.status" /></template>
          </el-table-column>
          <el-table-column prop="createdAt" label="注册时间" min-width="170" />
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link :type="row.status === 1 ? 'danger' : 'success'" :icon="SwitchButton" @click="toggle(row)">
                {{ row.status === 1 ? '停用' : '恢复' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="table-pagination">
          <el-pagination v-model:current-page="query.current" v-model:page-size="query.size" background layout="total, sizes, prev, pager, next" :total="total" :page-sizes="[10, 20, 50]" @change="load" />
        </div>
      </div>
    </section>

    <el-dialog v-model="bindVisible" title="为已有客户开通游客账号" width="560px" destroy-on-close>
      <el-form ref="bindFormRef" :model="bindForm" :rules="bindRules" label-position="top">
        <el-form-item label="客户档案" prop="customerId">
          <el-select v-model="bindForm.customerId" filterable placeholder="选择尚未绑定账号的客户" style="width: 100%">
            <el-option
              v-for="item in customerOptions"
              :key="item.id"
              :label="`${item.name} · ${item.phone}`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input v-model="bindForm.password" type="password" show-password placeholder="至少 8 个字符" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="bindVisible = false">取消</el-button>
          <el-button type="primary" :loading="saving" :disabled="!customerOptions.length" @click="submitBind">
            开通账号
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>
