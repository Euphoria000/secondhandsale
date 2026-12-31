// Isolated API regression. Never point this suite at the showcase database.
import assert from 'node:assert/strict'
import fs from 'node:fs'
const base='http://127.0.0.1:8082/api/'
const image=fs.readFileSync(new URL('./demo-credentials/1.png',import.meta.url))
const stamp=Date.now().toString(36)
async function call(path,token,body,expected=200){
  const multi=body instanceof FormData
  const res=await fetch(base+path,{method:body===undefined?'GET':'POST',headers:{...(!multi?{'Content-Type':'application/json'}:{}),...(token?{Authorization:token}:{})},body:multi?body:JSON.stringify(body)})
  const r=await res.json()
  if(expected===null) return r.code
  assert.equal(r.code,expected,`${path}: ${r.msg}`);return r.data
}
const login=async studentNo=>(await call('user/login',null,{studentNo,password:'123456'})).token
const s=await login('20220001'), b=await login('20220002'), a=await login('admin')
const product={title:`凭证版本回归-${stamp}`,price:1399,categoryId:1,description:'同一商品，核对版本和公示状态',images:'["/catalog/phone-1.svg"]'}
await call('goods/publish',s,product)
const goodsId=(await call('goods/myPublished',s)).find(g=>g.title===product.title).goodsId
const path=`goods/${goodsId}/inspections`, history=()=>call(path,s)
const current=async()=> (await call(`goods/detail/${goodsId}`)).inspection
const search=status=>call(`admin/inspections?goodsId=${goodsId}&status=${status}&keyword=${stamp}`,a)
const file=async (id,token,expected)=>{const r=await fetch(`${base}inspections/${id}/file`,{headers:token?{Authorization:token}:{}});assert.equal(r.status,expected);if(expected===200)assert.deepEqual(Buffer.from(await r.arrayBuffer()),image)}
const trace=(id,who,code)=>call(`inspections/${id}/trace`,who,undefined,code)
const submit=(n,year,type,code)=>{
  const data=new FormData();data.set('file',new Blob([image],{type:'image/png'}),'sample.png')
  data.set('institution','凭证回归（模拟）');data.set('reportNo',`${stamp}-${n}`);data.set('inspectedAt','2024-01-01T10:00:00');data.set('expiresAt',`${year}-10-20T10:00:00`)
  if(type)data.set('changeType',type)
  return call(path,s,data,code)
}
const basis=`内部核对-${stamp}`
const review=(id,decision='APPROVED',code)=>call(`admin/inspections/${id}/review`,a,{decision,remark:'资料核查说明',basis},code)
const stop=(id,state,code)=>call(`${path}/${id}/revoke?expectedState=${state}&reason=revision`,s,{},code)
const first=async()=> (await history())[0]
const race=async jobs=>assert.deepEqual((await Promise.all(jobs)).sort(),[200,409])
await race([submit(1,2035,null,null),submit(1,2035,null,null)])
const v1=await first();assert.equal(v1.versionNo,1);assert.equal(v1.changeType,'INITIAL');assert.equal(v1.previousReportId,null)
await trace(v1.reportId,b,404);await trace(v1.reportId,null,401);await file(v1.reportId,null,404)
await race([review(v1.reportId,'APPROVED',null),review(v1.reportId,'APPROVED',null)])
await stop(v1.reportId,'PENDING',409)
await file(v1.reportId,null,200);assert.equal((await current()).versionNo,1)
assert.equal((await search('PUBLISHED')).list[0].reviewBasis,basis);assert.ok(!JSON.stringify(await history()).includes(basis))
console.log('PASS register, concurrent submit/review, rights, hidden basis')
await submit(2,2035,'RENEWAL',400);await submit(2,2036,'RENEWAL')
const v2=await first();assert.equal(v2.previousReportId,v1.reportId);assert.equal((await current()).reportId,v1.reportId)
await file(v2.reportId,null,404);await file(v1.reportId,null,200)
const listed=await call('goods/list',null,{keyword:product.title});assert.equal(listed.list[0].inspection.versionNo,1)
await review(v2.reportId,'REJECTED');assert.equal((await current()).versionNo,1)
await submit(3,2025,'UPDATE');const v3=await first();await review(v3.reportId)
assert.equal((await current()).versionNo,1);assert.equal((await first()).published,false);await file(v3.reportId,null,404)
await submit(4,2037,'RENEWAL');const v4=await first()
const order=await call('order/create',b,{goodsId,tradeType:0})
const orderPath=`order/${order.orderId}/trade`
const snapshot=async()=> (await call(orderPath,b)).snapshot.inspection
const before=await snapshot();assert.equal(before.versionNo,1);assert.ok(!before.fileUrl)
await review(v4.reportId);assert.equal((await current()).versionNo,4);await file(v4.reportId,null,200)
await file(v1.reportId,null,404);await file(v1.reportId,s,200);await file(v1.reportId,a,200)
assert.equal((await search('PUBLISHED')).total,1);assert.equal((await search('ARCHIVED')).total,2)
await stop(v1.reportId,'APPROVED',409);await stop(v4.reportId,'APPROVED');assert.equal((await current()).hasInspection,false)
await file(v1.reportId,null,404);await file(v4.reportId,null,404);assert.deepEqual(await snapshot(),before)
await call(orderPath,b,{action:'CANCEL'});console.log('PASS retained publication, rejection, expiry, replacement, no fallback, immutable snapshot')
await submit(5,2038,'UPDATE');const v5=await first();await stop(v5.reportId,'PENDING')
await submit(6,2039,'UPDATE');const v6=await first();await review(v6.reportId)
await submit(7,2040,'RENEWAL');const v7=await first()
await call('goods/update',s,{...product,goodsId,price:1300});assert.equal((await current()).versionNo,6)
await call('goods/update',s,{...product,goodsId,title:product.title+'（变更）'})
assert.equal((await current()).hasInspection,false);await file(v6.reportId,null,404);await review(v7.reportId,'APPROVED',409)
await submit(8,2041,'UPDATE');const v8=await first()
await race([review(v8.reportId,'APPROVED',null),stop(v8.reportId,'PENDING',null)])
const adminEvents=await trace(v1.reportId,a), sellerEvents=await trace(v8.reportId,s)
assert.equal(adminEvents.length,sellerEvents.length);assert.ok(adminEvents.every(e=>e.actorName&&e.actorId));assert.ok(sellerEvents.every(e=>!e.actorName&&!e.actorId));assert.ok(!JSON.stringify(sellerEvents).includes(basis))
assert.equal(adminEvents.filter(e=>e.eventType==='ITEM_CHANGED').length,2)
for(const action of ['REGISTER','APPROVED','REJECTED','SUPERSEDE','ARCHIVE','UNPUBLISH','WITHDRAW','PUBLISH']) assert.ok(adminEvents.some(e=>e.eventType===action),action)
console.log('PASS edit invalidation, review/withdraw contention and trace:',goodsId,adminEvents.length,'events')
