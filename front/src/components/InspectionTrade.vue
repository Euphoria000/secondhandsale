<template>
  <el-dialog v-model="visible" title="订单详情" width="min(790px, 96vw)" top="4vh" append-to-body destroy-on-close
    :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy" @closed="reset">
    <div ref="scrollArea" v-loading="busy" class="qc">
      <template v-if="data">
        <div class="heading">
          <strong>{{ snapshot.title || order.goodsTitle }}</strong>
          <el-tag :type="orderTag(order)">{{ orderStatus(order) }}</el-tag>
        </div>
        <div class="row meta">
          <span>订单号 {{ order.orderNo }}　买家 {{ order.buyerName || '—' }} / 卖家 {{ order.sellerName || '—' }}</span>
          <el-button link type="primary" :disabled="busy" @click="refresh">刷新进度</el-button>
        </div>

        <ol v-if="progressIndex >= 0" class="steps" aria-label="订单进度">
          <li v-for="(step,i) in progress" :key="step.key" :class="{passed:i<progressIndex,current:i===progressIndex}" :aria-current="i===progressIndex?'step':undefined">
            <i>{{ i < progressIndex ? '✓' : i+1 }}</i><span>{{ step.text }}</span>
          </li>
        </ol>
        <section class="action-area">
          <div class="instructions">
            <strong>{{ hints[order.tradeStage] }}</strong>
            <span v-if="order.tradeStage==='WAIT_PAYMENT' && order.payDeadline">请于 {{ formatTime(order.payDeadline) }} 前付款，逾期订单自动取消。</span>
            <span v-if="order.trackingNo">物流单号：{{ order.trackingNo }}</span>
            <span v-if="order.acceptedAt">验收时间：{{ formatTime(order.acceptedAt) }}</span>
            <span v-if="order.tradeStage==='RETENTION' && nextPlan?.dueAt">下期计划于 {{ formatTime(nextPlan.dueAt) }} 执行，待处理售后将暂停放款。</span>
          </div>
          <div v-if="actions.length" class="actions">
            <el-input v-if="actions.includes('SHIP')" v-model="trackingNo" class="tracking-input" placeholder="请输入物流单号" aria-label="物流单号" maxlength="64" clearable @keyup.enter="act('SHIP')" />
            <el-button v-for="action in actions" :key="action" :data-action="action" :type="action==='CANCEL'?'danger':'primary'"
              :plain="['CANCEL','DEMO_DUE'].includes(action)" :disabled="busy || (action==='DEMO_DUE' && !nextPlan)" @click="act(action)">
              {{ labels[action] }}
            </el-button>
          </div>
        </section>

        <section class="funds">
          <div class="row"><b>订单金额 {{ money(order.amount) }}</b><span>模拟支付 · 不扣除真实资金</span></div>
          <div class="bar" aria-hidden="true"><div v-for="part in parts" :key="part.name" :style="{background:part.color,width:`${part.value/order.amount*100}%`}" /></div>
          <div class="sums"><div v-for="part in parts" :key="part.name"><span>{{ part.name }}</span><strong :style="{color:part.color}">{{ money(part.value) }}</strong></div></div>
        </section>

        <h3>结算计划</h3>
        <div v-if="plans.length" class="plans">
          <article v-for="plan in plans" :key="plan.stageNo" class="plan" :class="plan.status">
            <div class="row"><b>第 {{ plan.stageNo }} 期 · {{ plan.ratio }}%</b><small>{{ planStates[plan.status] || plan.status }}</small></div>
            <strong>{{ money(plan.amount) }}</strong>
            <span>{{ delayText(plan.delayHours) }}</span>
            <time v-if="plan.executedAt">已执行 {{ formatTime(plan.executedAt) }}</time>
            <time v-else-if="plan.dueAt && plan.status==='PENDING'">预计 {{ formatTime(plan.dueAt) }}</time>
          </article>
        </div>
        <p v-else class="empty">{{ order.tradeStage==='WAIT_PAYMENT' ? '付款后生成三期计划：验收时 60%，验收后 48 小时 30%，验收后 7 天 10%。' : '暂无结算计划' }}</p>

        <details class="snapshot" v-if="data.snapshot">
          <summary>下单快照<span>购买时的商品与质检信息</span></summary>
          <div class="snapshot-main">
            <img v-if="cover" :src="cover" alt="下单时的商品图片" />
            <div><b>{{ snapshot.title }}　{{ money(snapshot.price) }}</b><p>{{ snapshot.description }}</p></div>
          </div>
          <InspectionSummary :inspection="snapshot.inspection" snapshot />
        </details>
        <h3>资金流水</h3>
        <p v-if="!data.ledger?.length" class="empty">暂无资金变动</p>
        <div v-for="item in data.ledger" :key="item.record_no" class="row line">
          <div>{{ item.remark || recordTypes[item.record_type] || item.record_type }}<div class="sub">{{ formatTime(item.created_time) }} · {{ item.record_no }}</div></div>
          <span>{{ receivers[item.receiver_type] || item.receiver_type }}　<b>{{ money(item.amount) }}</b></span>
        </div>
        <h3>交易记录</h3>
        <div v-for="(e,index) in data.events" :key="index" class="event">
          <time>{{ formatTime(e.created_time) }}</time><span>{{ e.detail || e.event_type }}</span>
        </div>
      </template>
      <el-button v-else-if="!busy" @click="refresh">重新加载</el-button>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import InspectionSummary from './InspectionSummary.vue'
import { orderStatus, orderTag, money } from '../utils/tradeStage'
import { formatTime } from '../utils/time'
import { getCoverImage } from '../utils/image'
import request from '../utils/request'

const emit = defineEmits(['changed'])
const visible = ref(false), busy = ref(false), id = ref(null), data = ref(null)
const trackingNo = ref(''), scrollArea = ref(null)
const order = computed(() => data.value?.order)
const snapshot = computed(() => data.value?.snapshot || {})
const cover = computed(() => getCoverImage(Array.isArray(snapshot.value.images) ? JSON.stringify(snapshot.value.images) : snapshot.value.images))
const plans = computed(() => [...(data.value?.plans || [])].sort((a,b) => a.stageNo - b.stageNo))
const nextPlan = computed(() => plans.value.find(p => ['PENDING','WAITING'].includes(p.status)))
const labels = { PAY:'模拟付款', SHIP:'确认发货', SIGN:'确认签收', ACCEPT:'确认验收', CANCEL:'取消订单', DEMO_DUE:'演示：模拟下一期' }
// Server decides what this viewer may do. Inspection status never participates here.
const actions = computed(() => (data.value?.actions || []).filter(action => Object.hasOwn(labels,action)))
const planStates = { WAITING:'待验收', PENDING:'待结算', EXECUTED:'已结算', CANCELLED:'已取消' }
const recordTypes = { HOLD:'冻结', RELEASE:'放款', REFUND:'退款' }
const receivers = { PLATFORM:'平台冻结', BUYER:'买家', SELLER:'卖家' }
const progress = [
  {key:'WAIT_PAYMENT',text:'付款'}, {key:'WAIT_SHIP',text:'发货'}, {key:'SHIPPED',text:'签收'},
  {key:'SIGNED',text:'验收'}, {key:'RETENTION',text:'分期结算'}, {key:'COMPLETED',text:'完成'},
]
const progressIndex = computed(() => progress.findIndex(step => step.key === order.value?.tradeStage))
const hints = {
  WAIT_PAYMENT:'订单已创建，商品已锁定，尚未付款。', WAIT_SHIP:'货款已全额冻结，等待卖家发货。',
  SHIPPED:'商品已寄出，收到包裹后请确认签收。', SIGNED:'已签收，请核对商品。确认验收后将结算首款。',
  RETENTION:'已验收，剩余货款按计划分期结算。', COMPLETED:'全部货款已结清。',
  CANCELLED:'订单已取消，未产生扣款。', REFUNDED:'订单已关闭，已付款项退回买家。',
}
const parts = computed(() => [
  { name:'当前冻结', value:order.value.heldAmount, color:'#ffcb86' },
  { name:'卖家已结算', value:order.value.settledAmount, color:'#86efd4' },
  { name:'已退买家', value:order.value.refundedAmount, color:'#ccdafa' },
])
const delayText = hours => Number(hours) === 0 ? '验收时' : Number(hours) === 168 ? '验收后 7 天' : `验收后 ${hours} 小时`
const url = () => `/api/order/${id.value}/trade`

function reset() { data.value = null; trackingNo.value = '' }
async function refresh() {
  if (busy.value) return
  busy.value = true
  try {
    data.value = await request.get(url())
    emit('changed')
  } catch { data.value = null }
  finally { busy.value = false }
}
function open(orderId) {
  if (busy.value) return
  reset()
  id.value = orderId
  visible.value = true
  refresh()
}
defineExpose({ open })

async function act(action) {
  if (busy.value || !actions.value.includes(action)) return
  const payload = {action}
  if (action === 'SHIP') {
    payload.trackingNo = trackingNo.value.trim()
    if (!payload.trackingNo || /\s/.test(payload.trackingNo)) return ElMessage.warning('请填写不含空格的物流单号')
  }
  if (action === 'DEMO_DUE') {
    if (!nextPlan.value) return
    payload.expectedStageNo = Number(nextPlan.value.stageNo)
  }
  const prompts = {
    PAY:`模拟支付 ${money(order.value.amount)}。全额冻结，验收后分三期结算，不会真实扣款。`,
    SHIP:`确认已发货，物流单号为 ${payload.trackingNo}？`,
    SIGN:'请确认已收到包裹。签收不放款，请检查商品后再确认验收。',
    ACCEPT:'确认商品与下单信息相符？验收后向卖家结算首款，余额分两期结算。',
    CANCEL:order.value.tradeStage==='WAIT_PAYMENT' ? '取消后商品恢复在售，不会扣款。' : '取消后商品恢复在售，已冻结款项全额退回买家。',
    DEMO_DUE:`仅演示：模拟本订单第 ${payload.expectedStageNo} 期到期，其他期次不提前执行。`,
  }
  busy.value = true
  try {
    await ElMessageBox.confirm(prompts[action],labels[action],{confirmButtonText:'确认提交',cancelButtonText:'返回'})
    await request.post(url(),payload)
    trackingNo.value = ''
    ElMessage.success('订单已更新')
  } catch (e) {
    if (e==='cancel'||e==='close') return
  } finally { busy.value = false }
  if (scrollArea.value) scrollArea.value.scrollTop = 0
  await refresh()
}
</script>

<style scoped>
.qc { min-height:130px; max-height:76vh; overflow:auto; padding:0 8px 5px 3px; line-height:1.6; overflow-wrap:anywhere; font-size:14px; color:var(--color-text-body); font-variant-numeric:tabular-nums; }
.row,.actions,.heading,.action-area { display:flex; align-items:center; gap:8px; flex-wrap:wrap; }
.row,.action-area { justify-content:space-between; }
.heading { gap:12px; }.heading strong { color:var(--color-text-heading); font-size:18px; }
.meta,.sub,time,.empty,.snapshot summary span { color:var(--color-text-secondary); font-size:12px; }
.steps { padding:0; list-style:none; display:flex; align-items:flex-start; margin:19px 0 13px; }
.steps li { flex:1; position:relative; text-align:center; color:var(--color-text-secondary); font-size:12px; }
.steps li:not(:last-child)::after { content:''; position:absolute; top:12px; left:calc(50% + 15px); width:calc(100% - 30px); height:2px; background:var(--color-border); }
.steps i { display:grid; place-items:center; width:25px; height:25px; margin:0 auto 4px; background:var(--color-bg-hover); border-radius:50%; font-style:normal; }
.steps .current { color:var(--color-primary); font-weight:700; }.steps .current i { background:#087b69; color:white; }
.steps .passed i { background:#dff5ed; color:#087b69; }.steps .passed::after { background:#9dd2c3 !important; }
.action-area { background:var(--color-bg-page); border-radius:12px; padding:13px; }
.instructions { display:flex; flex-direction:column; flex:1 1 235px; font-size:13px; gap:3px; }
.instructions span { color:var(--color-text-secondary); font-size:12px; }
.actions .el-button { margin-left:0; }.tracking-input { width:178px; }
.funds { background:linear-gradient(117deg,#123e38,#10564c); color:#fff; padding:17px; border-radius:14px; margin-top:15px; }
.funds span { font-size:12px; color:#d5eee8; }
.bar { display:flex; height:6px; border-radius:5px; overflow:hidden; margin:14px 0; background:#ffffff22; }
.sums,.plans { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:9px; }
.sums strong { font-size:clamp(15px,2.6vw,21px); display:block; }
h3 { margin:19px 0 8px; font-size:15px; color:var(--color-text-heading); }
.plan { display:grid; align-content:start; gap:2px; border:1px solid var(--color-border); border-radius:12px; padding:11px; font-size:13px; }
.plan strong { display:block; font-size:19px; color:var(--color-text-heading); }
.plan small { color:var(--color-text-secondary); font-size:12px; }.plan.EXECUTED { background:var(--color-primary-bg); border-color:transparent; }
.plan.EXECUTED small { color:var(--color-primary-dark); }.plan.PENDING small { color:#b65b13; }
.snapshot { padding:12px 0; margin-top:16px; border-block:1px solid var(--color-border); }
.snapshot summary { font-weight:600; cursor:pointer; }.snapshot summary span { margin-left:10px; font-weight:400; }
.snapshot-main { display:flex; align-items:center; gap:10px; padding:13px 0; }
.snapshot-main img { width:68px; height:68px; border-radius:9px; object-fit:cover; }.snapshot-main p { margin:5px 0; white-space:pre-wrap; }
.line { padding:8px 0; border-bottom:1px solid var(--color-border-light); }
.event { display:flex; flex-wrap:wrap; gap:3px 12px; margin:5px 0; }.event time { min-width:118px; }
@media(max-width:650px) {
  .plans { grid-template-columns:1fr; }.plan { grid-template-columns:1fr auto; column-gap:8px; align-items:center; }
  .plan time { grid-column:1/-1; }.plan strong { font-size:17px; }.steps li { font-size:11px; }
  .actions { width:100%; }.tracking-input { width:100%; }.qc { padding-right:5px; }
}
</style>
