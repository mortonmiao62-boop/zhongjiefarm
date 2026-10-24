/* UI regression checks. All authenticated API responses below are explicit test fixtures. */
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");
const output = path.resolve(__dirname, "../../../../doc/ui-review");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5173/ai/";

(async () => {
  fs.mkdirSync(output, { recursive: true });
  const browser = await chromium.launch({ channel: process.env.PLAYWRIGHT_CHANNEL || (process.platform === 'win32' ? 'msedge' : undefined), headless: true });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1100 },
    reducedMotion: "reduce",
  });
  const page = await context.newPage();
  const errors = [];
  page.on("pageerror", (error) => errors.push(error.message));
  const check = (name, condition) => {
    assert.ok(condition, name);
    console.log("PASS", name);
  };
  const response = await page.goto(base);
  check("Preview responds successfully", response.ok());
  await page.getByRole("heading", { name: /今天，田里怎么样/ }).waitFor();
  await page.screenshot({
    path: path.join(output, "overview-desktop.png"),
    fullPage: true,
  });
  await page.getByRole("button", { name: "选择02 · 河畔小麦田" }).click();
  check(
    "Map selection updates detail panel",
    (await page.locator(".plot-summary h3").innerText()).includes("小麦"),
  );
  await page.getByRole("button", { name: "空气湿度", exact: true }).click();
  check(
    "Chart switches metric",
    (await page.getByRole("img", { name: /空气湿度趋势/ }).count()) === 1,
  );
  await page.getByRole("button", { name: "请助手看看这块田" }).click();
  await page.locator(".agent-toolbar h1").waitFor();
  check(
    "Plot context follows dashboard action",
    (await page.locator(".composer-context").innerText()).includes("小麦"),
  );
  check(
    "Question is prefilled",
    (
      await page.getByRole("textbox", { name: "向农事助手提问" }).inputValue()
    ).includes("环境变化"),
  );
  await page.getByRole("button", { name: /先看一段对话示例/ }).click();
  check(
    "Sample clearly labeled",
    (await page.locator(".sample-notice").innerText()).includes("未调用模型"),
  );
  await page.screenshot({
    path: path.join(output, "assistant-desktop.png"),
    fullPage: true,
  });
  await page.getByRole("link", { name: /作物诊室/ }).click();
  await page.getByRole("heading", { name: "从一片叶子，读懂生长。" }).waitFor();
  await page.screenshot({
    path: path.join(output, "diagnose-desktop.png"),
    fullPage: true,
  });
  await page
    .locator("input[type=file]")
    .setInputFiles({
      name: "invalid.txt",
      mimeType: "text/plain",
      buffer: Buffer.from("invalid"),
    });
  check(
    "Invalid file is rejected",
    (await page.locator(".upload .error").innerText()).includes("请选择"),
  );
  const png = await page.screenshot({
    clip: { x: 270, y: 80, width: 64, height: 64 },
  });
  await page
    .locator("input[type=file]")
    .setInputFiles({
      name: "test-photo.png",
      mimeType: "image/png",
      buffer: png,
    });
  await page.locator(".upload .preview").waitFor();
  check(
    "Photo uploads and compresses",
    (await page.locator(".upload .preview").getAttribute("src")).startsWith(
      "data:image/jpeg",
    ),
  );
  await page.getByRole("button", { name: /登录并分析照片/ }).click();
  check(
    "Guest action opens login dialog",
    await page.locator("dialog").evaluate((d) => d.open),
  );
  await page.keyboard.press("Escape");
  check(
    "Escape closes login",
    !(await page.locator("dialog").evaluate((d) => d.open)),
  );

  // Test the authenticated UI against known fixtures, without needing private credentials.
  const ok = (data) => ({
    status: 200,
    contentType: "application/json",
    body: JSON.stringify({ code: 200, farmData: data }),
  });
  await page.route("**/wxapi/farmer/login", (route) =>
    route.fulfill(
      ok({ farmerId: 7, farmerName: "界面测试", phone: "13800000000" }),
    ),
  );
  await page.route("**/wxapi/plot/my/7", (route) =>
    route.fulfill(
      ok([
        {
          plotId: 71,
          plotCode: "测试番茄田",
          cropId: 4,
          plotArea: 3,
          soilType: "壤土",
          plotStatus: 1,
        },
      ]),
    ),
  );
  await page.route("**/web/crop/all", (route) =>
    route.fulfill(ok([{ cropId: 4, cropName: "番茄" }])),
  );
  await page.route("**/wxapi/warn/my/7", (route) => route.fulfill(ok([])));
  await page.route("**/wxapi/sim/trend/71?days=1", (route) =>
    route.fulfill(
      ok([
        {
          simTime: "2026-10-14T08:00:00",
          temperature: 24,
          humidity: 60,
          lightVal: 1000,
          rainfall: 0,
        },
      ]),
    ),
  );
  await page.route("**/web/ai/diagnose", (route) =>
    route.fulfill(ok("测试识别结果：请补充叶背照片。")),
  );
  await page.getByRole("button", { name: /登录并分析照片/ }).click();
  await page
    .getByRole("textbox", { name: "手机号", exact: true })
    .fill("13800000000");
  await page
    .getByRole("textbox", { name: "密码", exact: true })
    .fill("test-password");
  await page.locator(".login-form button").click();
  await page
    .getByRole("button", { name: "分析这张照片", exact: true })
    .waitFor();
  check(
    "Uploaded photo survives login",
    (await page.locator(".upload .preview").count()) === 1,
  );
  await page.getByRole("button", { name: "分析这张照片", exact: true }).click();
  await page.getByText("测试识别结果：请补充叶背照片。").waitFor();
  check("Diagnosis displays API result", true);
  await page
    .getByRole("link", { name: /农事助手/ })
    .first()
    .click();
  let requestBody;
  await page.route("**/web/ai/agent", async (route) => {
    requestBody = route.request().postDataJSON();
    await route.fulfill(
      ok({
        answer:
          '测试回复：**地块已确认**。<img src=x onerror="window.__unsafe=1"><script>window.__unsafe=1</script>',
        steps: [
          { name: "get_plot_env", ok: true, summary: "读取完成", args: "{}" },
        ],
        degraded: false,
      }),
    );
  });
  await page.getByRole("textbox", { name: "向农事助手提问" }).fill("查看地块");
  await page.getByRole("button", { name: "发送消息", exact: true }).click();
  await page.getByText("地块已确认", { exact: false }).waitFor();
  check(
    "Agent receives selected plot context",
    requestBody.messages[0].content.includes("ID: 71"),
  );
  check(
    "Assistant Markdown rendered safely",
    (await page.locator(".md img,.md script").count()) === 0 &&
      !(await page.evaluate(() => window.__unsafe)),
  );
  check(
    "Tool invocation shown",
    (await page.locator(".tool-step").count()) === 1,
  );
  await page.unroute("**/web/ai/agent");
  await page.route("**/web/ai/agent", (route) =>
    route.fulfill({
      status: 503,
      contentType: "application/json",
      body: JSON.stringify({ code: 503, msg: "测试服务暂不可用" }),
    }),
  );
  await page
    .getByRole("textbox", { name: "向农事助手提问" })
    .fill("保留这个问题");
  await page.getByRole("button", { name: "发送消息", exact: true }).click();
  await page
    .getByRole("alert")
    .filter({ hasText: "测试服务暂不可用" })
    .waitFor();
  check(
    "Failed request preserves draft",
    (await page
      .getByRole("textbox", { name: "向农事助手提问" })
      .inputValue()) === "保留这个问题",
  );

  // Fresh guest context for responsive checks.
  const mobile = await browser.newPage({
    viewport: { width: 390, height: 844 },
    reducedMotion: "reduce",
  });
  mobile.on("pageerror", (error) => errors.push(error.message));
  await mobile.goto(base);
  await mobile.getByRole("heading", { name: /今天，田里怎么样/ }).waitFor();
  check(
    "Mobile has no horizontal overflow",
    await mobile.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  );
  await mobile.screenshot({
    path: path.join(output, "overview-mobile.png"),
    fullPage: true,
  });
  await mobile.getByRole("button", { name: "打开导航" }).click();
  await mobile.getByRole("link", { name: /农事助手/ }).click();
  await mobile.locator(".agent-toolbar h1").waitFor();
  check(
    "Mobile nav closes after navigation",
    !(await mobile.locator(".sidebar").getAttribute("class")).includes("open"),
  );
  check(
    "Mobile agent has no horizontal overflow",
    await mobile.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  );
  await mobile.screenshot({
    path: path.join(output, "assistant-mobile.png"),
    fullPage: true,
  });
  await mobile.setViewportSize({ width: 768, height: 1024 });
  await mobile.goto(base);
  await mobile.getByRole("heading", { name: /今天，田里怎么样/ }).waitFor();
  check(
    "Tablet has no horizontal overflow",
    await mobile.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  );
  check("No browser runtime errors", errors.length === 0);
  fs.writeFileSync(
    path.join(output, "checks.json"),
    JSON.stringify(
      {
        runtimeErrors: errors,
        authenticatedTests: "mock API fixtures only",
        viewports: [1440, 390, 768],
      },
      null,
      2,
    ),
  );
  console.log("Screenshots:", output);
  await browser.close();
})().catch((error) => {
  console.error(error);
  process.exit(1);
});
