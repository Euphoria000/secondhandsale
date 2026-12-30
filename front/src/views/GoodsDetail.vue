<template>
  <div class="detail-container">
    <el-container direction="vertical">
      <Navbar />

      <el-main class="main-content">
        <div class="breadcrumb-box">
          <el-button link type="primary" class="back-btn" @click="goBack">
            <el-icon><ArrowLeft /></el-icon>
            返回
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/market' }">商品市场</el-breadcrumb-item>
            <el-breadcrumb-item>商品详情</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <el-empty v-if="unavailable" description="商品不存在或暂时无法查看"><el-button type="primary" @click="goBack">返回</el-button></el-empty>
        <template v-else>
        <el-row :gutter="24" class="goods-info-row" v-loading="!goods.goodsId">
          <el-col :xs="24" :sm="10">
            <div class="img-preview">
              <img v-if="currentImage" :src="currentImage" :alt="goods.title" class="main-img" />
              <el-empty v-else description="暂无商品图片" />
              <div class="thumb-list">
                <div 
                  v-for="(img, index) in imageList" 
                  :key="index" 
                  class="thumb-item" 
                  :class="{ active: currentImage === img }"
                  @click="currentImage = img"
                >
                  <img :src="img" loading="lazy" />
                </div>
              </div>
            </div>
          </el-col>
          
          <el-col :xs="24" :sm="14">
            <div class="info-content">
              <h2 class="title">
                {{ goods.title }}
              </h2>
              
              <div class="price-box">
                <div class="price-item">
                  <span class="label">转手价</span>
                  <span class="symbol">￥</span>
                  <span class="price">{{ goods.price }}</span>
                </div>
                <div class="original-price" v-if="goods.originalPrice">
                  原价：￥{{ goods.originalPrice }}
                </div>
              </div>
              
              <div class="meta-info">
                <div class="meta-item">
                  <span class="label">浏览次数：</span>
                  <span class="value">{{ goods.viewCount }} 次</span>
                </div>
                <div class="meta-item">
                  <span class="label">发布时间：</span>
                  <span class="value">{{ formatTime(goods.createTime) }}</span>
                </div>
              </div>

              <InspectionSummary v-if="goods.goodsId" :inspection="goods.inspection" />
              <div class="seller-info">
                <div class="avatar">{{ goods.publisherName?.charAt(0).toUpperCase() || 'U' }}</div>
                <div class="seller-detail">
                  <div class="name">{{ goods.publisherName }}</div>
                </div>
              </div>

              <div class="action-box">
                <template v-if="goods.status === 0">
                  <el-button type="primary" class="buy-btn" size="large" :loading="buying" @click="handleBuy">
                    立即购买
                  </el-button>
                </template>
                <el-button v-else-if="goods.status === 4" size="large" disabled>交易中</el-button>
                <template v-else-if="goods.status === 1">
                  <el-button type="info" class="buy-btn" size="large" disabled>
                    已售出
                  </el-button>
                </template>
                <el-button v-else-if="goods.status === 3" size="large" disabled>历史锁定</el-button>
                <template v-else-if="goods.status === 2">
                  <el-button type="info" class="buy-btn" size="large" disabled>
                    已下架
                  </el-button>
                </template>
                <el-button size="large" @click="toggleFavorite" :type="isFavorite ? 'warning' : 'default'">
                  <el-icon><Star v-if="!isFavorite" /><StarFilled v-else /></el-icon>
                  {{ isFavorite ? '已收藏' : '收藏' }}
                </el-button>
              </div>
            </div>
          </el-col>
        </el-row>

        <el-row :gutter="24" class="detail-row">
          <el-col :xs="24" :sm="16">
            <el-card class="detail-card">
              <template #header>
                <div class="card-header">商品详细描述</div>
              </template>
              <div class="desc-content">{{ goods.description }}</div>
            </el-card>

            <el-card class="comment-card">
              <template #header>
                <div class="card-header">留言问答 ({{ comments.length }})</div>
              </template>
              
              <div class="comment-input-box">
                <el-input
                  v-model="newComment"
                  type="textarea"
                  :rows="3"
                  placeholder="对这件商品感兴趣？留言问问卖家吧..."
                />
                <div class="comment-actions">
                  <el-button type="primary" @click="submitComment">发送留言</el-button>
                </div>
              </div>

              <div class="comment-list">
                <div class="comment-item" v-for="item in flatComments" :key="item.commentId" :style="{ marginLeft: `${item.level * 28}px` }">
                  <div class="comment-avatar">{{ item.nickname.charAt(0).toUpperCase() }}</div>
                  <div class="comment-body">
                    <div class="comment-meta">
                      <span class="name">{{ item.nickname }} <el-tag size="small" type="danger" v-if="item.userId === goods.userId">卖家</el-tag></span>
                      <span class="time">{{ formatTime(item.createTime) }}</span>
                    </div>
                    <div class="comment-text">
                      <span v-if="item.parentId" class="reply-tag">回复 @{{ item.parentNickname }}: </span>
                      {{ item.content }}
                    </div>
                    <div class="comment-reply">
                      <el-button link type="primary" size="small" @click="openReply(item)">回复</el-button>
                    </div>
                    <div v-if="activeReplyId === item.commentId" class="reply-input-box">
                      <el-input v-model="replyContent" type="textarea" :rows="2" :placeholder="`回复 ${item.nickname}：`" />
                      <div class="comment-actions">
                        <el-button link @click="cancelReply">取消</el-button>
                        <el-button type="primary" @click="submitReply(item)">发送</el-button>
                      </div>
                    </div>
                  </div>
                </div>
                <el-empty v-if="comments.length === 0" description="暂无留言，快来抢沙发吧~" :image-size="100"></el-empty>
              </div>
            </el-card>
          </el-col>
          
          <el-col :xs="24" :sm="8">
            <el-card class="safety-card">
              <template #header>
                <div class="card-header" style="color: var(--color-primary);">交易提示</div>
              </template>
              <ul class="safety-list">
                <li>质检凭证供购买前参考，不改变下单与结算流程。</li>
                <li>下单锁定商品，模拟付款后货款全额冻结。签收不等于验收。</li>
                <li>确认验收时向卖家结算 60%，验收后 48 小时结算 30%，验收后 7 天结清剩余 10%。</li>
                <li>切勿轻信脱离平台的第三方支付链接或二维码。</li>
                <li>若发现违规商品或诈骗行为，请及时向管理员举报。</li>
              </ul>
            </el-card>
          </el-col>
        </el-row>
        </template>
      </el-main>
    </el-container>
  </div>
</template>

<script setup>
import { apiBase } from '../utils/apiBase'
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import request from '../utils/request'
import { ElMessage, ElMessageBox } from 'element-plus'
import Navbar from '../components/Navbar.vue'
import InspectionSummary from '../components/InspectionSummary.vue'
import { ArrowLeft, Star, StarFilled } from '@element-plus/icons-vue'
import { formatTime } from '../utils/time'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const goodsId = Number(route.params.id)
const goods = ref({})
const unavailable = ref(false)
const imageList = ref([])
const currentImage = ref('')

const isFavorite = ref(false)

const comments = ref([])
const newComment = ref('')
const activeReplyId = ref(null)
const replyContent = ref('')

const buying = ref(false)

onMounted(() => {
  fetchGoodsDetail()
  fetchComments()
  checkFavorite()
})

const goBack = () => {
  if (window.history.state && window.history.state.back) {
    router.back()
  } else {
    router.push('/')
  }
}

const checkFavorite = async () => {
  if (!userStore.token) return
  try {
    const res = await request.get(`/api/favorite/check?goodsId=${goodsId}`)
    isFavorite.value = res || false
  } catch (e) {
    // 收藏状态查询失败不影响页面
  }
}

const toggleFavorite = async () => {
  if (!userStore.token) {
    userStore.showLoginDialog = true
    return
  }
  try {
    if (isFavorite.value) {
      await request.post(`/api/favorite/remove?goodsId=${goodsId}`)
      isFavorite.value = false
      ElMessage.success('已取消收藏')
    } else {
      await request.post(`/api/favorite/add?goodsId=${goodsId}`)
      isFavorite.value = true
      ElMessage.success('收藏成功')
    }
  } catch (error) {
    ElMessage.error('操作失败，请重试')
  }
}

const fetchGoodsDetail = async () => {
  try {
    const res = await request.get(`/api/goods/detail/${goodsId}`)
    if (!res) { unavailable.value = true; return }
    goods.value = res
    if (res.images) {
      const imgs = Array.isArray(res.images) ? res.images : JSON.parse(res.images)
      imageList.value = imgs.map(img => img.startsWith('http') ? img : apiBase + img)
      if (imageList.value.length > 0) {
        currentImage.value = imageList.value[0]
      }
    }
  } catch (error) {
    if (!goods.value.goodsId) unavailable.value = true
  }
}

const fetchComments = async () => {
  try {
    comments.value = await request.get(`/api/comment/list/${goodsId}`)
  } catch (error) {
    ElMessage.error('获取评论列表失败')
  }
}

const flatComments = computed(() => {
  const list = Array.isArray(comments.value) ? comments.value : []
  const byParent = new Map()
  const byId = new Map()
  list.forEach(c => {
    byId.set(c.commentId, c)
    const pid = c.parentId || 0
    if (!byParent.has(pid)) byParent.set(pid, [])
    byParent.get(pid).push(c)
  })
  const roots = byParent.get(0) || byParent.get(null) || []
  const getRootId = (node) => {
    let cur = node
    while (cur && cur.parentId) {
      const parent = byId.get(cur.parentId)
      if (!parent) break
      cur = parent
    }
    return cur ? cur.commentId : node.commentId
  }
  const group = new Map()
  list.forEach(c => {
    if (!c.parentId) return
    const rid = getRootId(c)
    if (!group.has(rid)) group.set(rid, [])
    group.get(rid).push(c)
  })
  group.forEach(v => v.sort((a, b) => new Date(a.createTime) - new Date(b.createTime)))
  const result = []
  roots.forEach(r => {
    result.push({ ...r, level: 0 })
    const replies = group.get(r.commentId) || []
    replies.forEach(rep => result.push({ ...rep, level: 1 }))
  })
  return result
})

const openReply = (comment) => {
  activeReplyId.value = comment.commentId
  replyContent.value = ''
}

const cancelReply = () => {
  activeReplyId.value = null
  replyContent.value = ''
}

const submitComment = async () => {
  if (!newComment.value.trim()) {
    ElMessage.warning('留言内容不能为空')
    return
  }
  try {
    await request.post('/api/comment/add', {
      goodsId: goodsId,
      content: newComment.value,
      parentId: null
    })
    ElMessage.success('留言成功')
    newComment.value = ''
    fetchComments()
  } catch (error) {
    // 错误已由 request.js 拦截器处理
  }
}

const submitReply = async (comment) => {
  if (!replyContent.value.trim()) {
    ElMessage.warning('回复内容不能为空')
    return
  }
  try {
    await request.post('/api/comment/add', {
      goodsId: goodsId,
      content: replyContent.value,
      parentId: comment.commentId
    })
    ElMessage.success('回复成功')
    cancelReply()
    fetchComments()
  } catch (error) {
    // 错误已由 request.js 拦截器处理
  }
}

const handleBuy = async () => {
  if (buying.value) return
  if (!userStore.token) {
    userStore.showLoginDialog = true
    return
  }

  if (userStore.userInfo.userId === goods.value.userId) {
    ElMessage.warning('不能购买自己发布的商品')
    return
  }

  buying.value = true
  try {
    await ElMessageBox.confirm(`订单金额 ¥${goods.value.price}。提交后仅锁定商品，不会扣款。请在订单详情中完成模拟付款。`, '确认购买', {
      confirmButtonText: '确认下单',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await request.post('/api/order/create', { goodsId, tradeType: 0 })
    ElMessage.success('订单已创建，进入「订单详情」完成模拟付款。')
    router.push('/user?tab=buy')
  } catch {
    // 用户取消或请求拦截器已提示错误。
  } finally {
    buying.value = false
  }
}
</script>

<style scoped>
.detail-container {
  min-height: 100vh;
  background-color: var(--color-bg-page);
  font-family: var(--font-family);
}
.el-main {
  padding: 24px 18px 60px; width:min(1200px, 96%); margin:0 auto; overflow:visible;
}
.breadcrumb-box {
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 10px;
}
.back-btn {
  padding: 0;
}
.goods-info-row {
  background: var(--color-bg-card);
  padding: 30px;
  border-radius: var(--radius-lg);
  border:1px solid var(--color-border);
  box-shadow:var(--shadow-sm);
  margin-bottom: 30px;
}
.img-preview {
  display: flex;
  flex-direction: column;
  gap: 15px;
}
.main-img {
  width: 100%;
  height: auto; aspect-ratio: 1;
  object-fit: cover;
  border-radius: var(--radius-md);
  box-shadow: 0 4px 12px rgba(0,0,0,0.05);
}
.thumb-list {
  display: flex; flex-wrap:wrap;
  gap: 10px;
}
.thumb-item {
  width: 70px;
  height: 70px;
  border-radius: var(--radius-sm);
  overflow: hidden;
  cursor: pointer;
  border: 2px solid transparent;
  transition: all 0.3s;
}
.thumb-item.active {
  border-color: var(--color-primary);
}
.thumb-item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.info-content {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap:15px;
  overflow-wrap:anywhere;
}
.title {
  font-size: 24px;
  color: var(--color-text-body);
  margin: 0;
  line-height: 1.4;
}
.price-box {
  display:flex; align-items:baseline; gap:14px; flex-wrap:wrap; padding:0;
}
.price-item {
  color:#c05a16;
  margin-bottom: 5px;
}
.price-item .label {
  font-size: 14px;
  margin-right: 10px;
}
.price-item .symbol {
  font-size: 18px;
  font-weight: bold;
}
.price-item .price {
  font-size: 36px;
  font-weight: 800;
}
.original-price {
  color: var(--color-text-muted);
  text-decoration: line-through;
  font-size: 14px;
}
.meta-info {
  display: flex;
  gap:12px; flex-wrap:wrap;
}
.meta-item {
  font-size: 14px;
}
.meta-item .label {
  color: var(--color-text-muted);
  display: inline-block;
  width: 80px;
}
.meta-item .value {
  color: var(--color-text-body);
}
.seller-info {
  display: flex;
  align-items: center;
  padding: 15px;
  background: var(--color-bg-input);
  border-radius: var(--radius-md);
  margin-bottom: auto;
}
.seller-info .avatar {
  width: 45px;
  height: 45px;
  border-radius: 50%;
  background: var(--color-primary-gradient);
  color: #fff;
  display: flex;
  justify-content: center;
  align-items: center;
  font-size: 20px;
  font-weight: bold;
  margin-right: 15px;
}
.seller-detail .name {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text-heading);
  margin-bottom: 5px;
}
.action-box {
  display: flex;
  gap: 10px;
  margin-top: 2px;
  flex-wrap: wrap;
}
.buy-btn {
  flex: 1;
  border-radius: 25px;
  font-weight: bold;
  font-size: 16px;
  letter-spacing: 2px;
  background: var(--color-primary-gradient);
  border: none;
  box-shadow: 0 4px 15px var(--color-primary-shadow);
}
.detail-row {
  margin-top: 30px;
}
.detail-card, .comment-card, .safety-card {
  border-radius: var(--radius-lg);
  border:1px solid var(--color-border);
  box-shadow:var(--shadow-sm);
  margin-bottom: 30px;
}
.card-header {
  font-size: 16px;
  font-weight: bold;
  color: var(--color-text-body);
}
.desc-content {
  line-height: 1.8;
  color: var(--color-text-body);
  font-size: 15px;
  white-space: pre-wrap;
  padding: 10px;
}
.comment-input-box {
  margin-bottom: 30px;
  background: var(--color-bg-input);
  padding: 20px;
  border-radius: var(--radius-md);
}
.comment-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 15px;
}
.reply-input-box {
  margin-top: 12px;
  background: var(--color-bg-input);
  padding: 12px;
  border-radius: 10px;
}
.comment-item {
  display: flex;
  margin-bottom: 12px;
  padding-bottom: 0;
}
.comment-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: var(--color-primary-bg);
  display: flex;
  justify-content: center;
  align-items: center;
  font-weight: bold;
  color: var(--color-primary-dark);
  margin-right: 15px;
}
.comment-body {
  flex: 1;
}
.comment-meta {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}
.comment-meta .name {
  font-weight: 600;
  color: var(--color-text-body);
  font-size: 14px;
}
.comment-meta .time {
  color: var(--color-text-muted);
  font-size: 12px;
}
.comment-text {
  color: var(--color-text-body);
  font-size: 14px;
  line-height: 1.6;
  margin-bottom: 10px;
}
.reply-tag {
  color: var(--color-primary);
  font-weight: 500;
}
.safety-list {
  padding-left: 20px;
  color: var(--color-text-secondary);
  font-size: 14px;
  line-height: 2;
}
.safety-list li {
  margin-bottom: 10px;
}

/* 响应式 */
@media (max-width: 768px) {
  .el-main { width:100%; padding:16px !important; }
  .goods-info-row { padding:14px 4px; }
  .img-preview { margin-bottom:18px; }
  .thumb-item { width:48px; height:48px; }
  .title { font-size:20px; }
}
</style>
