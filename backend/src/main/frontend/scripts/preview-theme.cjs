const {chromium}=require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const path=require('node:path');
(async()=>{
 const browser=await chromium.launch({channel:'msedge',headless:true,args:['--enable-unsafe-swiftshader','--use-angle=swiftshader']});
 try{
  const page=await browser.newPage({viewport:{width:1440,height:1100},reducedMotion:'reduce'});
  await page.route('**/wxapi/farmer/me',r=>r.fulfill({status:401,contentType:'application/json',body:'{"code":401}'}));
  const errors=[];page.on('pageerror',e=>errors.push(e.message));
  for(const [route,name] of [['/','overview'],['/assistant','assistant'],['/diagnose','diagnose']]){
   await page.setViewportSize({width:1440,height:1100});
   await page.goto((process.env.PREVIEW_URL || 'http://127.0.0.1:5176/ai/')+'#'+route);
   await page.locator('.page-heading,.agent-toolbar').first().waitFor();
   if(name==='overview')await page.locator('.scene-fallback').waitFor({state:'hidden'});
   await page.waitForTimeout(300);
   await page.screenshot({path:path.resolve(__dirname,'../../../../doc/ui-review/site-theme-'+name+'.png'),fullPage:true});
   await page.setViewportSize({width:390,height:844});await page.waitForTimeout(400);
   await page.screenshot({path:path.resolve(__dirname,'../../../../doc/ui-review/site-theme-'+name+'-mobile.png'),fullPage:true});
   if(!await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth))throw Error(name+' horizontal overflow');
   console.log('PASS desktop/mobile '+name);
  }
  if(errors.length)throw Error(errors.join('\n'));
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
