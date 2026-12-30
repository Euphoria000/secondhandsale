// Requires Playwright + Chrome. Isolated QA database and URL only.
const {chromium}=require('playwright'),assert=require('node:assert/strict'),path=require('node:path')
const ui='http://127.0.0.1:5175',api='http://127.0.0.1:8082/api/'
const title='凭证与结算联调 '+Date.now().toString(36), errors=[]
async function launch(browser,account){
 const p=await browser.newPage({viewport:{width:1520,height:1100}});p.setDefaultTimeout(10000)
 p.on('pageerror',e=>errors.push(e.message));const admin=account==='admin'
 await p.goto(ui+(admin?'/admin/login':'/'));if(!admin)await p.locator('.login-text-btn').click()
 const f=admin?p:p.locator('.login-dialog');await f.locator('input').first().fill(account);await f.locator('input[type=password]').fill('123456');await f.locator('.login-btn').click()
 if(admin)await p.waitForURL('**/admin/dashboard');else await f.waitFor({state:'hidden'})
 return p
}
const row=p=>p.locator('.el-table__row').filter({hasText:title}).first()
const confirm=p=>p.locator('.el-message-box').getByRole('button',{name:'确认提交'}).click()
async function order(p,page){await p.goto(ui+page);await row(p).getByRole('button',{name:'订单详情'}).click();await p.locator('.qc .funds').waitFor()}
async function execute(p,action){
 const form=p.locator('.qc');if(action==='SHIP')await form.locator('.tracking-input input').fill('SHIP-2000')
 await form.locator(`button[data-action="${action}"]`).click();const [res]=await Promise.all([p.waitForResponse(r=>r.url().endsWith('/trade')&&r.request().method()==='POST'),confirm(p)])
 const response=await res.json();assert.equal(response.code,200,response.msg);await p.locator('.el-message-box').waitFor({state:'hidden'});await p.locator('.qc .el-loading-mask').waitFor({state:'hidden'});console.log(action,'OK')
}
;(async()=>{
 const browser=await chromium.launch({channel:'chrome',headless:true})
 try{
  const seller=await launch(browser,'20220001'),buyer=await launch(browser,'20220002'),admin=await launch(browser,'admin')
  const token=await seller.evaluate(()=>localStorage.getItem('yx.v2.token'))
  const request=async(endpoint,body)=>{const r=await (await seller.request.fetch(api+endpoint,{headers:{Authorization:token},method:body?'POST':'GET',data:body})).json();assert.equal(r.code,200,r.msg);return r.data}
  await request('goods/publish',{categoryId:1,title,description:'验证凭证上传及统一订单快照',price:2000,images:'["/catalog/phone-1.svg"]'})
  const id=(await request('goods/myPublished')).find(g=>g.title===title).goodsId
  await seller.goto(ui+'/user?tab=published');await row(seller).locator('.manage-inspection').click();const f=seller.locator('.inspection-form')
  for(const [name,value] of Object.entries({institution:'示意机构',reportNo:'QA-'+id,inspectedAt:'2025-10-20T09:00',expiresAt:'2031-10-20T09:00'}))await f.locator(`[name=${name}]`).fill(value)
  await f.locator('input[type=file]').setInputFiles(path.join(__dirname,'demo-credentials/1.png'));await f.locator('button').click();await seller.locator('.history article').first().waitFor();console.log('submitted',id)
  await admin.goto(ui+'/admin/inspections');await row(admin).getByRole('button',{name:'查验'}).click();await admin.locator('.inspection-review .view-report').click();await admin.waitForFunction(()=>document.querySelector('.proof img')?.naturalWidth>0);await admin.keyboard.press('Escape');await admin.locator('.proof').waitFor({state:'hidden'});await admin.locator('.inspection-review textarea').fill('凭证与商品关联正确');await admin.locator('.inspection-review').getByRole('button',{name:'审核通过'}).click();await confirm(admin);await admin.locator('.inspection-review').waitFor({state:'hidden'});console.log('reviewed')
  await buyer.goto(ui+'/goods/'+id);await buyer.locator('.inspection-summary [data-status=VALID]').waitFor();await buyer.locator('.view-report').click();await buyer.waitForFunction(()=>document.querySelector('.proof img')?.naturalWidth>0);await buyer.keyboard.press('Escape');await buyer.locator('.proof').waitFor({state:'hidden'});await buyer.locator('.buy-btn').click();await buyer.getByRole('button',{name:'确认下单'}).click();await buyer.waitForURL('**/user?tab=buy');console.log('order created')
  await order(buyer,'/user?tab=buy');await execute(buyer,'PAY');assert.equal(await buyer.locator('.qc .plan').count(),3);await buyer.locator('.qc .snapshot summary').click();await buyer.locator('.snapshot [data-status=VALID]').waitFor()
  await order(seller,'/user?tab=sell');await execute(seller,'SHIP');await order(buyer,'/user?tab=buy');await execute(buyer,'SIGN');await execute(buyer,'ACCEPT');await order(admin,'/admin/orders');await execute(admin,'DEMO_DUE');await execute(admin,'DEMO_DUE');await admin.locator('.qc .plan.EXECUTED').nth(2).waitFor();assert.deepEqual(errors,[]);console.log('PASS: browser, three roles and all installments')
 } finally{await browser.close()}
})().catch(e=>{console.error(e.message);process.exitCode=1})
