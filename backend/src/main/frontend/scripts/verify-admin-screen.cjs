const { chromium } = require("playwright");
const assert = require("node:assert/strict"),
  fs = require("node:fs"),
  path = require("node:path");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5192/ai/";
const now = Date.now();
const reading = {
  simTime: new Date(now - 60000).toISOString(),
  temperature: 22,
  humidity: 64,
  lightVal: null,
  rainfall: null,
  dataSource: "weather_api",
  sourceInfo: JSON.stringify({
    timeVerified: true,
    temperature: "weather_api",
    humidity: "weather_api",
  }),
};
const fixture = {
  updatedAt: now,
  stats: {
    plots: 8,
    area: 16,
    planted: 6,
    fallow: 2,
    farmers: 3,
    pendingOrders: 2,
  },
  fields: Array.from({ length: 8 }, (_, i) => ({
    id: i + 1,
    name: ["番茄示例田", "小麦示例田", "玉米示例田"][i % 3] + " " + (i + 1),
    area: 2,
    status: i < 6 ? 1 : 0,
    cropId: (i % 3) + 1,
    cropName: ["番茄", "冬小麦", "夏玉米"][i % 3],
    soil: "壤土",
    assigned: true,
    environment:
      i === 0
        ? reading
        : i === 1
          ? { ...reading, dataSource: "simulated" }
          : null,
  })),
  fieldsLimited: false,
  crops: [
    { name: "番茄", plots: 2, area: 4 },
    { name: "冬小麦", plots: 2, area: 4 },
    { name: "夏玉米", plots: 2, area: 4 },
  ],
  alerts: [
    {
      id: 1,
      plotId: 8,
      plotName: "玉米示例田 8",
      kind: "气温偏高（参考）",
      value: 35,
      grade: 1,
      time: reading.simTime,
    },
    {
      id: 2,
      plotId: 999,
      plotName: "范围外田块",
      kind: "范围外提醒（参考）",
      value: 35,
      grade: 1,
      time: reading.simTime,
    },
  ],
  alertsLimited: false,
  trend: Array.from({ length: 24 }, (_, i) => ({
    time: new Date(now - (23 - i) * 3600000).toISOString(),
    temperature: i === 10 ? null : 20 + Math.sin(i * 0.4) * 4,
    humidity: i === 10 ? null : 60 + Math.sin(i * 0.4) * 12,
  })),
  trendSource: "weather_api",
  records: Array.from({ length: 4 }, (_, i) => ({
    id: i + 1,
    stage: ["浇水记录", "长势观察", "追肥记录", "日常巡田"][i],
    plotName: "番茄示例田",
    time: new Date(now - i * 3600000).toISOString(),
  })),
  orders: [],
  agent: { available: true, total: 18, running: 1, needsInput: 2, failed: 0 },
};
const output = path.resolve(__dirname, "../../../../target/ui-admin-screen");
const captureEnabled=process.env.CAPTURE_UI==='1';
if(captureEnabled)fs.mkdirSync(output, { recursive: true });
async function capture(page,options){if(captureEnabled)await page.screenshot(options);}
let checks = 0;
function check(name, value) {
  assert.ok(value, name);
  console.log("PASS", name);
  checks++;
}
const ok = (data) => ({
  status: 200,
  contentType: "application/json",
  body: JSON.stringify({ code: 200, farmData: data }),
});
(async () => {
  const browser = await chromium.launch({
    channel: process.platform === "win32" ? "msedge" : undefined,
    headless: true,
  });
  try {
    const page = await browser.newPage({
        viewport: { width: 1920, height: 1080 },
        reducedMotion: "reduce",
      }),
      errors = [];
    page.setDefaultTimeout(15000);
    page.on("pageerror", (e) => errors.push(e.message));
    let mode = "ok",
      farmerCalls = 0;
    let history = {
        state: "waiting",
        version: 0,
        entries: [],
        limited: false,
        legacyNote: null,
        legacyTime: null,
      },
      conflict = false;
    const detailFor = (id) => ({
      plotId: id,
      growthStage: id === 1 ? "开花期" : null,
      conditionsUpdatedAt: now,
      records:
        id === 1
          ? [
              {
                id: 1,
                stage: "浇水",
                description: "农户填写的实际记录",
                time: reading.simTime,
              },
            ]
          : [],
      latestAgent:
        id === 1
          ? {
              question: "番茄长势",
              answer: "界面测试建议，不代表真实农学诊断。",
              status: "completed",
              updatedAt: now,
              partial: false,
            }
          : null,
    });
    await page.route("**/web/admin/fields/*", (r) =>
      r.fulfill(
        ok(
          detailFor(
            Number(new URL(r.request().url()).pathname.split("/").pop()),
          ),
        ),
      ),
    );
    await page.route("**/web/admin/alerts/*/followups", async (r) => {
      if (r.request().method() === "POST") {
        const body = r.request().postDataJSON();
        if (conflict || body.expectedVersion !== history.version) {
          await r.fulfill({
            contentType: "application/json",
            body: JSON.stringify({
              code: 409,
              msg: "其他管理员已更新，请刷新跟进记录后再提交",
            }),
          });
          return;
        }
        history = {
          ...history,
          state: body.state,
          version: history.version + 1,
          entries: [
            {
              id: history.version + 1,
              state: body.state,
              note: body.note,
              operator: "界面测试管理员",
              time: Date.now(),
            },
            ...history.entries,
          ],
        };
        fixture.alerts[0].state = history.state;
      }
      await r.fulfill(ok(history));
    });
    function snapshot(url) {
      const params = new URL(url).searchParams,
        crop = params.get("crop") || "all",
        q = params.get("q") || "";
      const names = { tomato: ["番茄"], wheat: ["冬小麦"], corn: ["夏玉米"] };
      const fields = fixture.fields.filter(
        (f) =>
          (crop === "all" ||
            (crop === "fallow"
              ? f.status === 0
              : f.status === 1 && names[crop]?.includes(f.cropName))) &&
          f.name.includes(q),
      );
      const crops = Object.values(
        fields
          .filter((f) => f.status === 1)
          .reduce((all, f) => {
            all[f.cropName] ||= { name: f.cropName, plots: 0, area: 0 };
            all[f.cropName].plots++;
            all[f.cropName].area += f.area;
            return all;
          }, {}),
      );
      return {
        ...fixture,
        scope: { crop, query: q },
        fields,
        crops,
        stats: {
          ...fixture.stats,
          plots: fields.length,
          area: fields.reduce((n, f) => n + f.area, 0),
          planted: fields.filter((f) => f.status === 1).length,
          fallow: fields.filter((f) => f.status === 0).length,
        },
        alerts:
          crop === "all" && !q
            ? fixture.alerts
            : fixture.alerts.filter((a) =>
                fields.some((f) => f.id === a.plotId),
              ),
        trend: fields.length ? fixture.trend : [],
      };
    }
    await page.route("**/wxapi/**", (r) => {
      farmerCalls++;
      return r.abort();
    });
    await page.route("**/web/admin/screen*", (r) =>
      r.fulfill(
        mode === "ok"
          ? ok(snapshot(r.request().url()))
          : { status: 503, contentType: "application/json", body: "{}" },
      ),
    );
    await page.goto(base + "admin-screen.html");
    await page.locator('.screen-brand-logo').evaluate(img=>img.decode());
    check('Administrator header loads the brand logo',await page.locator('.screen-brand-logo').evaluate(img=>img.naturalWidth>0));
    await page.locator(".detail-panel h3").waitFor();
    await page.locator(".admin-stage").waitFor();
    check(
      "Field detail displays farmer-reported growth stage",
      (await page.locator(".admin-stage").innerText()).includes("开花期"),
    );
    await page.locator(".admin-detail-section summary").first().click();
    check(
      "Recent farming record opens beside the 3D view",
      (await page.locator(".admin-field-context").innerText()).includes(
        "实际记录",
      ),
    );
    await page.locator(".admin-detail-section summary").nth(1).click();
    check(
      "Current field Agent advice is available",
      (await page.locator(".detail-advice-text").innerText()).includes(
        "界面测试建议",
      ),
    );
    await page.locator(".admin-detail-section summary").first().click();
    await page.locator(".admin-detail-section summary").nth(1).click();
    await page.waitForFunction(()=>document.querySelector('.detail-panel')?.scrollTop===0);
    check('Collapsing details restores the field summary',await page.locator('.detail-panel h3').isVisible());
    check('Collapsed record and advice controls remain visible in the sidebar',await page.locator('.detail-panel').evaluate(panel=>{const bottom=panel.getBoundingClientRect().bottom;return [...panel.querySelectorAll('.admin-detail-section summary')].every(el=>el.getBoundingClientRect().bottom<=bottom)}));
    await page.locator(".scene-loading").count();
    await page.waitForFunction(
      () =>
        document.querySelector(".screen-world-stage canvas") ||
        document.querySelector(".screen-flat"),
    );
    await capture(page,{
      path: path.join(output, "desktop.png"),
      fullPage: true,
    });
    check(
      "Desktop large screen fits viewport",
      await page.evaluate(
        () =>
          document.documentElement.scrollWidth <= innerWidth &&
          document.documentElement.scrollHeight <= innerHeight + 1,
      ),
    );
    check(
      "Dashboard uses administrator API without farmer session requests",
      farmerCalls === 0,
    );
    for (const viewport of [{ width: 1440, height: 800 }, { width: 1920, height: 1080 }]) {
      await page.setViewportSize(viewport);
      check(`Field details stay above recent activity at ${viewport.width}`, await page.evaluate(() => {
        const detail = document.querySelector('.detail-panel').getBoundingClientRect();
        const activity = document.querySelector('.activity-panel').getBoundingClientRect();
        return detail.bottom <= activity.top && detail.height > 0;
      }));
    }
    await page.getByRole('button', { name: '环境', exact: true }).click();
    check('Environment layer can be enabled', await page.getByRole('button', { name: '环境', exact: true }).getAttribute('aria-pressed') === 'true');
    await page.getByRole('button', { name: '全景', exact: true }).click();
    check('Overview clears environment layer', await page.getByRole('button', { name: '环境', exact: true }).getAttribute('aria-pressed') === 'false');
    check(
      "Verified regional weather is labelled",
      (await page.locator(".environment-origin").innerText()).includes(
        "区域天气接口",
      ),
    );
    check(
      "Chart leaves a gap for missing observation",
      (await page.locator(".trend-chart polyline").count()) === 2,
    );
    await page.getByRole("button", { name: "湿度 %", exact: true }).click();
    check(
      "Trend metric switches to humidity",
      await page
        .getByRole("img", { name: "近24小时空气湿度参考趋势" })
        .isVisible(),
    );
    await page.getByRole("button", { name: "田块列表", exact: true }).click();
    await page.locator(".screen-flat button").nth(1).click();
    check(
      "Selected field details update in place",
      (await page.locator(".detail-panel h3").innerText()).includes("小麦"),
    );
    check(
      "Simulated field is explicitly labelled",
      (await page.locator(".environment-origin").innerText()).includes(
        "演示模拟",
      ),
    );
    await page.locator(".alert-jump").first().click();
    check(
      "Alert selects field on another page",
      (await page.locator(".scene-panel>footer").innerText()).includes(
        "2 / 2",
      ) &&
        (await page.locator(".detail-panel header span").innerText()) === "#8",
    );
    check(
      "Missing measurements show dash instead of zero",
      (await page.locator(".detail-panel dd").first().innerText()).includes(
        "—",
      ),
    );
    await page.locator(".alert-jump").nth(1).click();
    check(
      "Unloaded alert target does not produce negative page",
      (await page.locator(".screen-notice").innerText()).includes(
        "已载入范围",
      ) &&
        (await page.locator(".scene-panel>footer").innerText()).includes(
          "2 / 2",
        ),
    );
    await page
      .locator(".screen-notice")
      .getByRole("button", { name: "关闭" })
      .click();
    await page.getByRole("button", { name: "管理功能", exact: true }).click();
    check(
      "Legacy management functions remain reachable",
      (await page.locator("dialog[open] nav a").count()) === 6 &&
        (await page.locator('dialog a[href="/admin/plots"]').count()) === 1,
    );
    await page.keyboard.press("Escape");
    check(
      "Management dialog supports Escape",
      (await page.locator("dialog[open]").count()) === 0,
    );
    mode = "fail";
    await page.getByRole("button", { name: "刷新数据", exact: true }).click();
    await page.getByRole("status").waitFor();
    check(
      "Failed refresh retains previous stats",
      (await page.locator(".screen-notice").innerText()).includes(
        "保留上次结果",
      ) &&
        (
          await page.locator(".screen-kpis article").first().innerText()
        ).includes("8"),
    );
    mode = "ok";
    await page
      .locator(".screen-notice")
      .getByRole("button", { name: "重试", exact: true })
      .click();
    await page.locator(".screen-notice").waitFor({ state: "hidden" });
    await page
      .getByRole("combobox", { name: "筛选作物" })
      .selectOption("wheat");
    await page.waitForFunction(() =>
      document.querySelector(".scope-caption")?.textContent.includes("小麦"),
    );
    check(
      "Crop filter keeps the full scene and focuses the matching field",
      (await page.locator(".screen-flat button").count()) === 6 &&
        (await page.locator('.detail-panel header span').innerText()) === '#2' &&
        (
          await page.locator(".screen-kpis strong").first().innerText()
        ).startsWith("2"),
    );
    check(
      "Crop chart uses the same filtered scope",
      (await page.locator(".crop-legend li").count()) === 1 &&
        (await page.locator(".crop-legend").innerText()).includes("冬小麦"),
    );
    await page.getByRole("textbox", { name: "搜索田块" }).fill("不存在");
    await page.getByRole("button", { name: "搜索", exact: true }).click();
    await page.getByText("当前范围没有匹配田块", { exact: false }).waitFor();
    check(
      "Empty filter retains the full scene while reporting no matches",
      (await page.locator(".detail-panel h3").count()) === 1 &&
        (await page.locator('.screen-flat button').count()) === 6 &&
        (
          await page.locator(".screen-kpis strong").first().innerText()
        ).startsWith("0"),
    );
    await page.getByRole("button", { name: "清除", exact: true }).click();
    await page.locator(".screen-flat button").nth(5).waitFor();
    await page.locator(".alert-follow").first().click();
    await page.locator(".followup-state").getByText("当前：待核实").waitFor();
    await page
      .getByRole("textbox", { name: "实际跟进备注" })
      .fill("已联系农户核实情况");
    await page.getByRole("button", { name: "保存跟进", exact: true }).click();
    await page.locator(".followup-history li").first().waitFor();
    check(
      "Contact action persists note and administrator in history",
      (await page.locator(".followup-history li").first().innerText()).includes(
        "界面测试管理员",
      ) && history.state === "contacted",
    );
    conflict = true;
    await page
      .getByRole("textbox", { name: "实际跟进备注" })
      .fill("冲突时保留我的备注");
    await page.getByRole("button", { name: "保存跟进", exact: true }).click();
    await page.locator(".followup-error").waitFor();
    check(
      "Concurrent update does not discard the draft",
      (await page
        .getByRole("textbox", { name: "实际跟进备注" })
        .inputValue()) === "冲突时保留我的备注",
    );
    conflict = false;
    await page
      .getByRole("button", { name: "刷新跟进记录", exact: true })
      .click();
    await page.locator(".followup-error").waitFor({ state: "hidden" });
    await page
      .getByRole("combobox", { name: "跟进状态" })
      .selectOption("resolved");
    await page.getByRole("button", { name: "保存跟进", exact: true }).click();
    await page.waitForFunction(
      () => document.querySelectorAll(".followup-history li").length === 2,
    );
    check(
      "Completion preserves prior contact entry",
      history.state === "resolved" && history.entries.length === 2,
    );
    await capture(page,{
      path: path.join(output, "followup.png"),
      fullPage: true,
    });
    await page.getByRole("button", { name: "关闭跟进", exact: true }).click();
    await page
      .getByRole("combobox", { name: "提醒处理状态" })
      .selectOption("processed");
    check(
      "Completed reminders remain accessible in their filter",
      (await page.locator(".alert-jump").count()) === 1,
    );
    await page
      .getByRole("combobox", { name: "提醒处理状态" })
      .selectOption("active");
    await page.setViewportSize({ width: 1366, height: 768 });
    await capture(page,{
      path: path.join(output, "laptop.png"),
      fullPage: true,
    });
    check(
      "Laptop layout fits viewport",
      await page.evaluate(
        () =>
          document.documentElement.scrollWidth <= innerWidth &&
          document.documentElement.scrollHeight <= innerHeight + 1,
      ),
    );
    await page.setViewportSize({ width: 390, height: 844 });
    await capture(page,{
      path: path.join(output, "mobile.png"),
      fullPage: true,
    });
    check(
      "Small screen has no horizontal overflow",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.getByRole('combobox',{name:'提醒处理状态'}).selectOption('processed');
    await page.locator('.alert-follow').first().click();await page.locator('.followup-state').getByText('当前：天气提醒已解除').waitFor();
    check('Followup form also fits a phone screen',await page.locator('.admin-followup-dialog').evaluate(el=>el.scrollWidth<=el.clientWidth+1));
    await capture(page,{path:path.join(output,'followup-mobile.png'),fullPage:true});await page.keyboard.press('Escape');
    check("No browser runtime errors", errors.length === 0);
    const animated = await browser.newPage({
      viewport: { width: 1440, height: 900 },
      reducedMotion: "no-preference",
    });
    await animated.route("**/web/admin/fields/*", (r) =>
      r.fulfill(ok(detailFor(1))),
    );
    await animated.route("**/web/admin/screen", (r) => r.fulfill(ok(fixture)));
    await animated.goto(base + "admin-screen.html");
    const canvas = animated.locator(".screen-world-stage canvas");
    await canvas.waitFor();
    const before = await canvas.screenshot();
    await animated.waitForTimeout(700);
    check(
      "Administrator 3D starts with a moving orbit",
      !before.equals(await canvas.screenshot()) &&
        (await animated
          .getByRole("button", { name: "环绕", exact: true })
          .getAttribute("aria-pressed")) === "true",
    );
    await canvas.click({ position: { x: 15, y: 15 } });
    check(
      "Manual interaction takes over automatic orbit",
      (await animated
        .getByRole("button", { name: "环绕", exact: true })
        .getAttribute("aria-pressed")) === "false",
    );
    await animated.close();
    const unauthorized = await browser.newPage();
    await unauthorized.route("**/web/admin/screen", (r) =>
      r.fulfill({
        status: 401,
        contentType: "application/json",
        body: '{"code":401}',
      }),
    );
    await unauthorized.route("**/admin/login", (r) =>
      r.fulfill({
        contentType: "text/html",
        body: "<h1>Administrator login</h1>",
      }),
    );
    await unauthorized.goto(base + "admin-screen.html");
    await unauthorized.waitForURL("**/admin/login");
    check(
      "Expired administrator session returns to login",
      unauthorized.url().endsWith("/admin/login"),
    );
    await unauthorized.close();
    const failure = await browser.newPage();
    await failure.addInitScript(() => {
      const original = HTMLCanvasElement.prototype.getContext;
      HTMLCanvasElement.prototype.getContext = function (type, ...args) {
        return String(type).startsWith("webgl")
          ? null
          : original.call(this, type, ...args);
      };
    });
    await failure.route("**/web/admin/screen", (r) => r.fulfill(ok(fixture)));
    await failure.route("**/web/admin/fields/*", (r) => r.fulfill(ok(detailFor(1))));
    await failure.goto(base + "admin-screen.html");
    await failure.locator(".screen-flat button").first().waitFor();
    check(
      "WebGL failure keeps data and usable field list",
      (await failure.locator(".screen-flat button").count()) === 6,
    );
    await failure.close();
    const unavailable = await browser.newPage();
    await unavailable.route("**/web/admin/screen", (r) =>
      r.fulfill({ status: 503, contentType: "application/json", body: "{}" }),
    );
    await unavailable.goto(base + "admin-screen.html");
    await unavailable.locator(".screen-notice").waitFor();
    check(
      "First-load failure does not fabricate zero counts",
      (
        await unavailable.locator(".screen-kpis strong").first().innerText()
      ).includes("—"),
    );
    await unavailable.close();
    console.log(
      `${checks} admin dashboard checks passed.${captureEnabled?' Screenshots: '+output:''}`,
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
