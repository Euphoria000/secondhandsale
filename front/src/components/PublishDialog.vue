<template>
  <el-dialog v-model="visible" width="min(700px, 96vw)" destroy-on-close>
    <template #header>
      <div style="display: flex; align-items: center; font-size: 18px; font-weight: bold; color: var(--color-text-body);">
        <el-icon style="margin-right: 8px; color: var(--color-primary);"><Plus v-if="!isEdit" /><Edit v-else /></el-icon>
        {{ isEdit ? '编辑商品' : '发布商品' }}
      </div>
    </template>
    <p v-if="isEdit" class="edit-warning">修改商品标题、分类或描述后，关联的待审或已核验凭证将作废。请在「我的发布」重新提交。</p>
    <el-form :model="form" :rules="rules" ref="formRef" label-width="100px" class="publish-form">
      <el-form-item label="商品标题" prop="title">
        <el-input v-model="form.title" placeholder="请输入商品标题（如：9成新 苹果耳机）" maxlength="50" show-word-limit />
      </el-form-item>
      
      <el-form-item label="商品分类" prop="categoryId">
        <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
          <el-option v-for="item in categoryList" :key="item.categoryId" :label="item.name" :value="item.categoryId" />
        </el-select>
      </el-form-item>

      <el-form-item label="商品图片">
        <div class="proof-notice">商品图片会公开展示。质检报告请在发布后，前往「我的发布」单独上传。</div>
        <el-upload
          :action="uploadUrl"
          :headers="headers"
          list-type="picture-card"
          v-model:file-list="fileList"
          :on-success="handleUploadSuccess"
          :on-remove="handleRemove"
          :limit="5"
        >
          <el-icon><Plus /></el-icon>
        </el-upload>
        <div class="el-upload__tip">只能上传 jpg/png 文件，且不超过 5 张</div>
      </el-form-item>

      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="原价" prop="originalPrice">
            <el-input-number v-model="form.originalPrice" :min="0.01" :precision="2" :step="1" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="出售价格" prop="price">
            <el-input-number v-model="form.price" :min="0.10" :precision="2" :step="1" style="width: 100%" />
          </el-form-item>
        </el-col>
      </el-row>

      <el-form-item label="详细描述" prop="description">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="4"
          placeholder="请详细描述商品的新旧程度、购买时间、转手原因等信息"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" class="submit-btn" @click="submitForm" :loading="loading">{{ isEdit ? '保存修改' : '确认发布' }}</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { Plus, Edit } from '@element-plus/icons-vue'
import { useUserStore } from '../store/user'
import request from '../utils/request'
import { ElMessage } from 'element-plus'
import { getUploadUrl, getCoverImage } from '../utils/image'

const visible = ref(false)
const userStore = useUserStore()
const formRef = ref(null)
const loading = ref(false)

const categoryList = ref([])
const imageUrls = ref([])

// 上传地址和请求头（响应式，token 变化时自动更新）
const uploadUrl = getUploadUrl()
const headers = computed(() => ({
  Authorization: userStore.token
}))

const defaultForm = {
  goodsId: undefined,
  title: '',
  categoryId: null,
  originalPrice: undefined,
  price: undefined,
  description: '',
  images: ''
}

const form = reactive({ ...defaultForm })

const rules = reactive({
  title: [{ required: true, message: '请输入商品标题', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  price: [{ required: true, message: '请输入出售价格', trigger: 'blur' }],
  description: [{ required: true, message: '请输入详细描述', trigger: 'blur' }]
})

const isEdit = ref(false)
const fileList = ref([])

const open = async (goods = null) => {
  if (goods) {
    isEdit.value = true
    // 只提交可编辑字段和商品编号，不直接回传列表行。
    for (const key of Object.keys(defaultForm)) form[key] = goods[key] ?? defaultForm[key]
    try {
      imageUrls.value = JSON.parse(goods.images)
      fileList.value = imageUrls.value.map(url => ({
        name: url,
        url: url.startsWith('http') ? url : getCoverImage(url)
      }))
    } catch (e) {
      imageUrls.value = []
      fileList.value = []
    }
  } else {
    isEdit.value = false
    Object.assign(form, defaultForm)
    imageUrls.value = []
    fileList.value = []
  }

  if (formRef.value) {
    formRef.value.resetFields()
  }
  visible.value = true
  
  if (categoryList.value.length === 0) {
    try {
      categoryList.value = await request.get('/api/category/list')
    } catch (error) {
      ElMessage.error('获取分类列表失败')
    }
  }
}

const handleUploadSuccess = (response, uploadFile) => {
  if (response.code === 200) {
    imageUrls.value.push(response.data)
  } else {
    ElMessage.error(response.msg || '上传失败')
  }
}

const handleRemove = (uploadFile) => {
  let url = ''
  if (uploadFile.response && uploadFile.response.data) {
    url = uploadFile.response.data
  } else {
    url = uploadFile.name
  }
  const index = imageUrls.value.indexOf(url)
  if (index !== -1) {
    imageUrls.value.splice(index, 1)
  }
}

const submitForm = () => {
  formRef.value.validate(async (valid) => {
    if (valid) {
      if (imageUrls.value.length === 0) {
        ElMessage.warning('请至少上传一张商品图片')
        return
      }
      form.images = JSON.stringify(imageUrls.value)
      
      loading.value = true
      try {
        if (isEdit.value) {
          await request.post('/api/goods/update', form)
          ElMessage.success('保存成功')
        } else {
          await request.post('/api/goods/publish', form)
          ElMessage.success('发布成功')
        }
        visible.value = false
        
        emit('success')
      } catch (error) {
        // 错误已由 request.js 拦截器处理
      } finally {
        loading.value = false
      }
    }
  })
}

const emit = defineEmits(['success'])
defineExpose({ open })
</script>

<style scoped>
.publish-form {
  padding: 10px 20px 0;
}
:deep(.el-form-item__label) {
  font-weight: 600;
  color: var(--color-text-body);
}
.proof-notice { width:100%; color:var(--color-text-secondary); font-size:13px; line-height:1.65; margin-bottom:10px; }
.submit-btn {
  background: linear-gradient(135deg, var(--color-primary-light), var(--color-primary));
  border: none;
  box-shadow: 0 4px 15px var(--color-primary-shadow);
}
.submit-btn:hover {
  background: linear-gradient(135deg, var(--color-primary-light), var(--color-primary-dark));
  box-shadow: 0 6px 20px var(--color-primary-shadow);
}
.edit-warning { color:#985019; background:#fff4e6; padding:10px 15px; border-radius:10px; font-size:13px; margin:0 0 9px; line-height:1.7; }
@media(max-width:600px) {
  .publish-form { padding:6px 0; }
  .publish-form :deep(.el-col-12) { flex:0 0 100%; max-width:100%; }
}
</style>