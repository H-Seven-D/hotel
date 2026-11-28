<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Refresh, Search } from '@element-plus/icons-vue'
import http from '../../api/http'
import StatusTag from '../../components/StatusTag.vue'

const router = useRouter()
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, status: '' })

const statuses = [
  { label: '待确认', value: 'PENDING' },
  { label: '已确认', value: 'CONFIRMED' },
  { label: '已入住', value: 'CHECKED_IN' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' }
]

function formatMoney(value) {
  return Number(value || 0).toFixed(2)
}

async function load() {
  loading.value = true
  try {
    const response = await http.get('/guest/bookings', { params: query })
    rows.value = response.data.records
    total.value = response.data.total
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function cancel(row) {
  try {
    await ElMessageBox.confirm(`确定取消订单 ${row.bookingNo} 吗？`, '取消预订', {
      confirmButtonText: '确认取消',
      cancelButtonText: '保留订单',
      type: 'warning'
    })
    await http.post(`/guest/bookings/${row.id}/cancel`)
    ElMessage.success('预订已取消')
    load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function search() {
  query.current = 1
  load()
}

onMounted(load)
</script>

<template>
  <section class="guest-account-page">
    <div class="guest-account-heading">
      <div>
        <span class="guest-kicker">MY STAYS</span>
        <h1>我的预订</h1>
        <p>查看订单状态，入住日期前可以取消待确认或已确认的预订。</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="guest-account-toolbar">
      <el-select v-model="query.status" placeholder="全部订单" clearable @change="search">
        <el-option v-for="item in statuses" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="search">筛选订单</el-button>
      <router-link class="guest-outline-link" to="/">继续找住宿</router-link>
    </div>

    <div v-loading="loading" class="guest-order-list">
      <article v-for="row in rows" :key="row.id" class="guest-order-card">
        <div class="guest-order-card__main">
          <div class="guest-order-card__top">
            <span>{{ row.propertyName }}</span>
            <StatusTag kind="booking" :value="row.status" />
          </div>
          <h2>{{ row.roomNo }} 房间</h2>
          <p class="guest-order-card__dates"><el-icon><Calendar /></el-icon>{{ row.checkInDate }} 至 {{ row.checkOutDate }}</p>
          <div class="guest-order-card__meta">
            <span>订单号 {{ row.bookingNo }}</span>
            <span>{{ row.guestCount }} 位入住</span>
            <span>{{ row.customerName }} · {{ row.customerPhone }}</span>
          </div>
          <p v-if="row.remark" class="guest-order-card__remark">{{ row.remark }}</p>
        </div>
        <div class="guest-order-card__side">
          <strong>¥{{ formatMoney(row.totalAmount) }}</strong>
          <span>订单总价</span>
          <el-button
            v-if="['PENDING', 'CONFIRMED'].includes(row.status)"
            plain
            type="danger"
            @click="cancel(row)"
          >取消预订</el-button>
        </div>
      </article>
      <el-empty v-if="!loading && !rows.length" description="还没有预订记录">
        <el-button type="primary" @click="router.push('/')">去选房间</el-button>
      </el-empty>
    </div>

    <div v-if="total > query.size" class="table-pagination">
      <el-pagination v-model:current-page="query.current" v-model:page-size="query.size" background layout="prev, pager, next" :total="total" @change="load" />
    </div>
  </section>
</template>
