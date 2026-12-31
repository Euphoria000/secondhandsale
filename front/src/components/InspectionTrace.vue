<template>
  <details class="trace" @toggle="toggle">
    <summary>商品凭证变更记录 <small>全部版本 · 按时间排序</small></summary>
    <p v-if="loading">正在读取记录…</p>
    <p v-else-if="failed"><el-button link type="primary" @click="load">加载失败，重试</el-button></p>
    <p v-else-if="!events.length">暂无新版操作记录。升级前的审核信息请查看对应历史版本。</p>
    <ol v-else>
      <li v-for="e in events" :key="e.eventId">
        <b>V{{ e.versionNo }} · {{ actions[e.eventType] || e.eventType }}</b>
        <small>{{ formatTime(e.createdAt) }} · {{ e.actorRole==='ADMIN'?'管理员':'卖家' }} {{ e.actorName || '' }}{{ e.actorId ? ` #${e.actorId}` : '' }}</small>
        <p>{{ e.detail }}</p>
      </li>
    </ol>
  </details>
</template>
<script setup>
import {ref} from 'vue'
import request from '../utils/request'
import {formatTime} from '../utils/time'
const props=defineProps({ reportId:{type:Number,required:true} })
const actions={ REGISTER:'登记',APPROVED:'审核通过',REJECTED:'驳回',PUBLISH:'开始公示',SUPERSEDE:'被替换',ARCHIVE:'归档',VOID:'作废',WITHDRAW:'撤回待审',UNPUBLISH:'撤下公示',ITEM_CHANGED:'商品资料变更' }
const events=ref([]), loading=ref(false), failed=ref(false)
function toggle(event){ if(event.target.open) load() }
async function load(){
  if(loading.value) return
  loading.value=true; failed.value=false
  try{ events.value=await request.get(`/api/inspections/${props.reportId}/trace`) }
  catch{failed.value=true}finally{loading.value=false}
}
</script>
<style scoped>
.trace{font-size:13px;margin:12px 0;background:var(--color-bg-page);border:1px solid var(--color-border);border-radius:10px;padding:11px 14px;overflow-wrap:anywhere}
summary{cursor:pointer;color:var(--color-primary-dark);font-weight:600}small{font-weight:400;color:var(--color-text-secondary);font-size:12px;margin-left:6px}
ol{padding:0 0 0 13px;margin:14px 0 0;list-style:none;max-height:260px;overflow:auto}li{padding:0 0 10px 17px;position:relative;border-left:1px solid var(--color-border)}li::before{content:'';position:absolute;left:-4px;top:5px;width:7px;height:7px;border-radius:50%;background:var(--color-primary)}p{margin:5px 0 0;color:var(--color-text-secondary);line-height:1.5}
</style>
