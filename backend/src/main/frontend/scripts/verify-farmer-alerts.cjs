const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5193/ai/";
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
      viewport: { width: 1440, height: 1050 },
      reducedMotion: "reduce",
    });
    page.setDefaultTimeout(15000);
    const errors = [];
    page.on("pageerror", (e) => errors.push(e.message));
    const check = (name, value) => {
      assert.ok(value, name);
      console.log("PASS", name);
    };
    const plots = [
      { plotId: 9, plotCode: "展示休耕地", plotStatus: 0, cropId: null },
      { plotId: 1, plotCode: "小麦田", plotStatus: 1, cropId: 1 },
      { plotId: 2, plotCode: "玉米田", plotStatus: 1, cropId: 2 },
      { plotId: 4, plotCode: "番茄田", plotStatus: 1, cropId: 4 },
    ].map((p) => ({ ...p, plotArea: 2, soilType: "壤土" }));
    let processed = 0;
    const warnings = () => [
      {
        warnId: 1,
        plotId: 1,
        warnKind: "历史干旱记录",
        dealFlag: 0,
        environmentSource: "legacy_unknown",
        realVal: 0,
      },
      {
        warnId: 2,
        plotId: 2,
        warnKind: "气温偏高（参考）",
        dealFlag: processed,
        environmentSource: "weather_api",
        observedAt: new Date().toISOString(),
        realVal: 33,
        triggerVal: 32,
        dealTime: processed ? new Date().toISOString() : null,
        dealRemark: processed ? "已联系农户核实，建议傍晚复查" : null,
      },
    ];
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(ok({ farmerId: 7, farmerName: "测试农户" })),
    );
    await page.route("**/wxapi/plot/my/7", (r) => r.fulfill(ok(plots)));
    await page.route("**/web/crop/all", (r) =>
      r.fulfill(
        ok([
          { cropId: 1, cropName: "小麦" },
          { cropId: 2, cropName: "玉米" },
          { cropId: 4, cropName: "番茄" },
        ]),
      ),
    );
    await page.route("**/wxapi/warn/my/7", (r) => r.fulfill(ok(warnings())));
    const readings = [0, null, 6].map((rainfall, i) => ({
      weatherId: i + 1,
      simTime: new Date(Date.now() - (2 - i) * 3600000).toISOString(),
      temperature: 20 + i,
      humidity: 60 + i,
      rainfall,
      lightVal: null,
      dataSource: "weather_api",
    }));
    await page.route("**/wxapi/sim/trend/**", (r) => {
      const plotId = Number(
        new URL(r.request().url()).pathname.split("/").pop(),
      );
      return r.fulfill(
        ok(
          readings.map((row) => ({
            ...row,
            plotId,
            temperature: row.temperature + plotId,
          })),
        ),
      );
    });
    await page.route("**/web/ai/fields/*/weather", (r) => r.fulfill(ok(null)));
    await page.route("**/web/ai/runs**", (r) => r.fulfill(ok([])));
    await page.route("**/web/order/my/7", (r) =>
      r.fulfill(
        ok([
          {
            orderId: 1,
            plotId: 1,
            serviceType: "人工协助",
            orderStatus: 2,
            remark: "浇水后长势异常",
            dealRemark: "请补拍根区并记录明日变化",
          },
        ]),
      ),
    );
    await page.route("**/web/ai/fields/*/conditions", (r) => r.fulfill(ok({})));
    await page.route("**/web/ai/fields/*/records", (r) =>
      r.fulfill(
        ok([
          {
            recordId: 1,
            plotId: 1,
            cropId: 1,
            stage: "生长",
            description: "记录照片",
            recordTime: new Date().toISOString(),
            operator: "管理员",
            image: "/uploads/test.jpg",
          },
        ]),
      ),
    );
    await page.route("**/uploads/test.jpg", (r) =>
      r.fulfill({
        status: 200,
        contentType: "image/png",
        body: Buffer.from(
          "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aFEcAAAAASUVORK5CYII=",
          "base64",
        ),
      }),
    );
    await page.route("**/web/ai/runs/due-reminders", (r) =>
      r.fulfill(
        ok([
          {
            id: "review-1",
            plotId: 1,
            plotCode: "小麦田",
            dueAt: Date.now() - 60000,
          },
          {
            id: "review-2",
            plotId: 2,
            plotCode: "玉米田",
            dueAt: Date.now() - 60000,
          },
        ]),
      ),
    );
    await page.goto(base + "#/");
    await page.locator(".three-stage canvas").waitFor();
    check(
      "Sidebar counts all due reviews",
      (await page
        .locator(".main-nav a[href*=assistant] .nav-count")
        .innerText()) === "2",
    );
    await page.locator(".review-shortcut summary").click();
    check(
      "Every due review is directly reachable",
      (await page.locator(".review-shortcut a").count()) === 2,
    );
    check(
      "Farm opens without the idle field inspector",
      (await page.locator(".field-details").count()) === 0,
    );
    await page.getByRole("button", { name: "选择小麦田", exact: true }).click();
    await page.locator(".field-details").waitFor();
    check(
      "Selecting a field opens its details",
      await page.locator(".field-details").isVisible(),
    );
    if (process.env.CAPTURE_DIR)
      await page.screenshot({
        path: require("node:path").join(
          process.env.CAPTURE_DIR,
          "farm-polished.png",
        ),
      });
    await page.goto(base + "#/data");
    await page.locator(".warning-list li").first().waitFor();
    await page.waitForFunction(() =>
      document
        .querySelector(".data-metrics article strong")
        ?.textContent.includes("23"),
    );
    await page
      .getByRole("combobox", { name: "选择地块", exact: true })
      .selectOption("2");
    await page.waitForFunction(() =>
      document
        .querySelector(".data-metrics article strong")
        ?.textContent.includes("24"),
    );
    check(
      "Switching fields reads that fields own environment data",
      (
        await page.locator(".data-metrics article strong").first().innerText()
      ).includes("24"),
    );
    await page
      .getByRole("combobox", { name: "选择地块", exact: true })
      .selectOption("1");
    await page.waitForFunction(() =>
      document
        .querySelector(".data-metrics article strong")
        ?.textContent.includes("23"),
    );
    await page.getByRole("button", { name: "降雨", exact: true }).click();
    check(
      "Rain chart retains a missing interval instead of inventing a bar",
      (await page.locator(".rain-bar").count()) === 2,
    );
    check(
      "Zero rainfall starts at the baseline",
      (await page.locator(".rain-bar").first().getAttribute("height")) === "0",
    );
    if (process.env.CAPTURE_DIR)
      await page.screenshot({
        path: require("node:path").join(
          process.env.CAPTURE_DIR,
          "data-polished.png",
        ),
      });
    await page.getByRole("button", { name: "光照", exact: true }).click();
    check(
      "Missing measurements show an empty state",
      await page.getByText("暂无该指标记录", { exact: true }).isVisible(),
    );
    await page.getByRole("button", { name: "温度", exact: true }).click();
    check(
      "Warning records come before the collapsed observation table",
      await page.evaluate(() => {
        const warnings = document.querySelector(".warning-panel"),
          observations = document.querySelector(".observation-history");
        return (
          !observations.open &&
          !!(
            warnings.compareDocumentPosition(observations) &
            Node.DOCUMENT_POSITION_FOLLOWING
          )
        );
      }),
    );
    check(
      "Sidebar exposes weather reminders without covering the 3D farm",
      (await page.locator(".main-nav a[href*=data] .nav-count").innerText()) ===
        "1",
    );
    check(
      "Warnings from other fields are visible by default",
      await page
        .locator(".warning-panel")
        .innerText()
        .then((t) => t.includes("历史干旱记录") && t.includes("气温偏高")),
    );
    await page
      .getByRole("combobox", { name: "预警处理状态" })
      .selectOption("active");
    check(
      "Active warnings exclude unverified old records",
      (await page.locator(".warning-list li").count()) === 1,
    );
    processed = 1;
    await page
      .locator(".warning-controls")
      .getByRole("button", { name: "刷新", exact: true })
      .click();
    await page.getByText("已跟进 · 待复查", { exact: true }).waitFor();
    check(
      "Administrator follow-up does not clear the weather reminder",
      (await page.locator(".warning-list li").count()) === 1,
    );
    processed = 3;
    await page
      .locator(".warning-controls")
      .getByRole("button", { name: "刷新", exact: true })
      .click();
    await page.getByText("当前范围暂无记录", { exact: true }).waitFor();
    check(
      "Administrator processing clears the active warning",
      (await page.locator(".warning-list li").count()) === 0,
    );
    await page
      .getByRole("combobox", { name: "预警处理状态" })
      .selectOption("processed");
    check(
      "Processed warning retains the administrator note",
      (await page.locator(".warning-list").innerText()).includes(
        "已联系农户核实，建议傍晚复查",
      ),
    );
    await page
      .getByRole("combobox", { name: "预警田块范围" })
      .selectOption("selected");
    check(
      "Field scope filters out another field warning",
      (await page.locator(".warning-list li").count()) === 0,
    );
    await page.goto(base + "#/fields?plot=1&tab=history");
    await page.locator(".notebook-history").waitFor();
    const photo = page.locator(".photo-thumbnail img");
    await photo.waitFor();
    check(
      "Farming dates do not expose raw timezone suffixes",
      !(await page.locator(".notebook-event-heading").innerText()).includes(
        "+00:00",
      ),
    );
    check(
      "Farming record renders its photo",
      await photo.evaluate((img) => img.complete && img.naturalWidth > 0),
    );
    if (process.env.CAPTURE_DIR)
      await page.screenshot({
        path: require("node:path").join(
          process.env.CAPTURE_DIR,
          "records-polished.png",
        ),
      });
    await page.getByRole("button", { name: "放大农事照片" }).click();
    check(
      "Photo opens in an accessible full-size dialog",
      await page.getByRole("dialog", { name: "农事照片" }).isVisible(),
    );
    await page.keyboard.press("Escape");
    check(
      "Escape closes the photo viewer",
      !(await page.getByRole("dialog", { name: "农事照片" }).isVisible()),
    );
    await page.getByText("人工协助进度（1）", { exact: true }).click();
    check(
      "Farmer can read administrator assistance replies",
      await page
        .getByText("回复：请补拍根区并记录明日变化", { exact: true })
        .isVisible(),
    );
    await page.setViewportSize({ width: 390, height: 844 });
    check(
      "Record timeline fits mobile width",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    );
    await page.setViewportSize({ width: 1440, height: 1050 });
    await page.getByRole("link", { name: "我的农田", exact: true }).click();
    await page.locator(".three-stage canvas").waitFor();
    check(
      "Returning to the farm restores the full scene without an inspector",
      (await page.locator(".field-details").count()) === 0,
    );
    check("No browser errors", errors.length === 0);
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
