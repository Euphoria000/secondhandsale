<template>
  <div class="user-center">
    <el-container direction="vertical">
      <Navbar @publish-success="handleSideSelect('published')" />

      <el-main>
        <el-row :gutter="20">
          <el-col :span="4">
            <el-menu :default-active="currentTab" class="side-menu" @select="handleSideSelect">
              <el-menu-item index="profile">个人资料</el-menu-item>
              <el-menu-item index="buy">我买到的</el-menu-item>
              <el-menu-item index="sell">我卖出的</el-menu-item>
              <el-menu-item index="published">我的发布</el-menu-item>
              <el-menu-item index="favorites">我的收藏</el-menu-item>
            </el-menu>
          </el-col>
          
          <el-col :span="20">
            <el-card>
              <template #header>
                <div class="card-header">
                  <span>{{ getTabTitle(currentTab) }}</span>
                  <el-button v-if="currentTab !== 'profile'" link type="primary" :disabled="loading" @click="loadTabData(currentTab)">刷新列表</el-button>
                </div>
              </template>
              
              <!-- 个人资料 -->
              <div v-if="currentTab === 'profile'" class="profile-section">
                <el-form :model="profileForm" label-width="100px" style="max-width: 500px">
                  <el-form-item label="账号">
                    <el-input v-model="profileForm.studentNo" disabled />
                  </el-form-item>
                  <el-form-item label="昵称">
                    <el-input v-model="profileForm.nickname" placeholder="请输入昵称" />
                  </el-form-item>
                  <el-form-item label="手机号">
                    <el-input v-model="profileForm.phone" placeholder="请输入手机号" />
                  </el-form-item>
                  <el-form-item label="修改密码">
                    <el-button @click="passwordDialogVisible = true">修改密码</el-button>
                  </el-form-item>
                  <el-form-item>
                    <el-button type="primary" @click="saveProfile" :loading="savingProfile">保存修改</el-button>
                  </el-form-item>
                </el-form>
              </div>

              <!-- 买入卖出订单 -->
              <el-table v-else-if="currentTab === 'buy' || currentTab === 'sell'" :data="loading ? [] : orderList" style="width: 100%" v-loading="loading" stripe border empty-text="暂无数据" table-layout="fixed">

                <el-table-column label="商品信息" min-width="160">
                  <template #default="scope">
                    <b>{{ scope.row.goodsTitle }}</b>
                    <div class="order-no">{{ scope.row.orderNo }}</div>
                  </template>
                </el-table-column>
                <el-table-column label="物流单号" min-width="122" show-overflow-tooltip>
                  <template #default="{row}">{{ isTrade(row) ? row.trackingNo || '—' : orderKind(row) }}</template>
                </el-table-column>
                <el-table-column prop="amount" label="交易金额" width="100">
                  <template #default="scope">
                    <span v-if="scope.row.tradeType === 0" class="amount">{{ money(scope.row.amount) }}</span>
                    <span v-else>-</span>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="126">
                  <template #default="scope">
                    <el-tag :type="orderTag(scope.row)">{{ orderStatus(scope.row) }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="创建时间" width="140" show-overflow-tooltip>
                  <template #default="scope">
                    {{ formatTime(scope.row.createTime) }}
                  </template>
                </el-table-column>
                <el-table-column label="操作" fixed="right" width="110" align="center">
                  <template #default="scope">
                    <el-button v-if="isTrade(scope.row)" size="small" type="primary" plain @click="qc.open(scope.row.orderId)">订单详情</el-button>
                    <el-button v-else size="small" @click="archive.open(scope.row)">查看详情</el-button>
                  </template>
                </el-table-column>
              </el-table>

              <!-- 我的发布 -->
              <el-table v-else-if="currentTab === 'published'" :data="publishedList" style="width: 100%" v-loading="loading" stripe border empty-text="暂无数据" table-layout="fixed">
                <el-table-column prop="title" label="商品名称" min-width="160" />
                <el-table-column prop="price" label="价格" width="110">
                  <template #default="scope">
                    <span class="amount">{{ money(scope.row.price) }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="100">
                  <template #default="scope">
                    <el-tag :type="scope.row.status === 0 ? 'success' : (scope.row.status === 1 ? 'info' : 'danger')">
                      {{ goodsStatus[scope.row.status] || '未知' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="质检信息" min-width="132">
                  <template #default="{ row }">
                    <InspectionBadge :inspection="row.inspection" />
                    <div><el-button link type="primary" class="manage-inspection" @click="reports.open(row)">质检凭证</el-button></div>
                  </template>
                </el-table-column>
                <el-table-column label="发布时间" min-width="150">
                  <template #default="scope">
                    {{ formatTime(scope.row.createTime) }}
                  </template>
                </el-table-column>
                <el-table-column label="操作" fixed="right" width="110" align="center">
                  <template #default="scope">
                    <div class="uc-op">
                      <el-button size="small" class="uc-op-btn" @click="router.push('/goods/' + scope.row.goodsId)">查看</el-button>
                      <el-button v-if="scope.row.status === 0" size="small" class="uc-op-btn" type="primary" @click="editGoods(scope.row)">编辑</el-button>
                      <el-button v-if="scope.row.status === 0" size="small" class="uc-op-btn" type="warning" @click="offlineGoods(scope.row.goodsId)">下架</el-button>
                      <el-button v-if="scope.row.status === 2" size="small" class="uc-op-btn" type="success" @click="republishGoods(scope.row.goodsId)">上架</el-button>
                    </div>
                  </template>
                </el-table-column>
              </el-table>

              <!-- 我的收藏 -->
              <el-table v-else-if="currentTab === 'favorites'" :data="favoriteList" style="width: 100%" v-loading="loading" stripe border empty-text="暂无数据" table-layout="fixed">
                <el-table-column prop="title" label="商品名称" min-width="160" />
                <el-table-column prop="price" label="价格" width="110">
                  <template #default="scope">
                    <span class="amount">{{ money(scope.row.price) }}</span>
                  </template>
                </el-table-column>
                <el-table-column prop="publisherName" label="发布者" width="110" />
                <el-table-column label="状态" width="100">
                  <template #default="scope">
                    <el-tag :type="scope.row.status === 0 ? 'success' : (scope.row.status === 1 ? 'info' : 'danger')">
                      {{ goodsStatus[scope.row.status] || '未知' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" fixed="right" width="110" align="center">
                  <template #default="scope">
                    <div class="uc-op">
                      <el-button size="small" class="uc-op-btn" type="primary" @click="router.push('/goods/' + scope.row.goodsId)">去看看</el-button>
                      <el-button size="small" class="uc-op-btn" type="danger" @click="removeFavorite(scope.row.goodsId)">取消收藏</el-button>
                    </div>
                  </template>
                </el-table-column>
              </el-table>

            </el-card>
          </el-col>
        </el-row>
      </el-main>
    </el-container>
    
    <!-- 复用全局发布弹窗进行编辑 -->
    <PublishDialog ref="publishDialogRef" @success="fetchPublished" />
    <ArchivedOrder ref="archive" />
    <SellerInspections ref="reports" @changed="fetchPublished" />

    <el-dialog v-model="passwordDialogVisible" title="修改密码" width="min(400px,94vw)" @close="resetPasswordForm">
      <el-form :model="passwordForm" :rules="passwordRules" ref="passwordFormRef" label-width="100px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="passwordForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="请输入新密码" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="passwordForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="passwordDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitPassword" :loading="passwordLoading">确认修改</el-button>
        </span>
      </template>
    </el-dialog>
    <InspectionTrade ref="qc" @changed="fetchOrders" />
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import InspectionTrade from '../components/InspectionTrade.vue'
import ArchivedOrder from '../components/ArchivedOrder.vue'
import SellerInspections from '../components/SellerInspections.vue'
import InspectionBadge from '../components/InspectionBadge.vue'
import { isTrade, orderKind, orderStatus, orderTag, goodsStatus, money } from '../utils/tradeStage'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '../store/user'
import request from '../utils/request'
import { ElMessage, ElMessageBox } from 'element-plus'
import Navbar from '../components/Navbar.vue'
import PublishDialog from '../components/PublishDialog.vue'
import { formatTime } from '../utils/time'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const publishDialogRef = ref(null)

const currentTab = ref('profile')
const orderList = ref([])
const publishedList = ref([])
const favoriteList = ref([])
const loading = ref(false)

const qc = ref(null)
const archive = ref(null)
const reports = ref(null)

const profileForm = ref({})
const savingProfile = ref(false)

const passwordDialogVisible = ref(false)
const passwordLoading = ref(false)
const passwordFormRef = ref(null)
const passwordForm = ref({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const validateConfirmPassword = (rule, value, callback) => {
  if (value !== passwordForm.value.newPassword) {
    callback(new Error('两次输入密码不一致!'))
  } else {
    callback()
  }
}

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' }
  ]
}

const resetPasswordForm = () => {
  if (passwordFormRef.value) {
    passwordFormRef.value.resetFields()
  }
}

const submitPassword = async () => {
  if (!passwordFormRef.value) return
  await passwordFormRef.value.validate(async (valid) => {
    if (valid) {
      passwordLoading.value = true
      try {
        await request.post('/api/user/updatePassword', {
          oldPassword: passwordForm.value.oldPassword,
          newPassword: passwordForm.value.newPassword
        })
        ElMessage.success('密码修改成功，请重新登录')
        passwordDialogVisible.value = false
        userStore.clearToken()
        userStore.showLoginDialog = true
        router.push('/')
      } catch (error) {
        ElMessage.error('修改密码失败')
      } finally {
        passwordLoading.value = false
      }
    }
  })
}

const getTabTitle = (tab) => {
  const map = {
    profile: '个人资料',
    buy: '买入订单',
    sell: '卖出订单',
    published: '我的发布',
    favorites: '我的收藏'
  }
  return map[tab] || ''
}

const tabStorageKey = 'userCenterTab'
const availableTabs = new Set(['profile', 'buy', 'sell', 'published', 'favorites'])

const normalizeTab = (tab) => {
  if (!tab) return 'profile'
  const t = Array.isArray(tab) ? tab[0] : tab
  return availableTabs.has(t) ? t : 'profile'
}

const syncTabToRoute = (tab) => {
  const t = normalizeTab(tab)
  if (route.query.tab === t) return
  router.replace({ path: '/user', query: { ...route.query, tab: t } })
}

const loadTabData = (tab) => {
  const t = normalizeTab(tab)
  if (t === 'profile') {
    fetchProfile()
  } else if (t === 'buy' || t === 'sell') {
    fetchOrders()
  } else if (t === 'published') {
    fetchPublished()
  } else if (t === 'favorites') {
    fetchFavorites()
  }
}

onMounted(() => {
  if (!userStore.token) {
    userStore.showLoginDialog = true
    router.replace('/')
    return
  }
  const initialTab = normalizeTab(route.query.tab || localStorage.getItem(tabStorageKey))
  currentTab.value = initialTab
  localStorage.setItem(tabStorageKey, initialTab)
  syncTabToRoute(initialTab)
  loadTabData(initialTab)
})

const fetchProfile = async () => {
  try {
    const res = await request.get('/api/user/info')
    profileForm.value = res || {}
  } catch (error) {
    ElMessage.error('获取个人信息失败')
  }
}

const saveProfile = async () => {
  savingProfile.value = true
  try {
    await request.post('/api/user/update', {
      nickname: profileForm.value.nickname,
      phone: profileForm.value.phone
    })
    ElMessage.success('个人资料已更新')

    userStore.userInfo.nickname = profileForm.value.nickname
    userStore.userInfo.phone = profileForm.value.phone
  } catch (error) {
    ElMessage.error('更新个人资料失败')
  } finally {
    savingProfile.value = false
  }
}

const handleSideSelect = (key) => {
  const nextTab = normalizeTab(key)
  if (nextTab === 'buy' || nextTab === 'sell') {
    loading.value = true
    orderList.value = []
  }
  currentTab.value = nextTab
  localStorage.setItem(tabStorageKey, nextTab)
  syncTabToRoute(nextTab)
  loadTabData(nextTab)
}

watch(
  () => route.query.tab,
  (tab) => {
    if (!userStore.token) return
    const t = normalizeTab(tab)
    if (tab !== t) syncTabToRoute(t)
    if (t === currentTab.value) return
    currentTab.value = t
    localStorage.setItem(tabStorageKey, t)
    loadTabData(t)
  }
)

const fetchFavorites = async () => {
  loading.value = true
  try {
    favoriteList.value = await request.get('/api/favorite/list')
  } catch (error) {
    ElMessage.error('获取收藏列表失败')
  } finally {
    loading.value = false
  }
}

const removeFavorite = async (goodsId) => {
  ElMessageBox.confirm('确定要取消收藏吗？', '提示', {
    type: 'warning'
  }).then(async () => {
    try {
      await request.post(`/api/favorite/remove?goodsId=${goodsId}`)
      ElMessage.success('已取消收藏')
      fetchFavorites()
    } catch (error) {
      ElMessage.error('取消收藏失败')
    }
  }).catch(() => {})
}

const fetchPublished = async () => {
  loading.value = true
  try {
    const res = await request.get('/api/goods/myPublished')
    publishedList.value = res || []
    reports.value?.updateProduct(publishedList.value)
  } catch (error) {
    ElMessage.error('获取发布的商品失败')
  } finally {
    loading.value = false
  }
}

const editGoods = (goods) => {
  if (publishDialogRef.value) {
    publishDialogRef.value.open(goods)
  }
}

const offlineGoods = async (goodsId) => {
  ElMessageBox.confirm('确定要下架该商品吗？下架后其他用户将无法看到。', '提示', {
    type: 'warning'
  }).then(async () => {
    try {
      await request.post(`/api/goods/updateStatus?goodsId=${goodsId}&status=2`)
      ElMessage.success('下架成功')
      fetchPublished()
    } catch (error) {
      ElMessage.error('下架失败')
    }
  }).catch(() => {})
}

const republishGoods = async (goodsId) => {
  ElMessageBox.confirm('确定要重新上架该商品吗？', '提示', {
    type: 'info'
  }).then(async () => {
    try {
      await request.post(`/api/goods/updateStatus?goodsId=${goodsId}&status=0`)
      ElMessage.success('上架成功')
      fetchPublished()
    } catch (error) {
      ElMessage.error('上架失败')
    }
  }).catch(() => {})
}

const fetchOrders = async () => {
  loading.value = true
  try {
    const url = currentTab.value === 'buy' ? '/api/order/myBuy' : '/api/order/mySell'
    const tab = currentTab.value
    const list = await request.get(url)
    if (currentTab.value === tab) orderList.value = list || []
  } catch (error) {
    ElMessage.error('获取订单列表失败')
  } finally {
    loading.value = false
  }
}

</script>

<style scoped>
.user-center {
  min-height: 100vh;
  background-color: var(--color-bg-page);
  font-family: var(--font-family);
}
.el-menu-item:hover {
  color: var(--color-primary) !important;
  background-color: var(--color-primary-bg) !important;
}
.el-main {
  width:min(1320px,96%); padding:28px 12px; margin:auto;
}
.side-menu {
  height: auto;
  background: var(--color-bg-card);
  border-radius: var(--radius-md);
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.03);
  padding: 10px 0;
  border-right: none;
}
.uc-op {
  display: grid;
  grid-template-columns: 92px;
  justify-content: center;
  justify-items: center;
  gap: 8px;
}
.uc-op :deep(.uc-op-btn) {
  width: 92px !important;
  min-width: 92px !important;
  justify-content: center;
  margin-left: 0 !important;
}
:deep(.el-card) {
  border-radius: var(--radius-md);
  border: none;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.03);
}
.order-no { color:var(--color-text-secondary); font-size:12px; }
.amount { color:#bd5918; font-weight:600; }
.manage-inspection { margin-top:6px; }
.card-header {
  display:flex; align-items:center; justify-content:space-between; gap:10px;
  font-size: 18px;
  font-weight: bold;
  color: var(--color-text-body);
  padding: 5px 0;
}
:deep(.el-table) {
  border-radius: var(--radius-sm);
  overflow: hidden;
}
:deep(.el-table__inner-wrapper) {
  border-radius: var(--radius-sm);
  overflow: hidden;
}
:deep(.el-table th.el-table__cell) {
  background-color: var(--color-bg-input);
  color:var(--color-text-body);
  font-weight: 600;
}

/* 响应式 */
@media (max-width: 1024px) {
  .el-main {
    padding: 16px !important;
  }
  .side-menu {
    width: 100%; display:flex; overflow-x:auto; margin-bottom:12px; padding:2px 0;
  }
  .side-menu .el-menu-item { padding:0 12px; height:44px; }
  .user-center :deep(.el-card__body) { padding:12px; }
  :deep(.el-col-4) {
    flex: 0 0 100%;
    max-width: 100%;
  }
  :deep(.el-col-20) {
    flex: 0 0 100%;
    max-width: 100%;
  }
}
</style>
