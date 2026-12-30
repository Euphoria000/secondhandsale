// Populate only the local, fresh V2 showcase. All changes go through normal business APIs.
import fs from 'node:fs'
import assert from 'node:assert/strict'
const url='http://127.0.0.1:8081/api/'
async function request(path,token,body){
  const form=body instanceof FormData
  const response=await fetch(url+path,{method:body?'POST':'GET',headers:{...(token?{Authorization:token}:{}),...(form?{}:{'Content-Type':'application/json'})},body:form?body:JSON.stringify(body)})
  const result=await response.json();assert.equal(result.code,200,`${path}: ${result.msg}`);return result.data
}
const login=async studentNo=>(await request('user/login',null,{studentNo,password:'123456'})).token
const staff=await login('admin'), buyer=await login('20220002')
const sellers=new Map()
async function seller(id){if(!sellers.has(id))sellers.set(id,await login(String(20220000+id-1)));return sellers.get(id)}
const goods=(await request('goods/list',null,{pageSize:100,status:-1})).list
if(goods.length!==20||!goods.some(g=>g.goodsId===1&&g.title.includes('星海')))throw Error('需要新的 V2 演示库')
const localTime=days=>new Date(Date.now()+8*3600_000+days*86400_000).toISOString().slice(0,19)
for(const id of [1,3,4,5,7,9,11,12,14,16,18,19]){
 const product=goods.find(g=>g.goodsId===id);const owner=await seller(product.userId)
 const path=`goods/${id}/inspections`
 if((await request(path,owner)).length>0)continue
 const file=fs.readFileSync(new URL(`./demo-credentials/${id}.png`,import.meta.url)), data=new FormData()
 const expired=[3,14].includes(id)
 data.append('file',new Blob([file],{type:'image/png'}),`sample-${id}.png`)
 data.append('reportNo','YX-SAMPLE-'+String(id).padStart(3,'0'));data.append('institution','青杉设备服务中心（虚构）')
 data.append('inspectedAt',localTime(expired?-65:-6));data.append('expiresAt',localTime(expired?-5:54))
 await request(path,owner,data)
 const report=(await request(path,owner))[0]
 if(![5,7,16].includes(id))await request(`admin/inspections/${report.reportId}/review`,staff,{decision:id===12?'REJECTED':'APPROVED',remark:id===12?'请补充与商品版本相符的编号。':'样张商品信息与提交内容一致。'})
 console.log('凭证',id,(await request(`goods/detail/${id}`)).inspection.status)
}
// Keep the first eight products available for the on-site demonstration.
const existing=await request('order/myBuy',buyer)
for(const [goodsId,steps] of [[9,6],[10,1],[11,4],[13,2],[15,3],[17,5],[18,-1]]){
 if(existing.some(o=>o.goodsId===goodsId))continue
 const g=goods.find(item=>item.goodsId===goodsId), owner=await seller(g.userId)
 const r=await request('order/create',buyer,{goodsId,tradeType:0});const endpoint=`order/${r.orderId}/trade`
 await request(endpoint,buyer,{action:'PAY'})
 if(steps<0)await request(endpoint,buyer,{action:'CANCEL'})
 if(steps>=2)await request(endpoint,owner,{action:'SHIP',trackingNo:`YX${100000+goodsId}`})
 if(steps>=3)await request(endpoint,buyer,{action:'SIGN'})
 if(steps>=4)await request(endpoint,buyer,{action:'ACCEPT'})
 if(steps>=5)await request(endpoint,staff,{action:'DEMO_DUE',expectedStageNo:2})
 if(steps>=6)await request(endpoint,staff,{action:'DEMO_DUE',expectedStageNo:3})
 const detail=await request(endpoint,buyer);console.log('订单',r.orderId,detail.snapshot.title,detail.order.tradeStage,detail.order.heldAmount,detail.order.settledAmount)
}
