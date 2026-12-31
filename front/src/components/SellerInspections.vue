<template>
  <el-dialog v-model="visible" title="质检凭证" class="seller-inspections" width="min(700px, 95vw)" top="5vh" append-to-body destroy-on-close
    :show-close="!busy" :close-on-click-modal="false" :close-on-press-escape="!busy">
    <div class="body">
      <header><b>{{ goods.title }}</b><InspectionBadge :inspection="goods.inspection" /></header>
      <p class="hint">仅登记已有报告。提交前请遮挡隐私信息，审核通过的公示原件可供买家查看。</p>
      <div v-if="current" class="current"><b>当前公示 · V{{ current.versionNo }}</b> {{ current.reportNo }} · 有效期至 {{ formatTime(current.expiresAt) }}<br>新版待审或驳回时保留本版，审核通过后再切换。</div>
      <InspectionTrace v-if="records.length" :key="traceKey" :report-id="records[0].reportId" />
      <p v-if="pending" class="notice">V{{ pending.versionNo }} 待审核。请等待处理或撤回后再提交。</p>
      <form v-else-if="!loading && !loadFailed" class="inspection-form" @submit.prevent="submit">
        <div class="file" v-if="records.length">
          <b>提交新版 · V{{ records[0].versionNo+1 }}</b>
          <el-radio-group v-model="form.changeType" size="small" aria-label="提交类型">
            <el-radio-button value="UPDATE">更新凭证</el-radio-button>
            <el-radio-button value="RENEWAL">凭证续期</el-radio-button>
          </el-radio-group>
          <p class="hint" v-if="form.changeType==='RENEWAL'">请提交新的原件，截止时间应晚于 {{ formatTime((current || records[0]).expiresAt) }}。</p>
        </div>
        <label>出具机构<input v-model.trim="form.institution" name="institution" required maxlength="100" placeholder="填写报告上的机构全称" /></label>
        <label>报告编号<input v-model.trim="form.reportNo" name="reportNo" required maxlength="64" placeholder="填写原件编号" /></label>
        <label>质检时间<input v-model="form.inspectedAt" name="inspectedAt" type="datetime-local" required /></label>
        <label>有效期至<input v-model="form.expiresAt" name="expiresAt" type="datetime-local" required /></label>
        <label class="file">凭证原件 · PDF、JPG 或 PNG，最大 8 MB
          <input ref="fileInput" type="file" name="file" accept=".pdf,.jpg,.jpeg,.png" required />
        </label>
        <div class="submit"><el-button class="upload-report" native-type="submit" type="primary" :disabled="loading || records[0]?.status === 'PENDING'" :loading="busy">提交审核</el-button></div>
      </form>
      <div class="history-heading"><b>版本历史 · {{ records.length }}</b><el-button link type="primary" :disabled="busy || loading" @click="reload">刷新记录</el-button></div>
      <section v-loading="loading" class="history">
        <p v-if="loadFailed" class="hint">加载失败，请刷新记录。</p>
        <p v-else-if="!loading && !records.length" class="hint">尚未提交凭证。</p>
        <article v-for="row in records" :key="row.reportId">
          <header><b>V{{ row.versionNo }} · {{ row.institution }}</b><InspectionBadge :inspection="row" /><span>{{ publication(row) }} · {{ changeLabels[row.changeType] }}</span></header>
          <p>登记时间：{{ formatTime(row.createdAt) }}<span v-if="row.reviewedAt">　审核时间：{{ formatTime(row.reviewedAt) }}</span></p>
          <p>编号：{{ row.reportNo }}</p>
          <p>质检时间：{{ formatTime(row.inspectedAt) }}　有效期至：{{ formatTime(row.expiresAt) }}</p>
          <p v-if="row.remark" class="remark">审核意见：{{ row.remark }}</p>
          <p v-if="row.revokeReason" class="remark">撤销说明：{{ row.revokeReason }} · {{ formatTime(row.revokedAt) }}</p>
          <div class="ops">
            <InspectionFile :file-url="row.fileUrl" />
            <el-button v-if="canRevoke(row)" type="danger" link :disabled="busy" @click="revoke(row)">{{ row.status==='PENDING'?'撤回待审':'撤下公示' }}</el-button>
          </div>
        </article>
      </section>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import InspectionBadge from './InspectionBadge.vue'
import InspectionFile from './InspectionFile.vue'
import request from '../utils/request'
import InspectionTrace from './InspectionTrace.vue'
import { canRevoke, changeLabels, publication } from '../utils/inspection'
import { formatTime } from '../utils/time'

const emit = defineEmits(['changed'])
const visible = ref(false), loading = ref(false), busy = ref(false), loadFailed = ref(false)
const fileInput = ref(null), records = ref([]), goods = ref({})
const current = computed(()=>records.value.find(r=>r.published))
const pending = computed(()=>records.value.find(r=>r.status==='PENDING'))
const traceKey = ref(0)
const emptyForm = { changeType:'UPDATE', institution:'', reportNo:'', inspectedAt:'', expiresAt:'' }
const form = reactive({ ...emptyForm })
const path = () => `/api/goods/${goods.value.goodsId}/inspections`
let version = 0

function open(product) {
  goods.value = product
  records.value = []
  Object.assign(form, emptyForm)
  if (fileInput.value) fileInput.value.value = ''
  visible.value = true
  reload()
}
async function reload() {
  const current = ++version
  loading.value = true
  loadFailed.value = false
  try {
    const data = await request.get(path())
    if (current !== version) return
    records.value = Array.isArray(data) ? data : data?.list || []
    traceKey.value++
    if (visible.value) emit('changed')
  } catch {
    if (current === version) loadFailed.value = true
  } finally {
    if (current === version) loading.value = false
  }
}
// Parent refreshes the public summary after a history change; private records are not a public status.
function updateProduct(products) {
  if (!visible.value) return
  const current = products.find(row => row.goodsId === goods.value.goodsId)
  if (current) goods.value = current
}
defineExpose({ open, updateProduct })

async function submit() {
  if (busy.value) return
  const file = fileInput.value?.files[0]
  if (!form.institution || !form.reportNo || !file) return ElMessage.warning('请补全凭证信息')
  if (form.inspectedAt >= form.expiresAt) return ElMessage.warning('有效期截止时间应晚于质检时间')
  if (new Date(form.inspectedAt).getTime() > Date.now()) return ElMessage.warning('质检时间不能晚于当前时间')
  if (!/\.(pdf|jpe?g|png)$/i.test(file.name)) return ElMessage.warning('请选择 PDF、JPG 或 PNG 文件')
  if (!file.size || file.size > 8 * 1024 * 1024) return ElMessage.warning('请上传非空且不超过 8 MB 的文件')
  const body = new FormData()
  if (records.value.length) body.append('changeType',form.changeType)
  body.append('file',file)
  body.append('institution',form.institution)
  body.append('reportNo',form.reportNo)
  for (const name of ['inspectedAt','expiresAt']) {
    const time = form[name]
    body.append(name, time.length === 16 ? `${time}:00` : time)
  }
  busy.value = true
  try {
    await request.post(path(),body,{ timeout:30000 })
    ElMessage.success('凭证已提交，等待审核')
    Object.assign(form, emptyForm)
    if (fileInput.value) fileInput.value.value = ''
    await reload()
  } catch { /* 统一请求层提供业务提示，保留输入供修正 */ }
  finally { busy.value = false }
}
async function revoke(row) {
  if (busy.value) return
  busy.value = true
  try {
    const action=row.status==='PENDING'?'撤回待审':'撤下公示'
    const {value}=await ElMessageBox.prompt(`确认${action} V${row.versionNo}（${row.reportNo}）？操作会保留历史，不会自动恢复旧版。`,action,{
      confirmButtonText:'确认提交',cancelButtonText:'返回',inputPlaceholder:'请填写原因（最多 200 字）',
      inputValidator:v=>!!v?.trim() && v.trim().length<=200 || '请填写 1–200 字原因'
    })
    await request.post(`${path()}/${row.reportId}/revoke`,null,{params:{reason:value.trim(),expectedState:row.status==='PENDING'?'PENDING':'APPROVED'}})
    ElMessage.success('已撤销凭证')
    await reload()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') await reload()
  } finally { busy.value = false }
}
</script>

<style scoped>
.body { max-height:73vh; overflow:auto; padding:2px 9px 2px 3px; font-size:14px; color:var(--color-text-body); overflow-wrap:anywhere; }
header,.history-heading,.ops { display:flex; align-items:center; flex-wrap:wrap; gap:9px; }
header b,.history-heading b { color:var(--color-text-heading); font-size:15px; }
p { line-height:1.65; margin:6px 0; }
.hint { color:var(--color-text-secondary); }
.current { border-left:3px solid var(--color-primary); background:var(--color-primary-bg); color:var(--color-primary-dark); padding:10px 14px; border-radius:8px; font-size:13px; line-height:1.8; }
.file b { margin-right:15px; } article span { color:var(--color-text-secondary); }
.inspection-form { padding:18px; display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:14px; background:var(--color-bg-page); border-radius:14px; margin:14px 0 20px; }
label { display:grid; gap:6px; font-weight:600; font-size:13px; }
input { min-width:0; width:100%; box-sizing:border-box; padding:10px; border-radius:8px; background:var(--color-bg-card); color:var(--color-text-body); border:1px solid var(--color-border); font:400 14px var(--font-family); }
input:focus { outline:2px solid var(--color-primary); outline-offset:1px; }
input::file-selector-button { background:var(--color-primary-bg); color:var(--color-primary-dark); border:none; padding:6px 11px; border-radius:5px; margin-right:10px; cursor:pointer; }
.file,.submit { grid-column:1/-1; }.submit { text-align:right; }
.history-heading { justify-content:space-between; margin-top:18px; }
.history { min-height:60px; } article { border-top:1px solid var(--color-border); margin-top:8px; padding:12px 0; font-size:13px; }
.ops { padding-top:4px; } .remark,.notice { color:#a65719; }
@media(max-width:560px){ .inspection-form { grid-template-columns:1fr; padding:12px; } }
</style>
