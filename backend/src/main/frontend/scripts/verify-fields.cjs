const {chromium}=require('playwright');
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const base=process.env.PREVIEW_URL||'http://127.0.0.1:5184/ai/';
const output=path.resolve(__dirname,'../../../../doc/ui-review');
(async()=>{
 const browser=await chromium.launch({channel:process.env.PLAYWRIGHT_CHANNEL||(process.platform==='win32'?'msedge':undefined),headless:true});
 try{
  const page=await browser.newPage({viewport:{width:1440,height:1050},reducedMotion:'reduce'}),errors=[],checks=[];
  page.on('pageerror',e=>errors.push(e.message));
  const check=(name,value=true)=>{assert.ok(value,name);checks.push(name);console.log('PASS',name);};
  const ok=data=>({status:200,contentType:'application/json',body:JSON.stringify({code:200,farmData:data})});
  let signedIn=false,records=[],saved;
  const plots=[];
  await page.route('**/wxapi/farmer/me',r=>r.fulfill(signedIn?ok({farmerId:7,farmerName:'田块入口测试'}):{status:401,body:'{"code":401}'}));
  await page.route('**/wxapi/farmer/login',r=>{signedIn=true;return r.fulfill(ok({farmerId:7,farmerName:'田块入口测试'}));});
  await page.route('**/wxapi/plot/my/7',r=>r.fulfill(ok(plots)));
  await page.route('**/web/crop/all',r=>r.fulfill(ok([{cropId:4,cropName:'番茄'}])));
  await page.route('**/wxapi/warn/my/7',r=>r.fulfill(ok([])));
  await page.route('**/wxapi/sim/trend/**',r=>r.fulfill(ok([])));
  await page.route('**/web/ai/runs**',r=>r.fulfill(ok([])));
  await page.route('**/web/ai/fields**',r=>{
   const url=new URL(r.request().url()),body=r.request().method()==='POST'?r.request().postDataJSON():null;
   if(url.pathname.endsWith('/conditions'))return r.fulfill(ok(null));
   if(url.pathname.endsWith('/records')){
    if(body){saved=body;records.unshift({...body,recordId:records.length+1,operator:'农户自报#7',recordTime:new Date().toISOString()});return r.fulfill(ok(null));}
    return r.fulfill(ok(records));
   }
   if(body){if(/\/fields\/\d+$/.test(url.pathname)){Object.assign(plots[0],{plotCode:body.name,soilType:body.soil,plotArea:body.area,cropId:body.cropId});return r.fulfill(ok(null));}
    const plotId=71+plots.length;plots.push({plotId,plotCode:body.name,soilType:body.soil,plotArea:body.area,cropId:body.cropId,plotStatus:body.cropId?1:0});return r.fulfill(ok(plotId));}
   return r.fulfill(ok(null));
  });
  await page.goto(base+'#/fields');
  await page.getByRole('button',{name:'登录并管理我的田块',exact:true}).click();
  await page.getByRole('textbox',{name:'手机号',exact:true}).fill('13800000000');await page.getByRole('textbox',{name:'密码',exact:true}).fill('fixture-password');await page.locator('.login-form button').click();
  await page.getByRole('heading',{name:'从你的第一块田开始。',exact:true}).waitFor();
  check('Empty account shows first-field registration without opening hidden panels',await page.getByRole('textbox',{name:'地块名称',exact:true}).isVisible());
  await page.getByRole('textbox',{name:'地块名称',exact:true}).fill('南边的田');await page.getByRole('textbox',{name:'土壤类型',exact:true}).fill('壤土');await page.getByRole('button',{name:'保存地块',exact:true}).click();
  await page.getByRole('button',{name:'记农事',exact:true}).waitFor();
  check('New field opens its own profile',page.url().includes('plot=71')&&plots.length===1);
  await page.getByRole('textbox',{name:'地块名称',exact:true}).fill('南边番茄田');await page.getByRole('button',{name:'保存地块更正',exact:true}).click();
  await page.getByRole('button',{name:'选择田块：南边番茄田',exact:true}).waitFor();check('Profile edits update the field selector',plots[0].plotCode==='南边番茄田');
  await page.getByRole('button',{name:'记农事',exact:true}).click();await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).fill('今天观察叶片，还未施肥');
  await page.getByRole('button',{name:'历史记录',exact:true}).click();await page.getByRole('button',{name:'记农事',exact:true}).click();
  check('Changing tabs preserves an unfinished farm note',(await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).inputValue()).includes('还未施肥'));
  await page.getByRole('button',{name:'保存农事记录',exact:true}).click();await page.getByText('已保存。下一次分析会读取这条记录，旧分析不会自动改写。',{exact:true}).waitFor();
  await page.getByRole('button',{name:'历史记录',exact:true}).click();check('History is expanded and readable immediately',(await page.locator('.notebook-history').innerText()).includes(saved.description));
  await page.getByRole('button',{name:'田块资料',exact:true}).click();fs.mkdirSync(output,{recursive:true});await page.screenshot({path:path.join(output,'my-fields-desktop.png'),fullPage:true});
  await page.setViewportSize({width:390,height:844});check('Fields remain within mobile viewport',await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  check('My fields shortcut is visible on mobile',await page.locator('.fields-shortcut').isVisible());
  await page.getByRole('button',{name:'记农事',exact:true}).click();check('Mobile record form needs no hidden sidebar',await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).isVisible());await page.screenshot({path:path.join(output,'my-fields-mobile.png'),fullPage:true});
  await page.goto(base+'#/fields?plot=999&tab=record');await page.getByRole('alert').filter({hasText:'找不到这块田'}).waitFor();check('Unowned plot URL cannot open a farm-record form',await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).count()===0);
  await page.goto(base);await page.getByRole('button',{name:'选择南边番茄田',exact:true}).click();
  check('Real 3D field exposes a profile edit shortcut',(await page.getByRole('link',{name:'编辑田块',exact:true}).getAttribute('href')).includes('plot=71'));
  await page.getByRole('link',{name:'记一笔农事',exact:true}).click();await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).waitFor();
  check('3D record shortcut keeps the selected real plot',page.url().includes('plot=71')&&page.url().includes('tab=record'));
  check('No browser runtime errors',errors.length===0);fs.writeFileSync(path.join(output,'my-fields-checks.json'),JSON.stringify({fixtureOnly:true,checks,errors},null,2));
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
