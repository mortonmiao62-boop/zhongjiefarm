/* Browser integration fixtures, NOT a real-model evaluation. No real orders are created. */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const base = process.env.PREVIEW_URL || 'http://127.0.0.1:5173/ai/';
const output = path.resolve(__dirname, '../../../../doc/ui-review');
(async () => {
  const browser = await chromium.launch({ channel: process.env.PLAYWRIGHT_CHANNEL || (process.platform === 'win32' ? 'msedge' : undefined), headless: true });
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 1100 }, reducedMotion: 'reduce' });
    const errors = []; page.on('pageerror', e => errors.push(e.message));
    const ok = data => ({ status: 200, contentType: 'application/json', body: JSON.stringify({ code: 200, farmData: data }) });
    const checks = []; const check = (name, value = true) => { assert.ok(value, name); checks.push(name); console.log('PASS', name); };
    let signedIn = false, task = null, polls = 0, confirmationCount = 0, sent, confirmation, failStart = false;
    let recordSaved;
    const records = [];
    let fieldConditions=null;
    await page.route('**/web/ai/fields/71/conditions', route=>{
      if(route.request().method()==='POST') {
        fieldConditions={...route.request().postDataJSON(),updatedAt:Date.now()};
        records.unshift({recordId:records.length+1,stage:'地块条件更新',description:JSON.stringify(fieldConditions),recordTime:new Date().toISOString(),operator:'农户自报#7'});
      }
      return route.fulfill(ok(fieldConditions));
    });
    await page.route('**/web/ai/fields/71/records', route => {
      if (route.request().method() === 'POST') {
        recordSaved = route.request().postDataJSON();
        records.unshift({ ...recordSaved, recordId:records.length+1, recordTime:new Date().toISOString(), operator:'农户自报#7' });
        return route.fulfill(ok(null));
      }
      return route.fulfill(ok(records));
    });
    await page.route('**/wxapi/farmer/me', r => r.fulfill(signedIn ? ok({ farmerId: 7, farmerName: '测试农户' }) : { status: 401, contentType: 'application/json', body: '{"code":401,"msg":"请登录"}' }));
    await page.route('**/wxapi/farmer/login', r => { signedIn = true; return r.fulfill(ok({ farmerId: 7, farmerName: '测试农户' })); });
    await page.route('**/wxapi/plot/my/7', r => r.fulfill(ok([{ plotId: 71, plotCode: '测试番茄田', cropId: 4, plotArea: 3, soilType: '壤土', plotStatus: 1 }])));
    await page.route('**/web/crop/all', r => r.fulfill(ok([{ cropId: 4, cropName: '番茄' }])));
    await page.route('**/wxapi/warn/my/7', r => r.fulfill(ok([])));
    await page.route('**/wxapi/sim/trend/**', r => r.fulfill(ok([])));
    await page.route('**/web/ai/runs**', async route => {
      const req = route.request(), url = new URL(req.url());
      if (url.pathname.endsWith('/runs') && req.method() === 'GET') return route.fulfill(ok(task ? [task] : []));
      if (url.pathname.endsWith('/runs') && req.method() === 'POST') {
        if (failStart) return route.fulfill({ status: 503, contentType: 'application/json', body: '{"code":503,"msg":"测试：服务暂不可用"}' });
        sent = req.postDataJSON(); polls = 0;
        task = { id: '12345678-1234-1234-1234-123456789012', question: sent.question, plotId: 71, plotCode: '测试番茄田', cropName: '番茄', status: 'running', createdAt: Date.now(), updatedAt: Date.now(), hasImage: !!sent.imageBase64, modelCalls: 1, toolCalls: 1, answer: '', steps: [{ name: 'get_plot_context', label: '读取地块与农事记录', status: 'running', startedAt: Date.now(), finishedAt: 0 }], evidence: [], degraded: false };
        return route.fulfill(ok(task));
      }
      if (url.pathname.endsWith('/confirm')) {
        confirmationCount++; confirmation = req.postDataJSON();
        task.status = 'completed'; task.order = { orderId: 99, orderStatus: 0, serviceType: '田间巡查', remark: confirmation.remark }; task.plan.remark = confirmation.remark;
        return route.fulfill(ok(task));
      }
      if (url.pathname.endsWith('/care')) {
        confirmation = req.postDataJSON(); task.careSavedAt=Date.now(); task.careNote=confirmation.remark; task.status='care_saved';
        return route.fulfill(ok(task));
      }
      if (url.pathname.endsWith('/order')) { task.order.orderStatus = 2; task.order.dealRemark = '已完成现场观察，等待农户补充记录'; return route.fulfill(ok(task)); }
      if (url.pathname.endsWith('/cancel')) { task.status = 'cancelled'; return route.fulfill(ok(task)); }
      polls++;
      if (polls >= 2 && task.status === 'running') {
        task.status = 'awaiting_confirmation'; task.modelCalls = 3; task.toolCalls = 4;
        task.steps[0].status = 'success'; task.steps[0].finishedAt = Date.now(); task.steps[0].summary = '已读取地块';
        task.answer = '测试分析：**先核实土壤水分**。[FIELD] <img src=x onerror="window.__unsafe=1"><script>window.__unsafe=1</script>';
        task.evidence = [{ id: 'FIELD', kind: 'field', title: '地块记录', source: '测试数据库', text: '{"crop":"番茄"}', scope: '仅为界面测试数据', collectedAt: Date.now() }, { id: 'TOMATO-01', kind: 'knowledge', title: '番茄黄叶排查', source: '大学推广资料', text: '症状需要结合现场核实。', url: 'https://www.extension.umd.edu/resource/key-common-problems-tomatoes', scope: '中文摘要，不作为本地施药依据', collectedAt: Date.now() }];
        task.adviceBasis = { items: [{ suggestion:'记录根区湿润情况', applicability:'conditional', reason:'尚缺实际浇水和生育期信息，不能直接判断缺水', conflict:'未发现明确冲突，资料适用范围仍待核实', verify:'确认最近浇水时间和根区有无积水', evidenceIds:['TOMATO-01'] }], missingConditions:['生育期、最近浇水时间'] };
        task.photoQuality = { status:'usable', observation:'可观察叶片局部', retake:['补拍整株以核对分布'] };
        task.plan = { revision: 1, title: '番茄黄叶现场巡查', serviceType: '田间巡查', remark: '检查叶背和土壤水分', hypotheses: ['水分异常尚待核实'], missingInfo: ['近期浇水记录'], actions: ['拍摄叶背', '记录根区湿润情况'], evidenceIds: ['FIELD', 'TOMATO-01'] };
      }
      return route.fulfill(ok(task));
    });
    await page.goto(base); await page.getByRole('heading', { name: /今天，田里怎么样/ }).waitFor(); check('Overview remains available');
    await page.getByRole('link', { name: /作物诊室/ }).first().click();
    await page.locator('input[type=file]').setInputFiles({ name: 'bad.txt', mimeType: 'text/plain', buffer: Buffer.from('bad') });
    check('Reject invalid photo', (await page.locator('.upload .error').innerText()).includes('请选择'));
    const photo = await page.screenshot({ clip: { x: 300, y: 100, width: 80, height: 80 } });
    await page.locator('input[type=file]').setInputFiles({ name: 'test.png', mimeType: 'image/png', buffer: photo });
    await page.locator('.upload .preview').waitFor();
    await page.getByRole('button', { name: /带上照片/ }).click();
    await page.locator('.attached-photo img').waitFor(); check('Photo transfers to agent in memory');
    await page.getByRole('button', { name: '发送消息', exact: true }).click(); await page.locator('dialog[open]').waitFor(); check('Guest must log in');
    await page.getByRole('textbox', { name: '手机号', exact: true }).fill('13800000000');
    await page.getByRole('textbox', { name: '密码', exact: true }).fill('fixture-password');
    await page.locator('.login-form button').click(); await page.locator('dialog[open]').waitFor({ state: 'hidden' });
    await page.waitForFunction(() => document.querySelector('.composer-context')?.textContent.includes('测试番茄田'));
    check('Photo survives login', await page.locator('.attached-photo img').count() === 1);
    await page.getByRole('button',{name:'记农事',exact:true}).click();
    await page.getByRole('heading',{name:'我的田块',exact:true}).waitFor();
    check('Field records have a first-level page instead of a hidden sidebar',page.url().includes('/fields'));
    await page.getByRole('textbox', {name:'实际发生的情况',exact:true}).fill('今天上午浇水，傍晚下部叶片发黄');
    await page.getByRole('button', {name:'保存农事记录',exact:true}).click();
    await page.getByText('已保存。下一次分析会读取这条记录，旧分析不会自动改写。', {exact:true}).waitFor();
    check('Farmer can enter real field notes without creating a service order', recordSaved.description.includes('今天上午浇水') && confirmationCount === 0);
    await page.getByRole('button',{name:'历史记录',exact:true}).click();
    check('Saved farm notes can be read back', (await page.locator('.notebook-history').innerText()).includes('傍晚下部叶片发黄'));
    await page.getByRole('button',{name:'田块资料',exact:true}).click();
    await page.getByRole('textbox',{name:'所在地区',exact:true}).fill('山东省泰安市');
    await page.getByLabel('种植方式',{exact:true}).selectOption('露地');
    await page.getByRole('button',{name:'保存田块条件',exact:true}).click();
    await page.getByText('已保存为自报条件。下次分析会读取，旧分析不会自动改写。',{exact:true}).waitFor();
    check('Farmer conditions preserve unknown stage without inferring it', fieldConditions.region==='山东省泰安市' && fieldConditions.growingMethod==='露地' && fieldConditions.growthStage==='');
    await page.getByRole('button',{name:'历史记录',exact:true}).click();
    await page.getByLabel('筛选农事时间线',{exact:true}).selectOption('conditions');
    check('Conditions appear as readable history instead of raw JSON', (await page.locator('.notebook-history').innerText()).includes('地区：山东省泰安市') && !(await page.locator('.notebook-history .notebook-event').innerText()).includes('"region"'));
    await page.getByLabel('筛选农事时间线',{exact:true}).selectOption('actual');
    check('History separates condition updates from farmer observations', await page.locator('.notebook-history .notebook-event').count()===1);
    await page.locator('.main-nav a').filter({hasText:'农事助手'}).click();
    check('Assistant draft photo survives visiting field records',await page.locator('.attached-photo img').count()===1);
    await page.getByRole('button', { name: '发送消息', exact: true }).click();
    await page.getByRole('button', { name: '停止分析', exact: true }).waitFor(); check('Actual running state is shown');
    check('Only current question/context/photo sent', sent.plotId === 71 && sent.imageBase64.startsWith('data:image/jpeg') && !sent.messages);
    await page.getByRole('button', { name: '保存我的观察清单', exact: true }).waitFor(); check('Plan does not automatically request human service', confirmationCount === 0);
    check('Advice prerequisites remain visible', (await page.locator('.basis-panel').innerText()).includes('先核实适用条件') && (await page.locator('.basis-panel').innerText()).includes('生育期、最近浇水时间'));
    await page.locator('.basis-panel summary').click();
    check('Farmer can inspect source differences and verification steps', (await page.locator('.basis-panel').innerText()).includes('确认最近浇水时间'));
    check('Photo quality remains separate from diagnosis', (await page.locator('.photo-quality').innerText()).includes('不能单凭照片确诊'));
    await page.getByRole('button',{name:'记录这一步的实际情况',exact:true}).first().click();
    check('Advice opens a linked record without pretending it was performed', (await page.locator('.linked-advice').innerText()).includes('建议不会自动算作已完成') && await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).inputValue() === '');
    await page.getByRole('textbox',{name:'实际发生的情况',exact:true}).fill('按建议查看叶背，尚未发现明显虫体，还没有进行浇水施肥');
    await page.getByRole('button',{name:'保存农事记录',exact:true}).click();
    await page.getByRole('button',{name:'带着这条记录继续提问',exact:true}).waitFor();
    check('Record carries the source task and action index', recordSaved.sourceRunId === task.id && recordSaved.actionIndex === 0 && recordSaved.description.includes('尚未发现'));
    await page.getByRole('button',{name:'带着这条记录继续提问',exact:true}).click();
    await page.waitForFunction(() => document.querySelector('textarea[aria-label="向农事助手提问"]')?.value?.includes('最新农事记录'));
    check('Recorded observations return to the same task for a new question', page.url().includes(task.id) && (await page.getByRole('textbox',{name:'向农事助手提问'}).inputValue()).includes('下一步怎么做'));
    check('Sanitize model HTML', !(await page.evaluate(() => window.__unsafe)) && await page.locator('.run-card .bubble img').count() === 0);
    await page.getByText('番茄黄叶排查', { exact: false }).click(); check('Evidence opens source', (await page.getByRole('link', { name: /查看原始资料/ }).getAttribute('href')).startsWith('https://www.extension.umd.edu/'));
    fs.mkdirSync(output, { recursive: true }); await page.screenshot({ path: path.join(output, 'agent-v1-desktop.png'), fullPage: true });
    await page.getByRole('textbox', { name: /给自己留个提醒/ }).fill('请先查看叶背并记录土壤水分');
    check('Human assistance is secondary and closed by default', !(await page.getByRole('button',{name:'确认并创建巡查工单',exact:true}).isVisible()));
    await page.getByRole('button', { name: '保存我的观察清单', exact: true }).click(); await page.locator('.care-saved').waitFor();
    check('Self-use note and revision are saved without requesting service', confirmation.remark.includes('叶背') && confirmation.revision === 1 && confirmationCount === 0);
    check('Saved checklist cannot be submitted again', await page.getByRole('button', { name: '保存我的观察清单', exact: true }).count() === 0);
    await page.reload(); await page.locator('.run-history button').first().waitFor(); await page.locator('.run-history button').first().click(); await page.locator('.care-saved').waitFor(); check('Saved farmer checklist restores after reload');
    await page.setViewportSize({ width: 390, height: 844 }); await page.screenshot({ path: path.join(output, 'agent-v1-mobile.png'), fullPage: true });
    check('Mobile has no horizontal overflow', await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    check('Task history available on mobile', await page.locator('.run-history').isVisible());
    task.status = 'failed'; task.error = '测试：模型暂不可用';
    await page.reload(); await page.locator('.run-history button').first().click();
    await page.getByRole('button', { name:'恢复问题和输入，重新分析', exact:true }).click();
    check('Failed run restores the original question', await page.getByRole('textbox', {name:'向农事助手提问'}).inputValue() === task.question);
    check('Reloaded photo task explicitly requests reattachment', (await page.locator('.composer-area').innerText()).includes('请重新添加照片'));
    await page.getByRole('button', { name: '新对话', exact: true }).click(); failStart = true;
    await page.getByRole('textbox', { name: '向农事助手提问' }).fill('失败后保留的问题'); await page.getByRole('button', { name: '发送消息', exact: true }).click(); await page.getByRole('alert').filter({ hasText: '测试：服务暂不可用' }).waitFor();
    check('Failed submission keeps question', await page.getByRole('textbox', { name: '向农事助手提问' }).inputValue() === '失败后保留的问题');
    check('No browser runtime errors', errors.length === 0);
    fs.writeFileSync(path.join(output, 'agent-v1-results.json'), JSON.stringify({ fixtureOnly: true, checks }, null, 2));
    console.log(`${checks.length} browser checks passed`);
  } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
