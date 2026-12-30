<template>
  <div class="admin-layout">
    <el-container direction="vertical" class="layout-container">
      <el-header class="topbar">
        <div class="topbar-left">
          <div class="topbar-title">验享购 · 管理后台</div>
        </div>
        <div class="topbar-right">
          <span class="admin-name">{{ userStore.adminInfo.nickname || '管理员' }}</span>
          <router-link to="/" class="home">用户端</router-link>
          <button type="button" class="logout" @click="logout">退出</button>
        </div>
      </el-header>
      <el-container class="body-container">
        <el-aside width="220px" class="aside">
          <el-menu :default-active="activeMenu" router class="menu">
            <el-menu-item index="/admin/dashboard"><el-icon><DataLine /></el-icon>仪表盘</el-menu-item>
            <el-menu-item index="/admin/goods"><el-icon><Goods /></el-icon>商品管理</el-menu-item>
            <el-menu-item index="/admin/category"><el-icon><Grid /></el-icon>分类管理</el-menu-item>
            <el-menu-item index="/admin/users"><el-icon><User /></el-icon>用户管理</el-menu-item>
            <el-menu-item index="/admin/inspections"><el-icon><DocumentChecked /></el-icon>凭证审核</el-menu-item>
            <el-menu-item index="/admin/orders"><el-icon><Tickets /></el-icon>订单管理</el-menu-item>
          </el-menu>
        </el-aside>
        <el-main class="main">
          <router-view />
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { DataLine, Goods, Grid, User, Tickets, DocumentChecked } from '@element-plus/icons-vue'
import { useRoute, useRouter } from 'vue-router'
import request from '../../utils/request'
import { useUserStore } from '../../store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const activeMenu = computed(() => route.path)

const logout = async () => {
  try {
    await request.post('/api/user/logout')
  } catch (e) {}
  userStore.clearAdminToken()
  router.replace('/admin/login')
}
</script>

<style scoped>
.admin-layout { height:100vh; background:var(--color-bg-page); }
.layout-container,.body-container,.main { min-height:0; height:100%; }
.topbar,.topbar-right { display:flex; align-items:center; gap:14px; }
.topbar { background:#123f39; color:#fff; justify-content:space-between; min-height:60px; }
.topbar-title { font-size:18px; font-weight:700; }
.home,.logout { color:#fff; text-decoration:none; font-size:14px; }
.logout { background:transparent; border:1px solid #ffffff55; padding:5px 11px; border-radius:7px; cursor:pointer; }
.home:hover,.logout:hover { color:#a3f0dd; }
.admin-name { color:#bce4da; font-size:14px; }
.body-container { flex:1; }
.aside { background:var(--color-bg-card); border-right:1px solid var(--color-border); }
.menu { padding:20px 12px; border-right:none; background:transparent; }
.menu :deep(.el-menu-item) { color:var(--color-text-body); height:48px; margin-bottom:5px; border-radius:10px; }
.menu :deep(.el-menu-item:hover) { background:var(--color-primary-bg); color:var(--color-primary-dark); }
.menu :deep(.el-menu-item.is-active) { font-weight:600; background:#087b69; color:#fff !important; }
.main { padding:26px; overflow:auto; }
.main :deep(.el-card) { border-radius:14px; border:1px solid var(--color-border); box-shadow:var(--shadow-sm); }
.main :deep(.el-table) { --el-table-header-bg-color:var(--color-bg-page); --el-table-border-color:var(--color-border); --el-table-header-text-color:var(--color-text-heading); }
.main :deep(.el-table__cell) { padding:12px 0; }
@media(max-width:800px) {
  .admin-name { display:none; }.topbar-title { font-size:16px; }.topbar { padding:0 14px; }
  .body-container { flex-direction:column; }
  .aside { width:100%; flex-shrink:0; border-bottom:1px solid var(--color-border); }
  .menu { display:flex; flex-wrap:nowrap; overflow-x:auto; padding:7px; gap:5px; }
  .menu :deep(.el-menu-item) { flex:none; height:37px; margin:0; padding:0 10px; }
  .menu :deep(.el-icon) { display:none; }
  .main { padding:14px; }.main :deep(.el-card__body) { padding:13px; }
}
</style>
