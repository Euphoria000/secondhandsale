<template>
  <el-dialog v-model="visible" title="历史订单 · 只读" width="min(620px, 94vw)" destroy-on-close>
    <el-descriptions v-if="order" :column="2" border>
      <el-descriptions-item label="订单号" :span="2">{{ order.orderNo }}</el-descriptions-item>
      <el-descriptions-item label="交易类型">{{ orderKind(order) }}</el-descriptions-item>
      <el-descriptions-item label="状态">已归档{{ outcome }}</el-descriptions-item>
      <el-descriptions-item label="买家">{{ order.buyerName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="卖家">{{ order.sellerName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="创建时间">{{ formatTime(order.createTime) }}</el-descriptions-item>
      <el-descriptions-item label="交易金额">{{ order.tradeType === 1 ? '—' : `¥${order.amount}` }}</el-descriptions-item>
      <el-descriptions-item label="商品" :span="2">
        <div class="item">
          <img v-if="getCoverImage(order.goodsImage)" :src="getCoverImage(order.goodsImage)" alt="商品图片" />
          {{ order.goodsTitle || '—' }}
        </div>
      </el-descriptions-item>
    </el-descriptions>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { getCoverImage } from '../utils/image'
import { formatTime } from '../utils/time'
import { orderKind } from '../utils/tradeStage'

const visible = ref(false)
const order = ref(null)
const outcome = computed(() => ({ 2: ' · 已完成', 3: ' · 已取消', 4: ' · 已拒绝' })[order.value?.status] || '')
function open(row) {
  order.value = row
  visible.value = true
}
defineExpose({ open })
</script>

<style scoped>
.item { display: flex; align-items: center; gap: 12px; overflow-wrap: anywhere; }
img { width: 78px; height: 78px; object-fit: cover; border-radius: 8px; }
</style>
