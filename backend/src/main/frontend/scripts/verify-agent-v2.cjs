/* Explicit API fixtures: checks interaction contracts, not model/agronomy quality. */
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");
const assert = require("node:assert/strict"),
  fs = require("node:fs"),
  path = require("node:path");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5180/ai/";
const output = path.resolve(__dirname, "../../../../doc/ui-review");
fs.mkdirSync(output, { recursive: true });
(async () => {
  const browser = await chromium.launch({
    channel: process.env.PLAYWRIGHT_CHANNEL || (process.platform === 'win32' ? 'msedge' : undefined),
    headless: true,
    args: ["--use-angle=swiftshader", "--enable-unsafe-swiftshader"],
  });
  try {
    const page = await browser.newPage({
        viewport: { width: 1440, height: 1100 },
        reducedMotion: "reduce",
      }),
      checks = [],
      errors = [];
    const check = (name, condition = true) => {
      assert.ok(condition, name);
      checks.push(name);
      console.log("PASS", name);
    };
    page.on("pageerror", (e) => errors.push(e.message));
    const ok = (data) => ({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ code: 200, farmData: data }),
    });
    let task,
      previous,
      sent,
      sequence = 0,
      polls = 0,
      eventAttempts = 0,
      confirmations = 0;
    const fields = [
      {
        plotId: 71,
        plotCode: "休耕评测田",
        cropId: null,
        plotArea: 2.4,
        soilType: "壤土",
        plotStatus: 0,
      },
      {
        plotId: 72,
        plotCode: "已有番茄田",
        cropId: 4,
        plotArea: 3,
        plotStatus: 1,
      },
    ];
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(ok({ farmerId: 7, farmerName: "V2交互评测" })),
    );
    await page.route("**/wxapi/plot/my/7", (r) => r.fulfill(ok(fields)));
    await page.route("**/web/crop/all", (r) =>
      r.fulfill(
        ok([
          { cropId: 4, cropName: "番茄" },
          { cropId: 5, cropName: "小麦" },
        ]),
      ),
    );
    await page.route("**/wxapi/warn/my/7", (r) => r.fulfill(ok([])));
    await page.route("**/wxapi/sim/trend/**", (r) => r.fulfill(ok([])));
    const candidates = [
      {
        cropId: 4,
        cropName: "番茄",
        reason: "根据补充的水源条件作初步比较。[CATALOG]",
        conditions: ["先核实当地品种", "有稳定水源"],
        risks: ["管理投入较高"],
        evidenceIds: ["CONDITIONS", "CATALOG"],
      },
      {
        cropId: 5,
        cropName: "小麦",
        reason: "候选比较不代表收益保证。",
        conditions: ["核实播种季节"],
        risks: ["缺少小麦专题文献"],
        evidenceIds: ["CONDITIONS", "CATALOG"],
      },
    ];
    await page.route("**/web/ai/runs**", async (r) => {
      const req = r.request(),
        u = new URL(req.url());
      if (u.pathname.endsWith("/events")) {
        eventAttempts++;
        return r.fulfill({ status: 503, body: "fixture stream interrupted" });
      }
      if (u.pathname.endsWith("/runs") && req.method() === "GET")
        return r.fulfill(
          ok(task ? [task, ...(previous ? [previous] : [])] : []),
        );
      if (u.pathname.endsWith("/runs") && req.method() === "POST") {
        sent = req.postDataJSON();
        previous = task;
        polls = 0;
        sequence++;
        task = {
          id: `b0000000-1234-1234-1234-${String(sequence).padStart(12, "0")}`,
          previousRunId: sent.previousRunId,
          mode: sent.mode || "diagnosis",
          plotId: sent.plotId,
          plotCode: sent.plotId === null ? "示意预留地" : "已有番茄田",
          cropName: "番茄",
          question: sent.question,
          status: "running",
          createdAt: Date.now(),
          updatedAt: Date.now(),
          plantingConditions: sent.plantingConditions,
          answer: "",
          steps: [],
          evidence: [],
          followUps: [],
          changes: sent.answers ? ["水源：未知 → 有稳定水源"] : [],
          modelCalls: 1,
          toolCalls: 1,
        };
        return r.fulfill(ok(task));
      }
      if (u.pathname.endsWith("/confirm")) {
        confirmations++;
        return r.fulfill(ok(task));
      }
      if (task && task.status === "running" && ++polls >= 2) {
        task.status = sent.answers ? "planting_review" : "needs_input";
        task.answer = sent.answers
          ? "根据[CATALOG]形成条件性候选，仍需现场核实。"
          : "请补充水源情况。";
        task.evidence = [
          {
            id: "CATALOG",
            kind: "catalog",
            title: "作物目录",
            source: "显式测试资料",
            text: "候选目录，仅用于界面测试",
            scope: "不是当地适种性证明",
            collectedAt: Date.now(),
          },
        ];
        if (sent.answers)
          task.planting = {
            revision: 1,
            candidates,
            missingInfo: ["当地品种尚未确认"],
          };
        else
          task.followUps = [
            {
              id: "water",
              field: "irrigation",
              question: "是否有稳定的灌溉水源？",
              reason: "水源条件会影响候选前提。",
              options: ["有稳定水源", "无稳定水源"],
            },
          ];
      }
      return r.fulfill(ok(task));
    });
    await page.goto(base + "#/assistant?mode=planting&target=virtual");
    const fill = async () => {
      for (const [label, value] of [
        ["地区（市 / 县）", "山东寿光"],
        ["计划种植时间与设施", "2027年春季，露地"],
        ["土壤情况", "壤土"],
        ["灌溉条件", "未知"],
        ["上一茬作物", "小麦"],
        ["种植目标", "家庭采摘"],
      ])
        await page.getByLabel(label, { exact: true }).fill(value);
    };
    await fill();
    await page
      .getByRole("button", { name: "让 Agent 比较候选作物", exact: true })
      .click();
    await page.locator(".follow-up-card").waitFor();
    check(
      "Structured missing-information card is shown",
      (await page
        .getByText("水源条件会影响候选前提。", { exact: true })
        .count()) === 1,
    );
    check(
      "Follow-up cannot submit empty answers",
      await page
        .getByRole("button", { name: "补充并重新分析", exact: true })
        .isDisabled(),
    );
    check("SSE interruption falls back to task polling", eventAttempts > 0);
    await page.getByRole("button", { name: "有稳定水源", exact: true }).click();
    check(
      "Quick option is editable",
      (await page
        .getByLabel("是否有稳定的灌溉水源？", { exact: true })
        .inputValue()) === "有稳定水源",
    );
    await page.screenshot({
      path: path.join(output, "agent-v2-follow-up.png"),
      fullPage: true,
    });
    const oldId = task.id;
    await page
      .getByRole("button", { name: "补充并重新分析", exact: true })
      .click();
    await page.locator(".crop-candidate").first().waitFor();
    check(
      "Answers create a new linked run and update matching condition",
      sent.previousRunId === oldId &&
        sent.answers.water === "有稳定水源" &&
        sent.plantingConditions.irrigation === "有稳定水源" &&
        task.id !== oldId,
    );
    check(
      "Previous record is preserved",
      previous.id === oldId && previous.status === "needs_input",
    );
    check(
      "Revision changes are explicit",
      (await page.locator(".revision-changes").innerText()).includes("水源"),
    );
    await page.locator(".msg.assistant .citation-link").click();
    check(
      "Answer citation opens exact source",
      await page
        .locator(".evidence-list details")
        .first()
        .evaluate((e) => e.open),
    );
    await page
      .locator(".crop-candidate")
      .first()
      .getByRole("button", { name: "在 3D 农场预览 ↗", exact: true })
      .click();
    await page.locator(".planting-comparison").waitFor();
    check(
      "Comparison shows same task conditions",
      (await page.locator(".planting-comparison").innerText()).includes(
        "山东寿光",
      ),
    );
    await page
      .getByRole("group", { name: "切换规划候选" })
      .getByRole("button", { name: "小麦", exact: true })
      .click();
    await page.waitForFunction(() =>
      document
        .querySelector(".agent-preview-notice")
        ?.textContent.includes("小麦"),
    );
    check(
      "Switching candidate updates validated 3D preview on same task",
      new URL(page.url()).hash.includes(`previewRun=${task.id}`),
    );
    check(
      "Existing planted field remains unchanged",
      (
        await page
          .locator(".field-chip")
          .filter({ hasText: "已有番茄田" })
          .innerText()
      ).includes("番茄"),
    );
    check("Comparison does not save or execute anything", confirmations === 0);
    await page.setViewportSize({ width: 390, height: 844 });
    await page.waitForTimeout(200);
    check(
      "Comparison remains within mobile viewport",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.screenshot({
      path: path.join(output, "agent-v2-comparison-mobile.png"),
      fullPage: true,
    });
    await page
      .getByRole("link", { name: "调整条件重新比较 ↗", exact: true })
      .click();
    await page.getByRole("heading", { name: /先了解土地/ }).waitFor();
    check(
      "Refine entry reopens bound conditions",
      (await page.getByLabel("灌溉条件", { exact: true }).inputValue()) ===
        "有稳定水源",
    );
    check("No runtime errors", errors.length === 0);
    fs.writeFileSync(
      path.join(output, "agent-v2-checks.json"),
      JSON.stringify({ fixtureOnly: true, checks, errors }, null, 2),
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
