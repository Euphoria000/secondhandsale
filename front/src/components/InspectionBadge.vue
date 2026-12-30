<template>
  <span class="inspection-badge" :data-status="status">
    <svg v-if="status === 'VALID'" width="14" height="14" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true">
      <path d="M10 2 17 5v4c0 4.2-2.9 7.1-7 9-4.1-1.9-7-4.8-7-9V5z" />
      <path d="m6.5 9.5 2.4 2.4 4.6-4.6" />
    </svg>
    <i v-else aria-hidden="true" />
    {{ inspectionLabels[status] || '凭证状态未知' }}
  </span>
</template>

<script setup>
import { computed } from 'vue'
import { inspectionLabels } from '../utils/inspection'

const props = defineProps({ inspection: Object })
// Trust the API's status, including the historical value in an order snapshot.
const status = computed(() => props.inspection?.status || 'NONE')
</script>

<style scoped>
.inspection-badge {
  display:inline-flex; align-items:center; justify-content:center; gap:4px; flex:none;
  padding:3px 8px; border-radius:6px; font-size:12px; font-weight:600; line-height:1.45;
  white-space:nowrap; vertical-align:middle; color:#586c67; background:#eff3f2;
}
i { width:5px; height:5px; border-radius:50%; background:currentColor; }
[data-status="VALID"] { background:#daf6ec; color:#046854; }
[data-status="PENDING"], [data-status="EXPIRED"] { background:#fff0dc; color:#975016; }
[data-status="REJECTED"] { color:#9a4228; background:#fff0e9; }
</style>
