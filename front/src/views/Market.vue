<template>
  <div class="home-container">
    <el-container direction="vertical">
      <Navbar @publish-success="searchGoods" />

      <el-main>
        <div class="market-title"><h1>商品市场</h1><span v-if="!loading">{{ total }} 件在售商品</span></div>
        <!-- 搜索与筛选区 -->
        <div class="filter-section">
          <el-input
            v-model="queryParams.keyword"
            placeholder="搜索商品名称或描述"
            class="search-input"
            style="width: 350px; margin-right: 25px"
            clearable
            @keyup.enter="searchGoods"
          >
            <template #append>
              <el-button :icon="Search" @click="searchGoods">搜索</el-button>
            </template>
          </el-input>
          
          <el-select v-model="queryParams.categoryId" placeholder="全部分类" clearable style="width: 140px; margin-right: 20px" @change="searchGoods">
            <el-option v-for="item in categoryList" :key="item.categoryId" :label="item.name" :value="item.categoryId" />
          </el-select>

          <el-select v-model="queryParams.sortType" style="width: 120px; margin-right: 30px" @change="searchGoods">
            <el-option label="最新发布" :value="0" />
            <el-option label="价格最低" :value="1" />
            <el-option label="热度最高" :value="2" />
          </el-select>
        </div>

        <!-- 商品列表区 -->
        <div class="goods-grid" v-loading="loading">
          <el-empty v-if="!loading && goodsList.length === 0" description="暂无商品" />
          <el-card v-for="item in goodsList" :key="item.goodsId" class="goods-card" :body-style="{ padding: '0px' }" @click="goToDetail(item.goodsId)" style="cursor: pointer;">
            <div class="image-wrapper">
              <img v-if="getCoverImage(item.images)" :src="getCoverImage(item.images)" class="image" :alt="item.title" loading="lazy" />
              <div v-else class="no-image">暂无图片</div>
            </div>
            <div class="card-content">
              <h3 class="goods-title">{{ item.title }}</h3>
              <div class="goods-price-box">
                <span class="price-symbol">￥</span>
                <span class="price">{{ item.price }}</span>
                <span v-if="item.originalPrice" class="original-price">￥{{ item.originalPrice }}</span>
              </div>
              <div class="badges">
                <InspectionBadge :inspection="item.inspection" />
                <el-tag size="small" effect="plain" type="info" round>{{ item.categoryName }}</el-tag>
              </div>
              <div class="goods-footer">
                <div class="publisher-info">
                  <div class="publisher-avatar">
                    {{ item.publisherName?.charAt(0).toUpperCase() || 'U' }}
                  </div>
                  <span class="publisher">{{ item.publisherName }}</span>
                </div>
                <button class="view-btn" @click.stop="goToDetail(item.goodsId)">去看看</button>
              </div>
            </div>
          </el-card>
        </div>

        <!-- 分页 -->
        <div class="pagination-container">
          <el-pagination
            background
            layout="prev, pager, next"
            :total="total"
            v-model:current-page="queryParams.pageNum"
            :page-size="queryParams.pageSize"
            @current-change="fetchGoodsList"
          />
        </div>
      </el-main>
    </el-container>
  </div>
</template>

<script setup>
defineOptions({
  name: 'Market'
})
import { ref, reactive, onActivated } from 'vue'
import InspectionBadge from '../components/InspectionBadge.vue'
import { useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '../utils/request'
import Navbar from '../components/Navbar.vue'
import { getCoverImage } from '../utils/image'

const router = useRouter()

const categoryList = ref([])
const goodsList = ref([])
const total = ref(0)
const loading = ref(false)

const queryParams = reactive({
  keyword: '',
  categoryId: null,
  sortType: 0,
  pageNum: 1,
  pageSize: 12
})

// App.vue keeps this view alive. Refresh on every return so new reviews and orders appear.
onActivated(() => {
  fetchCategories()
  fetchGoodsList()
})

const fetchCategories = async () => {
  try {
    categoryList.value = await request.get('/api/category/list')
  } catch (error) {
    ElMessage.error('获取分类列表失败')
  }
}

let queryVersion = 0
const fetchGoodsList = async () => {
  const current = ++queryVersion
  loading.value = true
  try {
    const res = await request.post('/api/goods/list', { ...queryParams })
    if (current !== queryVersion) return
    goodsList.value = res.list
    total.value = res.total
  } catch (error) {
    if (current === queryVersion) { goodsList.value = []; total.value = 0 }
  } finally {
    if (current === queryVersion) loading.value = false
  }
}

const searchGoods = () => {
  queryParams.pageNum = 1
  fetchGoodsList()
}

const goToDetail = (id) => {
  router.push(`/goods/${id}`)
}


</script>

<style scoped>
.home-container {
  min-height: 100vh;
  background-color: var(--color-bg-page);
  font-family: var(--font-family);
}

.market-title { display:flex; align-items:baseline; gap:16px; max-width:1200px; margin:10px auto 0; }
.market-title h1 { font-size:26px; margin:0; color:var(--color-text-heading); }
.market-title span { font-size:13px; color:var(--color-text-secondary); }
.badges { display:flex; align-items:center; flex-wrap:wrap; gap:8px; margin:0 0 8px; }
.goods-grid :deep(.el-empty) { grid-column:1 / -1; }
.filter-section {
  background: var(--color-bg-card);
  padding: 20px 24px;
  border-radius: var(--radius-lg);
  margin: 20px auto 30px;
  max-width: 1200px;
  box-sizing: border-box;
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: center;
  box-shadow: var(--shadow-sm);
  border: 1px solid var(--color-border-light);
}

.search-input :deep(.el-input__wrapper) {
  border-radius: 24px 0 0 24px;
  box-shadow: 0 0 0 1px var(--color-border) inset;
  padding-left: 16px;
}

.search-input :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--color-primary) inset;
}

.search-input :deep(.el-input-group__append) {
  border-radius: 0 var(--radius-full) var(--radius-full) 0;
  background-color: var(--color-primary);
  color: white;
  border: none;
  box-shadow: none;
  padding: 0 24px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color var(--transition-fast);
}

.search-input :deep(.el-input-group__append):hover {
  background-color: var(--color-primary-dark);
}

.goods-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 24px;
  max-width: 1200px;
  margin: 0 auto;
  padding: 0;
  box-sizing: border-box;
}

.goods-card {
  border-radius: var(--radius-lg);
  overflow: hidden;
  transition: transform var(--transition-smooth), box-shadow var(--transition-smooth);
  border: 1px solid var(--color-border-light);
  background: var(--color-bg-card);
  box-shadow: none;
}

.goods-card:hover {
  transform: translateY(-6px);
  box-shadow: var(--shadow-xl);
}

.image-wrapper {
  position: relative;
  overflow: hidden;
  aspect-ratio: 1.18;
  background-color: var(--color-bg-hover);
}

.image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform var(--transition-image);
}

.no-image {
  width: 100%;
  height: 100%;
  background: linear-gradient(135deg, var(--color-bg-hover) 0%, var(--color-border) 100%);
  color: var(--color-text-secondary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: var(--font-size-base);
  font-weight: 500;
}

.goods-card:hover .image {
  transform: scale(1.05);
}

.card-content {
  padding: 20px;
}

.goods-title {
  margin: 0 0 12px 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  line-height: 1.5;
  height: 48px;
}

.goods-price-box {
  display: flex;
  align-items: baseline;
  margin-bottom: 12px;
}

.price-symbol {
  color: #bc5816;
  font-size: 14px;
  font-weight: 800;
}

.price {
  color: #bc5816;
  font-size: 24px;
  font-weight: 800;
}

.original-price {
  color: #94a3b8;
  text-decoration: line-through;
  margin-left: 8px;
  font-size: 13px;
}

.goods-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px dashed var(--color-border);
}

.publisher-info {
  display: flex;
  align-items: center;
}

.publisher-avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--color-primary-bg);
  color: var(--color-primary-dark);
  margin-right: 8px;
  display: flex;
  justify-content: center;
  align-items: center;
  font-size: 11px;
  font-weight: 700;
}

.publisher {
  color: var(--color-text-secondary);
  font-size: 13px;
  font-weight: 500;
}

.view-btn {
  background: var(--color-bg-hover);
  color: var(--color-primary-dark);
  border: none;
  border-radius: 20px;
  padding: 6px 16px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
}

.goods-card:hover .view-btn {
  background: var(--color-primary);
  color: white;
  box-shadow: 0 4px 12px var(--color-primary-shadow);
}

.pagination-container {
  margin: 40px 0 60px;
  display: flex;
  justify-content: center;
}

:deep(.el-pagination.is-background .el-pager li.is-active) {
  background-color: var(--color-primary) !important;
}

/* 响应式 */
@media (max-width: 768px) {
  .home-container .el-main { padding:14px; }
  .filter-section { padding: 16px; gap: 10px; }
  .publisher-info { min-width:0; }
  .publisher { white-space:nowrap; text-overflow:ellipsis; overflow:hidden; }
  .filter-section .el-input, .filter-section .el-select {
    width: 100% !important;
    margin-right: 0 !important;
  }
  .card-content { padding: 10px; }
  .image-wrapper { aspect-ratio: 1; }
  .goods-footer, .goods-price-box { flex-wrap: wrap; }
  .price { font-size: 18px; }
  .goods-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
    padding: 0;
  }
  .goods-title {
    font-size: 13px;
  }
  .view-btn { display: none; }
}

</style>
