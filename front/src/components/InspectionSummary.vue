<template>
  <section class="inspection-summary">
    <div class="summary-head">
      <b>{{ snapshot ? '下单时质检信息' : '商品质检信息' }}</b>
      <InspectionBadge :inspection="inspection" />
      <small v-if="inspection?.versionNo" class="version">{{ snapshot ? '成交快照' : '当前公示' }} · V{{ inspection.versionNo }}</small>
      <InspectionFile v-if="!snapshot && publicReport(inspection)" :file-url="inspection.fileUrl" />
    </div>
    <dl v-if="publicReport(inspection)">
      <div><dt>出具机构</dt><dd>{{ inspection.institution || '未注明' }}</dd></div>
      <div><dt>报告编号</dt><dd>{{ inspection.reportNo || '未注明' }}</dd></div>
      <div><dt>质检时间</dt><dd>{{ formatTime(inspection.inspectedAt) || '未注明' }}</dd></div>
      <div><dt>有效期至</dt><dd>{{ formatTime(inspection.expiresAt) || '未注明' }}</dd></div>
    </dl>
    <p v-if="!snapshot">{{ hint }}</p>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import InspectionBadge from './InspectionBadge.vue'
import InspectionFile from './InspectionFile.vue'
import { publicReport } from '../utils/inspection'
import { formatTime } from '../utils/time'

const props = defineProps({ inspection: Object, snapshot: Boolean })
const hint = computed(() => ({
  VALID: '凭证资料已核对，审核通过不代表商品质量合格。',
  EXPIRED: '该报告已超过有效期，仅作历史参考。',
  PENDING: '卖家提交的凭证正在审核，暂不展示原件。',
  REJECTED: '暂无审核通过的凭证，请仔细核实商品描述。',
  REVOKED: '该凭证已撤销，原件不再公开。',
}[props.inspection?.status] || '卖家暂无可展示的质检凭证，不影响下单与验收。'))
</script>

<style scoped>
.inspection-summary { padding:15px 17px; border:1px solid var(--color-border); border-radius:var(--radius-md); color:var(--color-text-body); font-size:14px; overflow-wrap:anywhere; }
.summary-head { display:flex; align-items:center; flex-wrap:wrap; gap:8px; }
.version { color:var(--color-text-secondary); font-size:12px; }
.summary-head b { color:var(--color-text-heading); }
.summary-head :deep(.view-report) { margin-left:auto; }
dl { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:8px 18px; margin:12px 0 0; }
dl div { display:flex; align-items:baseline; flex-wrap:wrap; gap:2px 10px; font-size:13px; }
dt, p { color:var(--color-text-secondary); }
dd { margin:0; font-variant-numeric:tabular-nums; }
p { margin:9px 0 0; font-size:13px; line-height:1.65; }
@media(max-width:600px) { dl { grid-template-columns:1fr; } }
</style>
