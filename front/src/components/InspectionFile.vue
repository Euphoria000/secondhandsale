<template>
  <el-button v-if="fileUrl" class="view-report" type="primary" link :loading="loading" @click.stop="preview">查看凭证</el-button>
  <el-dialog v-model="visible" title="质检凭证原件" width="min(880px, 96vw)" top="5vh" append-to-body destroy-on-close @closed="release">
    <div v-loading="loading" class="proof">
      <template v-if="objectUrl">
        <iframe v-if="pdf" :src="objectUrl" title="质检凭证 PDF" />
        <img v-else :src="objectUrl" alt="质检凭证原图" />
      </template>
      <p v-else-if="error" role="alert">{{ error }}</p>
    </div>
    <template #footer>
      <a v-if="objectUrl" class="download" :href="objectUrl" :download="filename">下载原件</a>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { useRoute } from 'vue-router'
import { apiBase } from '../utils/apiBase'
import { useUserStore } from '../store/user'

const props = defineProps({ fileUrl: String })
const route = useRoute()
const store = useUserStore()
const loading = ref(false), visible = ref(false), error = ref('')
const objectUrl = ref(''), pdf = ref(false), filename = ref('')
let pending
const mimeTypes = { 'application/pdf': 'pdf', 'image/jpeg': 'jpg', 'image/png': 'png' }

function release() {
  pending?.abort()
  pending = null
  if (objectUrl.value) URL.revokeObjectURL(objectUrl.value)
  objectUrl.value = ''
  loading.value = false
}
onBeforeUnmount(release)

async function preview() {
  if (loading.value || !props.fileUrl) return
  release()
  const controller = pending = new AbortController()
  error.value = ''
  visible.value = loading.value = true
  try {
    const base = new URL(apiBase || '/', window.location.origin)
    const url = new URL(props.fileUrl, base)
    if (url.origin !== base.origin || !['http:', 'https:'].includes(url.protocol)) throw Error('凭证地址无效')
    const token = route.path.startsWith('/admin') ? store.adminToken : store.token
    // The JSON request interceptor unwraps Result, so binary files use authenticated fetch instead.
    const res = await fetch(url, { headers: token ? { Authorization: token } : {}, signal: controller.signal, cache:'no-store', redirect:'error' })
    const mime = res.headers.get('content-type')?.split(';')[0].toLowerCase()
    if (mime?.includes('json')) {
      const result = await res.json()
      throw Error(result.msg || '凭证暂不可用')
    }
    if (!res.ok) throw Error('凭证已失效或无权访问')
    const file = await res.blob()
    const bytes = new Uint8Array(await file.slice(0,12).arrayBuffer())
    const head = String.fromCharCode(...bytes)
    const kind = head.startsWith('%PDF-') ? 'application/pdf'
      : head.startsWith('\x89PNG') ? 'image/png'
      : head.startsWith('\xff\xd8\xff') ? 'image/jpeg' : ''
    if (!kind || (mimeTypes[mime] && kind !== mime)) throw Error('文件格式不支持在线预览')
    if (pending !== controller) return
    pdf.value = kind === 'application/pdf'
    filename.value = `质检凭证.${mimeTypes[kind]}`
    objectUrl.value = URL.createObjectURL(file.slice(0, file.size, kind))
  } catch (e) {
    if (pending === controller) error.value = e instanceof TypeError ? '凭证加载失败，请稍后再试' : e.message
  } finally {
    if (pending === controller) loading.value = false
  }
}
</script>

<style scoped>
.proof { min-height:160px; display:grid; place-items:center; background:var(--color-bg-page); border-radius:12px; overflow:auto; }
.proof img { max-width:100%; max-height:68vh; object-fit:contain; }
.proof iframe { width:100%; height:68vh; border:0; }
.download { color:var(--color-primary); margin-right:18px; }
</style>
