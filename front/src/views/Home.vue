<template>
  <div>
    <Navbar @publish-success="load()" />
    <main class="home-main">
      <section class="intro">
        <div class="intro-copy">
          <span class="eyebrow"><el-icon><CircleCheck /></el-icon> 验享购 · 二手好物</span>
          <h1>先看凭证，<br>再挑心仪好物。</h1>
          <p>质检凭证按需上传。无论有无凭证，<br class="mobile">都享有相同的分阶段结算保障。</p>
          <router-link to="/market" class="browse">逛商品市场 <el-icon><Right /></el-icon></router-link>
        </div>
        <aside aria-label="交易保障说明">
          <div class="head"><strong>一笔付款，三次结算</strong><small>模拟支付</small></div>
          <p>付款后全额冻结。签收不放款，买家验收后开始结算。</p>
          <div class="rail"><i></i><i></i><i></i></div>
          <div class="steps">
            <div v-for="step in steps" :key="step.time"><b>{{ step.rate }}</b><span>{{ step.time }}</span></div>
          </div>
          <p class="caption">如有待处理的售后，剩余款项暂停结算。</p>
        </aside>
      </section>
      <section aria-labelledby="goods-heading">
        <div class="section-header">
          <h2 id="goods-heading">精选在售</h2>
          <div class="tabs"><button v-for="tab in tabs" :key="tab.value" :class="{active: sort===tab.value}" @click="load(tab.value)">{{tab.name}}</button></div>
          <router-link to="/market">查看全部 <el-icon><ArrowRight /></el-icon></router-link>
        </div>
        <div v-loading="loading" class="goods-row">
          <div v-if="failed" class="feedback">商品加载失败 <el-button link type="primary" @click="load()">重新加载</el-button></div>
          <div v-else-if="!loading && !goods.length" class="feedback">暂无在售商品</div>
          <router-link v-for="item in goods" :key="item.goodsId" class="goods-card" :to="`/goods/${item.goodsId}`">
            <div class="cover">
              <img v-if="getCoverImage(item.images)" class="image" :src="getCoverImage(item.images)" :alt="item.title" loading="lazy" />
              <el-icon v-else :size="38" aria-label="暂无商品图片"><Picture /></el-icon>
            </div>
            <div class="goods-info">
              <h3>{{ item.title }}</h3>
              <InspectionBadge :inspection="item.inspection" />
              <div class="price-row"><strong><small>¥</small>{{ item.price }}</strong><span>{{ item.publisherName || '个人卖家' }}</span></div>
            </div>
          </router-link>
        </div>
      </section>
      <footer>验享购 · 商品图片为示意图，凭证与资金数据仅用于演示。</footer>
    </main>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ArrowRight, CircleCheck, Picture, Right } from '@element-plus/icons-vue'
import Navbar from '../components/Navbar.vue'
import InspectionBadge from '../components/InspectionBadge.vue'
import request from '../utils/request'
import { getCoverImage } from '../utils/image'

const steps = [{rate:'60%',time:'确认验收'},{rate:'30%',time:'验收后 48 小时'},{rate:'10%',time:'验收后 7 天'}]
const tabs = [{name:'人气',value:2},{name:'最新',value:0},{name:'低价',value:1}]
const sort = ref(2)
const goods = ref([])
const loading = ref(true)
const failed = ref(false)
let lastRequest = 0
async function load(value=sort.value) {
  const id = ++lastRequest
  sort.value = value
  loading.value = true
  failed.value = false
  try {
    const res = await request.post('/api/goods/list', { pageNum: 1, pageSize: 8, sortType: value })
    if (id===lastRequest) goods.value = res.list || []
  } catch {
    if (id===lastRequest) { failed.value = true; goods.value = [] }
  } finally {
    if (id===lastRequest) loading.value = false
  }
}
onMounted(() => load())
</script>

<style scoped>
.home-main{width:min(1180px,92%);margin:26px auto 48px}h1,h2,h3,p{margin:0}a{text-decoration:none;color:inherit}
.intro{display:grid;grid-template-columns:1.02fr 1fr;gap:42px;align-items:center;padding:clamp(25px,3.6vw,49px);border-radius:24px;color:white;background:radial-gradient(ellipse at top right,#126f60 0%,transparent 64%),#093c36;position:relative;overflow:hidden;isolation:isolate}
.intro::before,.intro::after{content:'';position:absolute;border-radius:50%;height:670px;width:670px;border:1px solid #d9ffed25;right:-6%;top:-108%;z-index:-1}.intro::after{top:56%;right:21%;height:450px;width:450px}
.eyebrow,.browse,.section-header a,.head,.tabs,.price-row{display:flex;align-items:center;gap:8px}.eyebrow{font-weight:600;letter-spacing:2px;color:#bbefdb;font-size:13px}
h1{font-size:clamp(34px,3.1vw,45px);letter-spacing:1px;line-height:1.22;margin:15px 0 12px}.intro p{color:#d8ede5;line-height:1.65;font-size:14px}.browse{width:max-content;padding:12px 22px;border-radius:12px;background:#f6b977;color:#30311f;margin-top:22px;font-weight:700;font-size:15px}.browse:hover{background:#ffcb94}
aside{background:#f4fff7;color:#153e37;padding:28px 30px 22px;border-radius:18px;box-shadow:0 20px 35px #052d2426}.head{justify-content:space-between;font-size:20px}.head small{font-size:12px;background:#dfefe6;color:#306257;border-radius:6px;padding:5px 9px}.intro aside p{color:#496960;margin-top:12px}.rail{display:grid;grid-template-columns:60fr 30fr 10fr;gap:4px;height:10px;margin:24px 0 15px}.rail i{background:#087b69;border-radius:3px}.rail i+i{background:#5dbba8}.rail i:last-child{background:#eba453}.steps{display:flex;justify-content:space-between;align-items:start;gap:8px}.steps b{display:block;font:700 27px/1.2 Arial;color:#125b51;margin-bottom:3px}.steps span{font-size:13px;color:#496960}.intro .caption{border-top:1px dashed #c3dcd1;margin-top:18px;padding-top:13px;font-size:13px}
.section-header{display:flex;align-items:center;gap:20px;margin:32px 0 17px}.section-header a{margin-left:auto;color:var(--color-text-secondary);font-size:14px}.section-header a:hover{color:var(--color-primary)}h2{font-size:23px;color:var(--color-text-heading)}.tabs button{background:transparent;color:var(--color-text-secondary);font:inherit;font-size:14px;padding:5px 11px;border:0;cursor:pointer;border-radius:8px}.tabs .active{background:var(--color-primary-bg);color:var(--color-primary);font-weight:600}
.goods-row{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:20px;min-height:140px}.feedback{grid-column:1/-1;text-align:center;padding-top:40px;color:var(--color-text-secondary)}.goods-card{background:var(--color-bg-card);border:1px solid var(--color-border);border-radius:16px;overflow:hidden;transition:box-shadow .2s,transform .2s}.goods-card:hover{transform:translateY(-3px);box-shadow:var(--shadow-lg)}.cover{display:grid;place-items:center;aspect-ratio:1.25;background:var(--color-bg-hover);color:var(--color-text-muted);overflow:hidden}.image{width:100%;height:100%;min-height:0;object-fit:cover}.goods-info{padding:15px 16px 18px}h3{margin-bottom:10px;font-size:16px;line-height:1.5;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:var(--color-text-heading)}.price-row{margin-top:14px;justify-content:space-between;flex-wrap:wrap}.price-row strong{font-size:22px;font-variant-numeric:tabular-nums;color:var(--color-primary-dark)}.price-row small{font-size:15px;margin-right:3px}.price-row span{font-size:12px;color:var(--color-text-secondary)}footer{margin-top:30px;text-align:center;font-size:12px;color:var(--color-text-secondary)}.mobile{display:none}
@media(max-width:950px){.intro{gap:22px;padding:28px}.intro aside{padding:18px}.goods-row{grid-template-columns:repeat(3,minmax(0,1fr))}.steps span{font-size:12px}}
@media(max-width:760px){.intro{grid-template-columns:1fr;gap:20px;padding:22px 18px}.intro aside{padding:16px}.intro .caption{margin-top:12px;padding-top:9px}.head{font-size:16px}.steps b{font-size:22px}.home-main{margin-top:15px}.goods-row{grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}.goods-info{padding:11px}.price-row{margin-top:10px}.price-row strong{font-size:18px}h3{font-size:14px}h2{font-size:18px}.tabs{gap:1px}.tabs button,.section-header a{font-size:12px;gap:2px}.tabs button{padding:5px 7px}.section-header{gap:8px;margin:22px 0 14px}.mobile{display:block}}
</style>
