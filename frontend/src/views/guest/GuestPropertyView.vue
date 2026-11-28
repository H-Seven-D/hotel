<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, Location, Search, User } from '@element-plus/icons-vue'
import http from '../../api/http'
import { useAuthStore } from '../../stores/auth'
import StatusTag from '../../components/StatusTag.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const detail = ref(null)
const availableRooms = ref([])
const bookingDialog = ref(false)
const submitting = ref(false)
const selectedRoom = ref(null)

function dateString(date) {
  return [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
}

const start = new Date(route.query.checkIn || new Date())
if (!route.query.checkIn) start.setDate(start.getDate() + 1)
const end = new Date(route.query.checkOut || start)
if (!route.query.checkOut) end.setDate(end.getDate() + 2)

const searchForm = reactive({
  dateRange: [dateString(start), dateString(end)],
  guestCount: Number(route.query.guestCount || 2)
})
const bookingForm = reactive({ remark: '' })

const nights = computed(() => {
  if (!searchForm.dateRange?.length) return 0
  return Math.max(Math.round((new Date(searchForm.dateRange[1]) - new Date(searchForm.dateRange[0])) / 86400000), 0)
})
const propertyImage = computed(() => detail.value?.property?.type === 'HOTEL'
  ? '/images/property-hotel.jpg' : '/images/property-homestay.jpg')

function formatMoney(value) {
  return Number(value || 0).toFixed(0)
}

async function loadDetail() {
  loading.value = true
  try {
    const response = await http.get(`/public/properties/${route.params.id}`)
    detail.value = response.data
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function searchRooms() {
  if (!searchForm.dateRange?.length) {
    ElMessage.warning('请选择入住和退房日期')
    return
  }
  loading.value = true
  try {
    const response = await http.get('/public/availability', {
      params: {
        propertyId: route.params.id,
        checkInDate: searchForm.dateRange[0],
        checkOutDate: searchForm.dateRange[1],
        guestCount: searchForm.guestCount
      }
    })
    availableRooms.value = response.data
    document.getElementById('available-rooms')?.scrollIntoView({ behavior: 'smooth' })
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function chooseRoom(room) {
  if (!auth.isGuest) {
    router.push({ name: 'guestLogin', query: { redirect: route.fullPath } })
    return
  }
  selectedRoom.value = room
  bookingForm.remark = ''
  bookingDialog.value = true
}

async function submitBooking() {
  submitting.value = true
  try {
    await http.post('/guest/bookings', {
      propertyId: Number(route.params.id),
      roomId: selectedRoom.value.roomId,
      checkInDate: searchForm.dateRange[0],
      checkOutDate: searchForm.dateRange[1],
      guestCount: searchForm.guestCount,
      remark: bookingForm.remark
    })
    bookingDialog.value = false
    ElMessage.success('预订已提交，请等待员工确认')
    router.push('/guest/orders')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await loadDetail()
  await searchRooms()
})
</script>

<template>
  <div v-loading="loading">
    <template v-if="detail">
      <section class="stay-hero">
        <img :src="propertyImage" :alt="detail.property.name" />
        <div class="stay-hero__overlay"></div>
        <div class="stay-hero__content">
          <span class="guest-kicker">{{ detail.property.type === 'HOTEL' ? 'CITY HOTEL' : 'HOMESTAY' }}</span>
          <h1>{{ detail.property.name }}</h1>
          <p><el-icon><Location /></el-icon>{{ detail.property.address }}</p>
          <div class="stay-hero__meta">
            <span>{{ detail.roomTypes.length }} 种房型</span>
            <span>¥{{ formatMoney(detail.minPrice) }} 起/晚</span>
            <span>{{ detail.property.phone }}</span>
          </div>
        </div>
      </section>

      <section class="stay-search">
        <div>
          <label>入住与退房</label>
          <el-date-picker
            v-model="searchForm.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="入住日期"
            end-placeholder="退房日期"
            :disabled-date="(date) => date.getTime() < Date.now() - 86400000"
          />
        </div>
        <div>
          <label>入住人数</label>
          <el-input-number v-model="searchForm.guestCount" :min="1" :max="20" />
        </div>
        <el-button type="primary" size="large" :icon="Search" @click="searchRooms">查询空闲房间</el-button>
      </section>

      <section class="guest-section stay-intro">
        <div>
          <span class="guest-kicker">关于这里</span>
          <h2>简单、安静的住宿体验</h2>
        </div>
        <p>{{ detail.property.description }}</p>
      </section>

      <section class="guest-section">
        <div class="guest-section__heading">
          <div><span class="guest-kicker">房型介绍</span><h2>可选房型</h2></div>
          <p>价格按每晚计算，实际金额以预订日期为准。</p>
        </div>
        <div class="room-type-grid">
          <article v-for="type in detail.roomTypes" :key="type.id" class="room-type-card">
            <img src="/images/room-types.jpg" :alt="type.name" />
            <div>
              <div class="room-type-card__top">
                <h3>{{ type.name }}</h3>
                <StatusTag kind="property" :value="type.status" />
              </div>
              <p>{{ type.description }}</p>
              <div class="room-type-card__meta">
                <span>可住 {{ type.capacity }} 人</span>
                <strong>¥{{ formatMoney(type.basePrice) }}<small>/晚</small></strong>
              </div>
            </div>
          </article>
        </div>
      </section>

      <section id="available-rooms" class="guest-section guest-available">
        <div class="guest-section__heading">
          <div><span class="guest-kicker">实时房态</span><h2>所选日期可预订房间</h2></div>
          <p>{{ searchForm.dateRange?.[0] }} 至 {{ searchForm.dateRange?.[1] }} · {{ nights }} 晚</p>
        </div>
        <div v-if="availableRooms.length" class="available-list">
          <article v-for="room in availableRooms" :key="room.roomId">
            <div>
              <span class="available-room__no">{{ room.roomNo }}</span>
              <h3>{{ room.roomTypeName }}</h3>
              <p>{{ room.description }}</p>
              <span class="available-room__capacity">可住 {{ room.capacity }} 人</span>
            </div>
            <div class="available-room__action">
              <div><strong>¥{{ formatMoney(room.totalAmount) }}</strong><span>{{ nights }} 晚总价</span></div>
              <el-button type="primary" @click="chooseRoom(room)">预订此房</el-button>
            </div>
          </article>
        </div>
        <el-empty v-else description="当前日期没有符合条件的空闲房间" />
      </section>
    </template>

    <el-dialog v-model="bookingDialog" title="确认预订信息" width="520px">
      <div v-if="selectedRoom" class="booking-summary">
        <div><span>房间</span><strong>{{ selectedRoom.roomNo }} · {{ selectedRoom.roomTypeName }}</strong></div>
        <div><span>入住</span><strong>{{ searchForm.dateRange?.[0] }}</strong></div>
        <div><span>退房</span><strong>{{ searchForm.dateRange?.[1] }}</strong></div>
        <div><span>人数</span><strong>{{ searchForm.guestCount }} 人</strong></div>
        <div><span>总价</span><strong class="money">¥{{ formatMoney(selectedRoom.totalAmount) }}</strong></div>
      </div>
      <label class="guest-dialog-label">预订备注</label>
      <el-input v-model="bookingForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="例如：预计晚间到店、需要安静房间" />
      <p class="booking-dialog-tip">提交后订单状态为“待确认”，员工确认后完成预订。</p>
      <template #footer>
        <el-button @click="bookingDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitBooking">提交预订</el-button>
      </template>
    </el-dialog>
  </div>
</template>
