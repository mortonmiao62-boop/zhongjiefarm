const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5199/ai/";
(async () => {
  const browser = await chromium.launch({
    channel: process.platform === "win32" ? "msedge" : undefined,
    headless: true,
  });
  try {
    const page = await browser.newPage({
        viewport: { width: 1440, height: 1000 },
        reducedMotion: "reduce",
      }),
      errors = [];
    page.on("pageerror", (e) => errors.push(e.message));
    const ok = (data) => ({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ code: 200, farmData: data }),
    });
    const check = (name, value) => {
      assert.ok(value, name);
      console.log("PASS", name);
    };
    const plots = [
      { plotId: 1, plotCode: "小麦田", cropId: 1, plotArea: 2, plotStatus: 1 },
      { plotId: 2, plotCode: "空地", cropId: null, plotArea: 2, plotStatus: 0 },
    ];
    const records = [
      {
        recordId: 1,
        stage: "浇水记录",
        description: "已经浇水",
        cropId: 1,
        recordTime: new Date().toISOString(),
        operator: "农户自报#7",
      },
      {
        recordId: 2,
        stage: "记录更正",
        description: "更正记录 #1（原记录保留）：实际尚未浇水",
        cropId: 1,
        recordTime: new Date().toISOString(),
        operator: "农户自报#7",
      },
    ];
    const id = "b1234567-1234-1234-1234-123456789012";
    const run = {
      id,
      mode: "planting",
      status: "planting_saved",
      plotId: 2,
      plotCode: "空地",
      cropId: null,
      cropName: "未登记作物",
      question: "比较种植",
      answer: "条件性比较",
      createdAt: Date.now(),
      updatedAt: Date.now(),
      steps: [],
      evidence: [],
      plantingConditions: {
        region: "山东",
        season: "春季",
        area: 2,
        soil: "壤土",
        irrigation: "水源稳定",
        previousCrop: "小麦",
        goal: "粮食种植",
      },
      planting: {
        revision: 1,
        selectedCropId: 3,
        savedAt: Date.now(),
        note: "已保存的计划",
        candidates: [
          {
            cropId: 3,
            cropName: "玉米",
            reason: "待核实适种条件",
            conditions: ["水源稳定"],
            risks: ["当地品种需核实"],
            evidenceIds: [],
          },
        ],
        missingInfo: [],
      },
    };
    let startCalls = 0,
      recordBody;
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(ok({ farmerId: 7, farmerName: "流程测试" })),
    );
    await page.route("**/wxapi/plot/my/7", (r) => r.fulfill(ok(plots)));
    await page.route("**/web/crop/all", (r) =>
      r.fulfill(
        ok([
          { cropId: 1, cropName: "小麦" },
          { cropId: 3, cropName: "玉米" },
        ]),
      ),
    );
    await page.route("**/wxapi/warn/my/7", (r) => r.fulfill(ok([])));
    await page.route("**/wxapi/sim/trend/**", (r) =>
      r.fulfill(
        ok(
          [0, 1, 2].map((n) => ({
            simTime: new Date(Date.now() - (2 - n) * 3600000).toISOString(),
            temperature: 20 + n,
            humidity: 60 + n,
            lightVal: null,
            rainfall: null,
            dataSource: "simulated",
            sourceInfo: '{"temperature":"simulated","humidity":"simulated"}',
          })),
        ),
      ),
    );
    await page.route("**/web/ai/fields/**", (r) => {
      const url = new URL(r.request().url());
      if (url.pathname.endsWith("/finish")) {
        const body = r.request().postDataJSON();
        assert.equal(body.confirmed, true);
        plots[1].cropId = null;
        plots[1].plotStatus = 0;
        return r.fulfill(ok(null));
      }
      if (url.pathname.endsWith("/conditions")) return r.fulfill(ok(null));
      if (
        url.pathname.endsWith("/records") &&
        r.request().method() === "POST"
      ) {
        recordBody = r.request().postDataJSON();
        return r.fulfill(ok(null));
      }
      return r.fulfill(ok(records));
    });
    await page.route("**/web/ai/runs**", (r) => {
      const url = new URL(r.request().url());
      if (url.pathname.endsWith("/planting/start")) {
        startCalls++;
        if (startCalls === 1)
          return r.fulfill({
            status: 503,
            contentType: "application/json",
            body: '{"code":503,"msg":"测试暂不可用"}',
          });
        run.planting.startedAt = r.request().postDataJSON().occurredAt;
        plots[1].cropId = 3;
        plots[1].plotStatus = 1;
        return r.fulfill(ok(run));
      }
      return r.fulfill(ok(url.pathname.endsWith("/runs") ? [run] : run));
    });
    await page.goto(base + "#/data");
    await page.locator(".data-metrics article").first().waitFor();
    await page.locator('.brand-logo').evaluate(img=>img.decode());
    check('Sidebar loads the real brand logo',await page.locator('.brand-logo').evaluate(img=>img.naturalWidth>0&&getComputedStyle(img).filter.includes('invert(1)')));
    check(
      "Four data metrics are rendered",
      (await page.locator(".data-metrics article").count()) === 4,
    );
    const gap = await page.evaluate(
      () =>
        document.querySelector(".main-nav").getBoundingClientRect().top -
        document.querySelector(".brand").getBoundingClientRect().bottom,
    );
    check(
      "Workspace uses the shared forest primary and warm neutral canvas",
      await page.locator(".workspace").evaluate((el) => {
        const s = getComputedStyle(el);
        return (
          s.getPropertyValue("--accent").trim() === "#285647" &&
          s.getPropertyValue("--canvas").trim() === "#f6f4ef"
        );
      }),
    );
    check(
      "Navigation follows the brand without the old empty block",
      gap <= 36,
    );
    await page
      .locator(".data-trends")
      .getByRole("button", { name: "光照", exact: true })
      .click();
    check(
      "Missing light data is not plotted as zero",
      await page.locator(".data-trends .quiet-empty").isVisible(),
    );
    await page.setViewportSize({ width: 390, height: 844 });
    check(
      "Data page fits a phone",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.goto(base + "#/fields?plot=1&tab=history");
    await page.locator(".notebook-history").waitFor();
    check(
      "Corrected record shows effective content",
      (await page
        .locator(".notebook-event")
        .filter({ hasText: "已更正：实际尚未浇水" })
        .count()) === 1,
    );
    await page.getByRole("button", { name: "记农事", exact: true }).click();
    const yesterday = new Date(Date.now() - 86400000),
      local = new Date(
        yesterday.getTime() - yesterday.getTimezoneOffset() * 60000,
      )
        .toISOString()
        .slice(0, 16);
    await page.getByLabel("实际发生时间", { exact: true }).fill(local);
    await page
      .getByRole("textbox", { name: "实际发生的情况", exact: true })
      .fill("昨天观察，尚未施肥");
    await page
      .getByRole("button", { name: "保存农事记录", exact: true })
      .click();
    await page
      .getByRole("button", { name: "结合记录问助手", exact: true })
      .waitFor();
    check(
      "Backdated note submits actual occurrence time",
      recordBody.occurredAt === new Date(local).getTime(),
    );
    await page
      .getByRole("button", { name: "结合记录问助手", exact: true })
      .click();
    await page.locator(".conversation textarea").waitFor();
    check(
      "Record enters assistant with the same plot and an editable question",
      page.url().includes("plot=1") &&
        (await page.locator(".conversation textarea").inputValue()).includes(
          "刚填写的农事记录",
        ),
    );
    await page.setViewportSize({ width: 1440, height: 1000 });
    await page.goto(base + "#/assistant?mode=planting&target=2&run=" + id);
    await page.locator(".planting-start").waitFor();
    check(
      "Saving a plan does not start planting",
      plots[1].plotStatus === 0 && startCalls === 0,
    );
    await page.locator(".planting-start > summary").click();
    await page
      .getByLabel("实际播种日期", { exact: true })
      .fill(
        new Date().toLocaleDateString("sv-SE", { timeZone: "Asia/Shanghai" }),
      );
    await page
      .getByRole("button", { name: "确认已播种 玉米", exact: true })
      .click();
    await page.getByRole("alert").filter({ hasText: "测试暂不可用" }).waitFor();
    check(
      "Failed start preserves the chosen date",
      (await page.getByLabel("实际播种日期", { exact: true }).inputValue())
        .length > 0 && plots[1].plotStatus === 0,
    );
    await page
      .getByRole("button", { name: "确认已播种 玉米", exact: true })
      .click();
    await page.locator(".planting-start").waitFor({ state: "hidden" });
    check(
      "Explicit start updates the real field only after success",
      plots[1].cropId === 3 &&
        plots[1].plotStatus === 1 &&
        run.planting.startedAt > 0,
    );
    await page
      .getByRole("button", { name: "查看已播种田块 ↗", exact: true })
      .click();
    await page.locator(".three-stage canvas").waitFor();
    check(
      "Started plan opens the real field instead of a stale idle-land preview",
      page.url().includes("plot=2") && !page.url().includes("previewRun"),
    );
    await page.goto(base + "#/fields?plot=2&tab=profile");
    await page.locator(".cycle-controls > summary").click();
    await page.getByLabel("结束说明", { exact: true }).fill("本茬已收获并清理");
    await page
      .getByRole("button", { name: "确认已结束，恢复休耕", exact: true })
      .click();
    await page.locator(".cycle-controls").waitFor({ state: "hidden" });
    check(
      "Finishing a cycle restores fallow state without deleting journal",
      plots[1].cropId === null &&
        plots[1].plotStatus === 0 &&
        records.length === 2,
    );
    await page.route("**/web/ai/runs/due-reminders", (r) =>
      r.fulfill(
        ok([
          {
            id: "c1234567-1234-1234-1234-123456789012",
            plotId: 1,
            plotCode: "小麦田",
            dueAt: Date.now() - 1000,
          },
        ]),
      ),
    );
    await page.goto(base);
    await page.locator(".due-reminder").waitFor();
    check(
      "Home exposes due in-site reviews with their original task",
      (await page.locator(".due-reminder").innerText()).includes(
        "站内复查已到期",
      ) &&
        (await page.locator(".due-reminder").getAttribute("href")).includes(
          "c1234567",
        ),
    );
    check("No runtime errors", errors.length === 0);
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
