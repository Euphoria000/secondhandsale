<template>
  <div class="admin-inspections">
    <header class="heading">
      <div><h1>凭证审核</h1><p>核对外部报告的来源及对应商品，不对商品质量重新判级。</p></div>
      <el-button @click="load" :loading="loading">刷新列表</el-button>
    </header>
    <el-card shadow="never">
      <div class="filters">
        <el-select v-model="filter" aria-label="凭证状态" style="width:155px" @change="search">
          <el-option label="全部状态" value="" />
          <el-option v-for="s in statuses" :key="s" :label="inspectionLabels[s]" :value="s" />
        </el-select>
        <span>共 {{ total }} 条记录</span>
      </div>
      <el-table v-loading="loading" :data="rows" row-key="reportId" :empty-text="failed ? '列表加载失败，请刷新' : '暂无符合条件的凭证'">
        <el-table-column label="商品" min-width="205">
          <template #default="{row}"><b>{{ row.goodsTitle }}</b><div class="sub">商品编号 {{ row.goodsId }}</div></template>
        </el-table-column>
        <el-table-column label="机构 / 报告编号" min-width="190">
          <template #default="{row}">{{ row.institution }}<div class="sub">{{ row.reportNo }}</div></template>
        </el-table-column>
        <el-table-column label="质检时间" width="166"><template #default="{row}">{{ formatTime(row.inspectedAt) }}</template></el-table-column>
        <el-table-column label="有效期至" width="166"><template #default="{row}">{{ formatTime(row.expiresAt) }}</template></el-table-column>
        <el-table-column label="状态" width="128"><template #default="{row}"><InspectionBadge :inspection="row" /></template></el-table-column>
        <el-table-column label="操作" width="94" fixed="right" align="center">
          <template #default="{row}"><el-button type="primary" plain size="small" @click="open(row)">查验</el-button></template>
        </el-table-column>
      </el-table>
      <el-pagination class="pager" layout="prev,pager,next" :pager-count="5" :page-size="pageSize" :total="total" v-model:current-page="page" @current-change="load" />
    </el-card>
    <el-dialog v-model="visible" title="查验外部凭证" width="min(640px,95vw)" top="7vh" :show-close="!busy" :close-on-click-modal="false" :close-on-press-escape="!busy" destroy-on-close>
      <div v-if="selected" class="inspection-review">
        <div class="review-top">
          <b>{{ selected.goodsTitle }}</b><InspectionBadge :inspection="selected" />
        </div>
        <dl>
          <dt>出具机构</dt><dd>{{ selected.institution }}</dd>
          <dt>报告编号</dt><dd>{{ selected.reportNo }}</dd>
          <dt>对应商品</dt><dd><router-link class="goods-link" :to="`/goods/${selected.goodsId}`" target="_blank" rel="noopener">查看商品 #{{ selected.goodsId }} ↗</router-link></dd>
          <dt>质检时间</dt><dd>{{ formatTime(selected.inspectedAt) }}</dd>
          <dt>有效期至</dt><dd>{{ formatTime(selected.expiresAt) }}</dd>
          <dt>原件</dt><dd><InspectionFile v-if="selected.fileUrl" :file-url="selected.fileUrl" /><span v-else>未提供文件</span></dd>
          <template v-if="selected.remark"><dt>审核意见</dt><dd>{{ selected.remark }}</dd></template>
        </dl>
        <template v-if="selected.status==='PENDING'">
          <p>请先查看凭证原件，核对机构、编号、日期及商品信息。审核通过仅表示凭证已核验。</p>
          <el-input type="textarea" v-model="remark" maxlength="500" :rows="3" show-word-limit placeholder="审核意见（驳回时必填）" aria-label="审核意见" />
        </template>
        <div class="controls">
          <el-button :disabled="busy" @click="visible=false">关闭</el-button>
          <template v-if="selected.status==='PENDING'">
            <el-button type="danger" plain :disabled="busy" @click="submit('REJECTED')">驳回</el-button>
            <el-button type="primary" :disabled="busy || !selected.fileUrl" @click="submit('APPROVED')">审核通过</el-button>
          </template>
          <el-button v-else-if="publicReport(selected)" type="danger" plain :disabled="busy" @click="submit('REVOKED')">作废</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'
import { formatTime } from '../../utils/time'
import { inspectionLabels, publicReport } from '../../utils/inspection'
import InspectionBadge from '../../components/InspectionBadge.vue'
import InspectionFile from '../../components/InspectionFile.vue'

const statuses = ['PENDING','VALID','EXPIRED','REJECTED','REVOKED']
const filter = ref('PENDING'), page = ref(1), pageSize = 10
const rows = ref([]), total = ref(0), failed = ref(false), loading = ref(false)
const visible = ref(false), busy = ref(false), selected = ref(null), remark = ref('')
let lastRequest = 0
async function load() {
  const token = ++lastRequest
  loading.value = true
  failed.value = false
  try {
    const result = await request.get('/api/admin/inspections',{
      params:{status:filter.value || undefined,pageNum:page.value,pageSize}
    })
    if (lastRequest !== token) return
    rows.value = result.list || []
    total.value = Number(result.total) || 0
    if (!rows.value.length && page.value > 1) {
      page.value = Math.max(1,Math.ceil(total.value/pageSize))
      await load()
    }
  } catch {
    if (lastRequest !== token) return
    failed.value = true
    rows.value = []
    total.value = 0
  } finally {
    if (lastRequest === token) loading.value = false
  }
}
function search() { page.value=1; load() }
function open(row) {
  selected.value = row
  remark.value = ''
  visible.value = true
}
async function submit(decision) {
  if (busy.value) return
  if (decision === 'REJECTED' && !remark.value.trim()) return ElMessage.warning('请填写驳回原因，方便卖家更正')
  const operation = { APPROVED:'审核通过', REJECTED:'驳回', REVOKED:'作废' }[decision]
  const resource = `/api/admin/inspections/${selected.value.reportId}`
  busy.value = true
  try {
    await ElMessageBox.confirm(`确认将报告 ${selected.value.reportNo} 标记为「${operation}」？本次处理不会更改交易状态或结算金额。`,operation,{confirmButtonText:'确认提交',cancelButtonText:'返回'})
    if (decision === 'REVOKED') await request.post(`${resource}/revoke`)
    else await request.post(`${resource}/review`, {decision,remark:remark.value.trim()})
    ElMessage.success(`凭证已${operation}`)
    visible.value = false
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') await load()
  } finally { busy.value = false }
}
onMounted(load)
</script>

<style scoped>
.heading,.filters,.review-top,.controls { display:flex; align-items:center; flex-wrap:wrap; gap:12px; }
.heading { justify-content:space-between; margin:0 0 20px; }
h1 { margin:0; color:var(--color-text-heading); font-size:23px; }
p,.filters,.sub { font-size:13px; line-height:1.65; color:var(--color-text-secondary); }
p { margin:6px 0 10px; }.heading p { margin-bottom:0; }
.filters { margin-bottom:16px; } .sub { font-size:12px; overflow-wrap:anywhere; }
.pager { margin-top:18px; justify-content:flex-end; }
.inspection-review { max-height:70vh; overflow:auto; padding:0 5px 3px; overflow-wrap:anywhere; }
.review-top b { font-size:17px; color:var(--color-text-heading); }
dl { display:grid; grid-template-columns:80px minmax(0,1fr); gap:12px; padding:18px; background:var(--color-bg-page); border-radius:12px; }
dt { color:var(--color-text-secondary); } dd { margin:0; color:var(--color-text-body); }
.goods-link { color:var(--color-primary-dark); text-decoration:none; }
.controls { justify-content:flex-end; margin-top:18px; }.controls .el-button { margin-left:0; }
</style>
