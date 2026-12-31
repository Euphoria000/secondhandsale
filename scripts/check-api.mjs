// Compare the running OpenAPI contract with the reviewed, V2 allowlist and the Vue router.
import assert from 'node:assert/strict'
import fs from 'node:fs'
import { fileURLToPath } from 'node:url'
const root = new URL('../', import.meta.url)
const file = name => fileURLToPath(new URL(name, root))
const read = name => fs.readFileSync(file(name), 'utf8')
const endpoints = {
  user: ['POST login','POST register','GET info','POST update','POST updatePassword','POST logout'],
  category: ['GET list'], file: ['POST upload'],
  goods: ['POST publish','POST update','POST list','GET myPublished','GET detail/{id}','POST updateStatus'],
  favorite: ['POST add','POST remove','GET check','GET list'], comment: ['POST add','GET list/{goodsId}'],
  order: ['POST create','GET myBuy','GET mySell','GET {id}/trade','POST {id}/trade'],
  'admin/user': ['GET list','POST updateStatus'], 'admin/category': ['GET list','POST create','POST update','POST updateStatus','POST delete'],
  'admin/goods': ['POST list','POST updateStatus'], 'admin/order': ['GET list','GET detail/{id}'],
  'goods/{goodsId}/inspections': ['GET','POST','POST {reportId}/revoke'],
  'admin/inspections': ['GET','POST {reportId}/review','POST {reportId}/revoke'],
  inspections: ['GET {reportId}/file','GET {reportId}/trace'],
  'admin/dashboard': ['GET stats','GET trend']
}
const current = Object.entries(endpoints).flatMap(([prefix, entries]) => entries.map(entry => {
  const [verb, suffix] = entry.split(' ')
  return `${verb} /api/${prefix}${suffix ? '/'+suffix : ''}`
}))
const response = await fetch('http://127.0.0.1:8081/v3/api-docs')
assert.equal(response.status, 200)
const spec = await response.json()
const operations = Object.entries(spec.paths).flatMap(([path, methods]) => Object.keys(methods).map(v => `${v.toUpperCase()} ${path}`))
assert.deepEqual(operations.sort(), [...current].sort())
assert.equal(spec.components.securitySchemes.SaToken.name,'Authorization')
const routes = [...read('front/src/router/index.js').matchAll(/path: '([^']+)',\s*(?:name: '[^']+',\s*)?component: \(\) => import\('([^']+)'\),\s*meta: \{ title: '([^']+)'/g)].map(([,path,source,title]) => {
  const page = 'front/src/'+source.replace(/^\.\.\//,'')
  assert.ok(fs.existsSync(file(page)),page)
  return `|\`${path.startsWith('/') ? path : '/admin/'+path}\`|${title}|[${page.split('/').at(-1)}](../${page})|`
})
assert.equal(routes.length,13)
const rows = current.map(key => {
  const [verb,path] = key.split(' ')
  const op=spec.paths[path][verb.toLowerCase()]
  assert.ok(op.summary && op.description && op.tags.length,key)
  const role=op.description.match(/^【(.+?)】/)[1]
  if(path.startsWith('/api/admin/')) assert.equal(role,'管理员')
  if(role!=='公开') assert.ok(op.security.some(s=>s.SaToken),key)
  const inputs=(op.parameters||[]).map(p=>{
    assert.ok(p.description, key+' '+p.name)
    return `${p.in==='path'?'路径':'查询'} ${p.name}${p.required?'':'?'}`
  })
  if(op.requestBody){
    const content=op.requestBody.content
    if(content['application/json']){
      const json=content['application/json']; assert.ok(json.example, key)
      inputs.push('JSON '+json.schema.$ref.split('/').at(-1))
    }else {assert.equal(content['multipart/form-data'].schema.properties.file.format,'binary'); inputs.push('multipart '+Object.keys(content['multipart/form-data'].schema.properties).join(', '))}
  }
  const model=path.endsWith('/file')?'JPEG / PNG / PDF':op.responses['200'].content['application/json'].schema.$ref.split('/').at(-1)
  return `|${verb}|\`${path}\`|${role}|${op.summary}|${inputs.join('；') || '—'}|${model}|`
})
const models=spec.components.schemas
assert.deepEqual(models.CreateOrderDTO.properties.tradeType.enum,[0])
assert.deepEqual(models.Review.properties.decision.enum,['APPROVED','REJECTED'])
assert.ok(models.InspectionSummary.properties.versionNo && models.InspectionRecord.properties.published && models.Review.properties.basis)
assert.deepEqual(models.Action.properties.action.enum,['PAY','SHIP','SIGN','ACCEPT','CANCEL','DEMO_DUE'])
assert.ok(models.Detail.properties.plans && models.Detail.properties.snapshot && models.GoodsInfo.properties.inspection)
assert.ok(models.Detail.properties.ledger.items.properties.amount)
assert.ok(!models.GoodsQueryDTO.properties.safePageSize && !models.GoodsInfo.properties.isExchange && !models.SysUser.properties.points)
assert.ok(!models.SysUser.properties.password)
const md=`# 验享购｜当前接口与路由台账\n\n版本 ${spec.info.version}。由 [核对脚本](../scripts/check-api.mjs) 按运行实例导出，与保留清单逐项比对。[业务手册](05-接口手册.md) · [可导入的 OpenAPI 文件](openapi.json) · [变更记录](迭代4-QMS质量管理.md)\n\n## 业务接口（${rows.length} 项）\n\n按 HTTP 方法和路径计数，参数名后 ? 表示可选。JSON 请求体字段和响应模型展开见 OpenAPI。管理员接口还需验证 admin 角色；“需登录”不等于能操作他人订单。\n\n|方法|路径|身份|操作|输入|响应模型|\n|---|---|---|---|---|---|\n${rows.join('\n')}\n\n## 组件路由（${routes.length} 项）\n\n不含空子路由重定向。买卖订单通过 /user?tab=buy 和 /user?tab=sell 进入。\n\n|路由|页面|组件|\n|---|---|---|\n${routes.join('\n')}\n`
const products={'docs/04-接口与路由裁剪台账.md':md,'docs/openapi.json':JSON.stringify(spec,null,2)+'\n'}
for(const [name,value] of Object.entries(products)){
  if(process.argv.includes('--export')) fs.writeFileSync(file(name),value)
  else if(name.endsWith('.json')) assert.deepEqual(JSON.parse(read(name)),spec,'在线与离线 OpenAPI 不一致')
  else assert.ok(read(name)===value,'接口与路由台账需要重新生成')
}
console.log(`OK: ${rows.length} operations / ${Object.keys(spec.paths).length} paths / ${routes.length} routes`)
