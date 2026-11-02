const captureEnabled = process.env.CAPTURE_UI === "1";
async function capture(page, options) {
  if (captureEnabled) await page.screenshot(options);
}
const { chromium } = require("playwright");
const assert = require("node:assert/strict"),
  fs = require("node:fs"),
  path = require("node:path");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5184/ai/";
const output = path.resolve(__dirname, "../../../../doc/ui-review");
(async () => {
  const browser = await chromium.launch({
    channel:
      process.env.PLAYWRIGHT_CHANNEL ||
      (process.platform === "win32" ? "msedge" : undefined),
    headless: true,
  });
  try {
    const page = await browser.newPage({
        viewport: { width: 1440, height: 1050 },
        reducedMotion: "reduce",
      }),
      errors = [],
      checks = [];
    page.setDefaultTimeout(15000);
    page.on("pageerror", (e) => errors.push(e.message));
    const check = (name, value = true) => {
      assert.ok(value, name);
      checks.push(name);
      console.log("PASS", name);
    };
    const ok = (data) => ({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ code: 200, farmData: data }),
    });
    let signedIn = false,
      records = [],
      saved;
    const plots = [];
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(
        signedIn
          ? ok({ farmerId: 7, farmerName: "田块入口测试" })
          : { status: 401, body: '{"code":401}' },
      ),
    );
    await page.route("**/wxapi/farmer/login", (r) => {
      signedIn = true;
      return r.fulfill(ok({ farmerId: 7, farmerName: "田块入口测试" }));
    });
    await page.route("**/wxapi/plot/my/7", (r) => r.fulfill(ok(plots)));
    await page.route("**/web/crop/all", (r) =>
      r.fulfill(ok([{ cropId: 4, cropName: "番茄" }])),
    );
    await page.route("**/wxapi/warn/my/7", (r) => r.fulfill(ok([])));
    await page.route("**/wxapi/sim/trend/**", (r) => r.fulfill(ok([])));
    await page.route("**/web/ai/runs**", (r) => r.fulfill(ok([])));
    await page.route("**/web/ai/fields**", (r) => {
      const url = new URL(r.request().url()),
        body =
          r.request().method() === "POST" ? r.request().postDataJSON() : null;
      if (url.pathname.endsWith("/conditions")) return r.fulfill(ok(null));
      if (url.pathname.endsWith("/records")) {
        if (body) {
          saved = body;
          records.unshift({
            ...body,
            recordId: records.length + 1,
            operator: "农户自报#7",
            recordTime: new Date().toISOString(),
          });
          return r.fulfill(ok(null));
        }
        return r.fulfill(ok(records));
      }
      if (body) {
        if (/\/fields\/\d+$/.test(url.pathname)) {
          Object.assign(plots[0], {
            plotCode: body.name,
            soilType: body.soil,
            plotArea: body.area,
            cropId: body.cropId,
          });
          return r.fulfill(ok(null));
        }
        const plotId = 71 + plots.length;
        plots.push({
          plotId,
          plotCode: body.name,
          soilType: body.soil,
          plotArea: body.area,
          cropId: body.cropId,
          plotStatus: body.cropId ? 1 : 0,
        });
        return r.fulfill(ok(plotId));
      }
      return r.fulfill(ok(null));
    });
    await page.goto(base);
    await page
      .getByRole("textbox", { name: "手机号", exact: true })
      .fill("13800000000");
    await page
      .getByRole("textbox", { name: "密码", exact: true })
      .fill("fixture-password");
    await page.locator(".login-form button").click();
    await page
      .getByRole("heading", { name: "添加第一块田", exact: true })
      .waitFor();
    check(
      "Empty account shows first-field registration without opening hidden panels",
      await page
        .getByRole("textbox", { name: "地块名称", exact: true })
        .isVisible(),
    );
    await page
      .getByRole("textbox", { name: "地块名称", exact: true })
      .fill("南边的田");
    await page
      .getByRole("textbox", { name: "土壤类型", exact: true })
      .fill("壤土");
    await page.getByRole("button", { name: "保存地块", exact: true }).click();
    await page
      .getByRole("button", { name: "选择南边的田", exact: true })
      .waitFor();
    check(
      "First registration opens the new field in 3D",
      page.url().includes("plot=71") && plots.length === 1,
    );
    await page
      .getByRole("button", { name: "选择南边的田", exact: true })
      .click();
    await page.getByRole("link", { name: "编辑田块", exact: true }).click();
    await page.getByRole("button", { name: "记农事", exact: true }).waitFor();
    await page
      .getByRole("textbox", { name: "地块名称", exact: true })
      .fill("南边番茄田");
    await page
      .getByRole("button", { name: "保存地块更正", exact: true })
      .click();
    await page
      .getByRole("button", { name: "选择田块：南边番茄田", exact: true })
      .waitFor();
    check(
      "Profile edits update the field selector",
      plots[0].plotCode === "南边番茄田",
    );
    await page.getByRole("button", { name: "记农事", exact: true }).click();
    await page
      .getByRole("textbox", { name: "实际发生的情况", exact: true })
      .fill("今天观察叶片，还未施肥");
    await page.getByRole("button", { name: "历史记录", exact: true }).click();
    await page.getByRole("button", { name: "记农事", exact: true }).click();
    check(
      "Changing tabs preserves an unfinished farm note",
      (
        await page
          .getByRole("textbox", { name: "实际发生的情况", exact: true })
          .inputValue()
      ).includes("还未施肥"),
    );
    await page
      .getByRole("button", { name: "保存农事记录", exact: true })
      .click();
    await page.getByText("农事记录已保存", { exact: true }).waitFor();
    await page.getByRole("button", { name: "历史记录", exact: true }).click();
    check(
      "History is expanded and readable immediately",
      (await page.locator(".notebook-history").innerText()).includes(
        saved.description,
      ),
    );
    await page.getByRole("button", { name: "田块资料", exact: true }).click();
    captureEnabled && fs.mkdirSync(output, { recursive: true });
    await capture(page, {
      path: path.join(output, "my-fields-desktop.png"),
      fullPage: true,
    });
    await page.setViewportSize({ width: 390, height: 844 });
    check(
      "Fields remain within mobile viewport",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    check(
      "My fields shortcut is visible on mobile",
      await page.locator(".fields-shortcut").isVisible(),
    );
    await page.getByRole("button", { name: "记农事", exact: true }).click();
    check(
      "Mobile record form needs no hidden sidebar",
      await page
        .getByRole("textbox", { name: "实际发生的情况", exact: true })
        .isVisible(),
    );
    await capture(page, {
      path: path.join(output, "my-fields-mobile.png"),
      fullPage: true,
    });
    await page.goto(base + "#/fields?plot=999&tab=record");
    await page.getByRole("alert").filter({ hasText: "找不到这块田" }).waitFor();
    check(
      "Unowned plot URL cannot open a farm-record form",
      (await page
        .getByRole("textbox", { name: "实际发生的情况", exact: true })
        .count()) === 0,
    );
    await page.goto(base);
    await page
      .getByRole("button", { name: "选择南边番茄田", exact: true })
      .click();
    check(
      "Real 3D field exposes a profile edit shortcut",
      (
        await page
          .getByRole("link", { name: "编辑田块", exact: true })
          .getAttribute("href")
      ).includes("plot=71"),
    );
    await page.getByRole("link", { name: "记一笔农事", exact: true }).click();
    await page
      .getByRole("textbox", { name: "实际发生的情况", exact: true })
      .waitFor();
    check(
      "3D record shortcut keeps the selected real plot",
      page.url().includes("plot=71") && page.url().includes("tab=record"),
    );
    await page.setViewportSize({ width: 1440, height: 1050 });
    await page
      .locator(".main-nav")
      .getByRole("link", { name: "我的农田", exact: true })
      .click();
    await page.locator(".three-stage canvas").waitFor();
    await page
      .locator(".three-stage canvas")
      .evaluate((el) => (el.dataset.retained = "camera-check"));
    await page.getByRole("button", { name: "问助手 ↗", exact: true }).click();
    await page.getByRole("heading", { name: /^农事助手/ }).waitFor();
    check(
      "Asking from the field carries its identity",
      page.url().includes("plot=71"),
    );
    await page.getByRole("link", { name: "返回农田 · 南边番茄田" }).click();
    await page.locator(".three-stage canvas").waitFor();
    check(
      "Returning to the farm preserves the same 3D scene",
      (await page
        .locator(".three-stage canvas")
        .getAttribute("data-retained")) === "camera-check",
    );
    await page.route("**/web/ai/runs/run-flow", (r) =>
      r.fulfill(
        ok({
          id: "run-flow",
          plotId: 71,
          plotCode: "南边番茄田",
          cropName: "番茄",
          status: "care_saved",
          question: "叶片异常",
          answer: "请观察叶背",
          steps: [],
          evidence: [],
          hasImage: false,
          degraded: false,
          createdAt: Date.now(),
          updatedAt: Date.now(),
          modelCalls: 1,
          toolCalls: 1,
          plan: {
            title: "观察清单",
            purpose: "observation",
            hypotheses: [],
            missingInfo: [],
            actions: ["观察叶背"],
            evidenceIds: [],
            revision: 1,
          },
        }),
      ),
    );
    await page.goto(base + "#/fields?plot=71&tab=record&run=run-flow&action=0");
    await page.locator(".linked-advice").waitFor();
    check(
      "Advice entry is bound to the selected action",
      (await page.locator(".linked-advice").innerText()).includes("观察叶背"),
    );
    await page
      .getByRole("textbox", { name: "实际发生的情况", exact: true })
      .fill("已查看叶背，尚未用药");
    await page
      .getByRole("button", { name: "保存农事记录", exact: true })
      .click();
    await page
      .getByRole("button", { name: "请助手复查", exact: true })
      .waitFor();
    check(
      "Actual feedback retains its original task and action",
      saved.sourceRunId === "run-flow" &&
        saved.actionIndex === 0 &&
        saved.description.includes("尚未用药"),
    );
    await page.getByRole("button", { name: "请助手复查", exact: true }).click();
    await page.locator(".conversation textarea").waitFor();
    await page.waitForFunction(() =>
      document
        .querySelector(".conversation textarea")
        ?.value.includes("读取最新农事记录"),
    );
    check("Review waits for the farmer to send the latest feedback", true);
    check(
      "No browser runtime errors: " + errors.join(" | "),
      errors.length === 0,
    );
    if (captureEnabled)
      fs.writeFileSync(
        path.join(output, "my-fields-checks.json"),
        JSON.stringify({ fixtureOnly: true, checks, errors }, null, 2),
      );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
