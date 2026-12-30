// V2 regression suite. All writes go to the isolated local verification instance.
import assert from 'node:assert/strict'
import fs from 'node:fs'
const base='http://127.0.0.1:8082/api/'
const image=fs.readFileSync(new URL('./demo-credentials/1.png',import.meta.url))
const run=Date.now().toString(36)
async function call(path,token,body) {
  const multi=body instanceof FormData
  const res=await fetch(base+path,{method:body===undefined?'GET':'POST',headers:{...(!multi?{'Content-Type':'application/json'}:{}),...(token?{Authorization:token}:{})},body:multi?body:JSON.stringify(body)})
  return res.json()
}
async function api(path,token,body,expected=200){const r=await call(path,token,body);assert.equal(r.code,expected,`${path} ${r.code}: ${r.msg}`);return r.data}
const login=async studentNo=>(await api('user/login',null,{studentNo,password:'123456'})).token
const s=await login('20220001'), b=await login('20220002'), a=await login('admin'), other=await login('20220003')
async function product(label){
  const title=`${label}-${run}`
  await api('goods/publish',s,{categoryId:1,title,description:'独立测试库',price:2000,images:'["/catalog/phone-1.svg"]'})
  const id=(await api('goods/myPublished',s)).find(x=>x.title===title)?.goodsId
  assert.ok(id);return id
}
const item=id=>api(`goods/detail/${id}`)
const history=id=>api(`goods/${id}/inspections`,s)
const review=(rid,decision='APPROVED',remark='',expected=200)=>api(`admin/inspections/${rid}/review`,a,{decision,remark},expected)
async function upload(id,expired=false,who=s,expected=200){
 const f=new FormData();f.set('institution','模拟机构');f.set('reportNo',`T-${id}-${run}`);f.set('inspectedAt','2025-01-01T12:00:00');f.set('expiresAt',expired?'2025-12-01T12:00:00':'2036-12-01T12:00:00');f.set('file',new Blob([image],{type:'image/png'}),'proof.png');await api(`goods/${id}/inspections`,who,f,expected)
}
const buy=async id=>(await api('order/create',b,{goodsId:id,tradeType:0})).orderId
const detail=(id,token=b)=>api(`order/${id}/trade`,token)
const act=(id,token,action,extra={},expected=200)=>api(`order/${id}/trade`,token,{action,...extra},expected)
const fileStatus=async (url,t)=>{const res=await fetch(new URL(url,base),{headers:t?{Authorization:t}:{}});await res.arrayBuffer();return res.status}
async function race(id,t,body){const r=await Promise.all([1,2].map(()=>call(`order/${id}/trade`,t,body)));assert.deepEqual(r.map(x=>x.code).sort(),[200,409])}
for(const state of ['NONE','PENDING','VALID','EXPIRED','REJECTED','REVOKED']){
 const gid=await product(state);let rid
 if(state!=='NONE'){
  await upload(gid,false,other,403);await upload(gid,state==='EXPIRED');await upload(gid,false,s,409)
  const report=(await history(gid))[0];rid=report.reportId
  assert.equal(await fileStatus(report.fileUrl),404);assert.equal(await fileStatus(report.fileUrl,a),200)
  await api(`admin/inspections/${rid}/review`,b,{decision:'APPROVED'},403)
  if(state==='REJECTED'){await review(rid,'REJECTED','',400);await review(rid,'REJECTED','缺少编号')}
  if(['VALID','EXPIRED','REVOKED'].includes(state)){
   await review(rid);await review(rid,'APPROVED','',409);assert.equal(await fileStatus(report.fileUrl),200)
   if(state==='REVOKED')await api(`goods/${gid}/inspections/${rid}/revoke`,s,{})
  }
 }
 const summary=(await item(gid)).inspection;assert.equal(summary.status,state)
 if(!['VALID','EXPIRED'].includes(state))assert.ok(!summary.fileUrl&&!summary.reportNo)
 const id=await buy(gid);let t=await detail(id)
 assert.equal(t.snapshot.inspection.status,state);assert.equal(t.order.heldAmount,0);assert.equal(t.ledger.length,0);assert.equal(t.plans.length,0)
 await api(`order/${id}/trade`,other,undefined,403);await api('order/create',other,{goodsId:gid,tradeType:0},409)
 if(state==='VALID'){
  await api(`admin/inspections/${rid}/revoke`,a,{});assert.equal((await item(gid)).inspection.status,'REVOKED');assert.equal((await detail(id)).snapshot.inspection.status,'VALID');assert.equal(await fileStatus(summary.fileUrl),404)
 }
 const stages=[t.order.tradeStage]
 await act(id,s,'PAY',{},409);await race(id,b,{action:'PAY'});t=await detail(id);stages.push(t.order.tradeStage)
 assert.equal(t.order.heldAmount,2000);assert.deepEqual(t.plans.map(p=>[p.stageNo,p.amount,p.delayHours,p.status]),[[1,1200,0,'WAITING'],[2,600,48,'WAITING'],[3,200,168,'WAITING']]);assert.equal(t.ledger.length,1)
 await act(id,s,'SHIP',{},400);await act(id,s,'SHIP',{trackingNo:'LOCAL-'+id});stages.push((await detail(id)).order.tradeStage)
 await act(id,b,'ACCEPT',{},409);await act(id,b,'SIGN');t=await detail(id);stages.push(t.order.tradeStage);assert.equal(t.order.settledAmount,0)
 await race(id,b,{action:'ACCEPT'});t=await detail(id);stages.push(t.order.tradeStage)
 assert.equal(t.order.heldAmount,800);assert.equal(t.order.settledAmount,1200);assert.equal(t.ledger.length,2)
 assert.deepEqual(t.plans.map(p=>(Date.parse(p.dueAt)-Date.parse(t.order.acceptedAt))/3600000),[0,48,168])
 await act(id,a,'DEMO_DUE',{expectedStageNo:3},409);await act(id,b,'DEMO_DUE',{expectedStageNo:2},409)
 await race(id,a,{action:'DEMO_DUE',expectedStageNo:2});t=await detail(id);assert.equal(t.order.heldAmount,200)
 await act(id,a,'DEMO_DUE',{expectedStageNo:3});t=await detail(id);stages.push(t.order.tradeStage);assert.equal(t.ledger.length,4);assert.equal(t.order.heldAmount,0);assert.equal(t.order.settledAmount,2000);assert.equal(t.order.goodsStatus,1)
 assert.deepEqual(stages,['WAIT_PAYMENT','WAIT_SHIP','SHIPPED','SIGNED','RETENTION','COMPLETED']);console.log(state,id,'OK')
}
const gid=await product('取消');const unpaid=await buy(gid);await act(unpaid,b,'CANCEL');const cancelled=await detail(unpaid);assert.equal(cancelled.order.tradeStage,'CANCELLED');assert.equal(cancelled.ledger.length,0)
const paid=await buy(gid);await act(paid,b,'PAY');await act(paid,s,'CANCEL');const refunded=await detail(paid);assert.equal(refunded.order.refundedAmount,2000);assert.equal(refunded.order.goodsStatus,0);assert(refunded.plans.every(p=>p.status==='CANCELLED'))
for(const type of [1,null,undefined,'0',0.5])await api('order/create',b,{goodsId:gid,tradeType:type},400)
for(const endpoint of [`order/${paid}/inspection`,`admin/order/${paid}/inspection-result`,'order/process','point/goods','news/list']){const output=await call(endpoint,a,{});assert([404,405].includes(output.code))}
const stats=await api('admin/dashboard/stats',a);assert.ok(stats.pendingInspections>=0&&stats.retainedAmount>=0)
console.log('PASS: six identical paths, file access, snapshot, duplicate and concurrent actions, third release, cancellation, refund, retired endpoints')
