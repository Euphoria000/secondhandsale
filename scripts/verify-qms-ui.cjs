// Chrome + Playwright, fixture accounts on the dedicated QA instance only.
const {chromium}=require('playwright'),assert=require('node:assert/strict'),path=require('node:path')
const ui='http://127.0.0.1:5175',api='http://127.0.0.1:8082/api/'
const title='版本验证 '+Date.now().toString(36), errors=[]
async function login(browser,account){
  const p=await browser.newPage({viewport:{width:1480,height:1000}});p.setDefaultTimeout(12000)
  p.on('pageerror',e=>errors.push(e.message));const admin=account==='admin'
  await p.goto(ui+(admin?'/admin/login':'/'));if(!admin)await p.locator('.login-text-btn').click()
  const f=admin?p:p.locator('.login-dialog');await f.locator('input').first().fill(account);await f.locator('input[type=password]').fill('123456');await f.locator('.login-btn').click()
  if(admin)await p.waitForURL('**/admin/dashboard');else await f.waitFor({state:'hidden'})
  return p
}
const row=p=>p.locator('.el-table__row').filter({hasText:title}).first()
const button=(p,name)=>p.getByRole('button',{name,exact:true}).click()
async function submit(seller,n){
  const f=seller.locator('.inspection-form')
  if(n>1)await f.getByText('凭证续期',{exact:true}).click()
  for(const [name,value] of Object.entries({institution:'示意机构',reportNo:'QA-V'+n,inspectedAt:'2025-10-20T09:00',expiresAt:`${2030+n}-10-20T09:00`}))await f.locator(`[name=${name}]`).fill(value)
  await f.locator('input[type=file]').setInputFiles(path.join(__dirname,'demo-credentials/1.png'))
  await f.locator('.upload-report').click();await seller.locator('.seller-inspections .notice').filter({hasText:`V${n}`}).waitFor()
}
async function review(admin,n){
  await admin.goto(ui+'/admin/inspections');const input=admin.locator('.qms-search input');await input.fill(title);await input.press('Enter')
  await row(admin).filter({hasText:'QA-V'+n}).getByRole('button',{name:'查验'}).click()
  const panel=admin.locator('.inspection-review');await panel.locator('.trace summary').click();await panel.locator('.trace li').first().waitFor()
  await panel.locator('.review-basis input').fill('核对报告编号、机构与关联型号');await panel.locator('textarea').fill('已核对')
  await button(panel,'审核通过');await button(admin.locator('.el-message-box'),'确认提交');await panel.waitFor({state:'hidden'})
}
;(async()=>{
  const b=await chromium.launch({channel:'chrome',headless:true})
  try{
    const s=await login(b,'20220001'),a=await login(b,'admin'),guest=await b.newPage()
    const token=await s.evaluate(()=>localStorage.getItem('yx.v2.token'))
    const request=async(endpoint,body)=>{const r=await (await s.request.fetch(api+endpoint,{headers:{Authorization:token},method:body?'POST':'GET',data:body})).json();assert.equal(r.code,200,r.msg);return r.data}
    await request('goods/publish',{categoryId:1,title,description:'交易前凭证更新',price:1250,images:'["/catalog/phone-1.svg"]'})
    const id=(await request('goods/myPublished')).find(g=>g.title===title).goodsId
    const open=async()=>{await s.goto(ui+'/user?tab=published');await row(s).locator('.manage-inspection').click()}
    const check=async n=>{await guest.goto(ui+'/goods/'+id);await guest.locator('.inspection-summary .version').filter({hasText:`V${n}`}).waitFor();assert.ok((await guest.locator('.inspection-summary').innerText()).includes('QA-V'+n))}
    await open();await submit(s,1);await review(a,1);await check(1)
    await open();await submit(s,2);await check(1);await review(a,2);await check(2)
    await open();const panel=s.locator('.seller-inspections');await panel.locator('.current').filter({hasText:'V2'}).waitFor()
    await panel.locator('.trace summary').click();await panel.locator('.trace li').filter({hasText:'被替换'}).waitFor();assert.equal(await panel.locator('.history article').count(),2)
    await button(panel,'撤下公示');const prompt=s.locator('.el-message-box');await prompt.locator('input').fill('主动撤下');await button(prompt,'确认提交')
    await panel.locator('.history article').first().getByText(/主动撤下/).waitFor();await guest.reload();await guest.locator('.inspection-summary [data-status=REVOKED]').waitFor();assert.equal(await guest.locator('.inspection-summary .view-report').count(),0)
    assert.deepEqual(errors,[]);console.log('PASS: browser V1 -> renewal V2, review, history, guest publication, withdrawal',id)
  } finally{await b.close()}
})().catch(e=>{console.error(e.message);process.exitCode=1})
