<template>
  <div class="admin-orders">
    <h1>订单管理</h1>
    <el-card class="toolbar">
      <div class="toolbar-row">
        <el-input v-model="query.keyword" placeholder="搜索订单号/商品/用户" clearable style="width: 280px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 150px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-button type="primary" @click="search" :loading="loading">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>
    </el-card>

    <el-card>
      <el-table :data="list" v-loading="loading" stripe border table-layout="auto">
        <el-table-column prop="orderNo" label="订单号" min-width="180" show-overflow-tooltip />
        <el-table-column label="类型" width="110">
          <template #default="scope">
            <el-tag type="info">{{ orderKind(scope.row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="商品" min-width="200" show-overflow-tooltip>
          <template #default="scope">
            {{ scope.row.goodsTitle || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="买家" width="100" show-overflow-tooltip>
          <template #default="scope">
            {{ scope.row.buyerName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="卖家" width="100" show-overflow-tooltip>
          <template #default="scope">
            {{ scope.row.sellerName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="金额" width="110">
          <template #default="scope">
            {{ scope.row.tradeType === 1 ? '-' : `￥${scope.row.amount}` }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="130">
          <template #default="scope">
            <el-tag :type="orderTag(scope.row)">{{ orderStatus(scope.row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="冻结金额" min-width="110">
          <template #default="{row}">{{ isTrade(row) ? money(row.heldAmount) : '—' }}</template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="160">
          <template #default="scope">
            {{ formatTime(scope.row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="110" align="center">
          <template #default="scope">
            <el-button v-if="isTrade(scope.row)" type="primary" plain size="small" @click="qc.open(scope.row.orderId)">订单详情</el-button>
            <el-button v-else size="small" @click="openDetail(scope.row.orderId)">查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          v-model:current-page="pageNum"
          :page-size="pageSize"
          @current-change="fetchList"
        />
      </div>
    </el-card>

    <ArchivedOrder ref="archive" />
    <InspectionTrade ref="qc" @changed="fetchList" />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import InspectionTrade from '../../components/InspectionTrade.vue'
import ArchivedOrder from '../../components/ArchivedOrder.vue'
import { isTrade, money, orderKind, orderStatus, orderTag } from '../../utils/tradeStage'
import request from '../../utils/request'
import { formatTime } from '../../utils/time'

const qc = ref(null)
const archive = ref(null)
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

const query = reactive({
  keyword: '',
  status: null
})

const statusOptions = [
  { value: 5, label: '进行中' },
  { value: 2, label: '已完成' },
  { value: 3, label: '已退款 / 已取消' }
]

const fetchList = async () => {
  loading.value = true
  try {
    const res = await request.get('/api/admin/order/list', {
      params: {
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        keyword: query.keyword || undefined,
        status: query.status ?? undefined
      }
    })
    list.value = res.list || []
    total.value = res.total || 0
  } catch (e) {
  } finally {
    loading.value = false
  }
}

const search = () => {
  pageNum.value = 1
  fetchList()
}

const resetQuery = () => {
  query.keyword = ''
  query.status = null
  search()
}

const openDetail = async (orderId) => {
  try {
    const order = await request.get('/api/admin/order/detail/' + orderId)
    if (order) archive.value.open(order)
  } catch {
    // 请求错误由统一拦截器提示。
  }
}
onMounted(() => {
  fetchList()
})
</script>

<style scoped>
h1 { color:var(--color-text-heading); font-size:23px; margin:0 0 7px; }
.admin-orders {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.toolbar {
  border-radius: 12px;
}
.toolbar-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
