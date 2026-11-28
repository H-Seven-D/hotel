<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Calendar, Location, Search, User } from '@element-plus/icons-vue'
import http from '../../api/http'

const router = useRouter()
const loading = ref(false)
const properties = ref([])

function dateString(date) {
  return [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
}

const start = new Date()
start.setDate(start.getDate() + 1)
const end = new Date(start)
end.setDate(end.getDate() + 2)

const searchForm = reactive({
  propertyId: null,
  dateRange: [dateString(start), dateString(end)],
  guestCount: 2
})

function propertyImage(property) {
  return property.type === 'HOTEL' ? '/images/property-hotel.jpg' : '/images/property-homestay.jpg'
}

function formatMoney(value) {
  return Number(value || 0).toFixed(0)
}

async function load() {
  loading.value = true
  try {
    const response = await http.get('/public/properties')
    properties.value = response.data
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function search() {
  if (!searchForm.dateRange?.length) {
    ElMessage.warning('请选择入住和退房日期')
    return
  }
  const query = {
    checkIn: searchForm.dateRange[0],
    checkOut: searchForm.dateRange[1],
    guestCount: searchForm.guestCount
  }
  if (searchForm.propertyId) {
    router.push({ path: `/stay/${searchForm.propertyId}`, query })
  } else {
    document.getElementById('featured-properties')?.scrollIntoView({ behavior: 'smooth' })
  }
}

onMounted(load)
</script>

<template>
  <div class="guest-home">
    <section class="guest-hero">
      <div class="guest-hero__media">
        <img src="/images/hero.jpg" alt="山间度假住宿外景" />
        <div class="guest-hero__shade"></div>
      </div>
      <div class="guest-hero__content">
        <span class="guest-kicker">YEU STAY</span>
        <h1>住进想去的地方，<br />把旅程安排得简单一点。</h1>
        <p>浏览民宿与酒店房型，选择日期查看空闲房间，登录后即可提交预订。</p>

        <div class="guest-search">
          <label>
            <span><el-icon><Location /></el-icon>入住地点</span>
            <el-select v-model="searchForm.propertyId" placeholder="全部住宿" clearable>
              <el-option v-for="item in properties" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </label>
          <label class="guest-search__dates">
            <span><el-icon><Calendar /></el-icon>入住日期</span>
            <el-date-picker
              v-model="searchForm.dateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="入住"
              end-placeholder="退房"
              :disabled-date="(date) => date.getTime() < Date.now() - 86400000"
            />
          </label>
          <label>
            <span><el-icon><User /></el-icon>入住人数</span>
            <el-input-number v-model="searchForm.guestCount" :min="1" :max="20" />
          </label>
          <el-button type="primary" size="large" :icon="Search" @click="search">查找房间</el-button>
        </div>
      </div>
      <div class="guest-hero__scroll">向下浏览精选住宿</div>
    </section>

    <section id="featured-properties" class="guest-section guest-featured" v-loading="loading">
      <div class="guest-section__heading">
        <div>
          <span class="guest-kicker">精选住宿</span>
          <h2>找到适合这次出发的房间</h2>
        </div>
        <p>从民宿到城市酒店，当前展示系统中正在营业的门店。</p>
      </div>

      <div class="property-grid">
        <article v-for="property in properties" :key="property.id" class="property-card">
          <img :src="propertyImage(property)" :alt="property.name" />
          <div class="property-card__body">
            <div class="property-card__meta">
              <span>{{ property.type === 'HOTEL' ? '酒店' : '民宿' }}</span>
              <span>{{ property.roomCount }} 间可售客房</span>
            </div>
            <h3>{{ property.name }}</h3>
            <p class="property-card__address"><el-icon><Location /></el-icon>{{ property.address }}</p>
            <p class="property-card__description">{{ property.description }}</p>
            <div class="property-card__footer">
              <div><strong>¥{{ formatMoney(property.minPrice) }}</strong><span>起/晚</span></div>
              <button type="button" @click="router.push(`/stay/${property.id}`)">
                查看房型<el-icon><ArrowRight /></el-icon>
              </button>
            </div>
          </div>
        </article>
      </div>
    </section>

    <section class="guest-service-band">
      <div><strong>按日期查房</strong><span>只展示所选日期内可预订的房间</span></div>
      <div><strong>游客账号预订</strong><span>登录后可提交订单并查看当前状态</span></div>
      <div><strong>员工人工确认</strong><span>订单提交后由门店员工确认</span></div>
    </section>
  </div>
</template>
