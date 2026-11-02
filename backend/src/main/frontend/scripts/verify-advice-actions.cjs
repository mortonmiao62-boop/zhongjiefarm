// Explicit interface fixtures; no model calls, screenshots or generated reports.
const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5193/ai/";
const id = "a1234567-1234-1234-1234-123456789012",
  reviewId = "b1234567-1234-1234-1234-123456789012";
const run = {
  id,
  plotId: 1,
  cropId: 4,
  plotCode: "番茄测试田",
  cropName: "番茄",
  question: "查看番茄长势",
  mode: "diagnosis",
  status: "care_saved",
  createdAt: Date.now(),
  updatedAt: Date.now(),
  answer:
    "界面测试回答，不是农业诊断。 [FIELD]\n\n" +
    Array.from(
      { length: 12 },
      (_, i) => `第${i + 1}段完整分析内容，用于检查长回答折叠。`,
    ).join("\n\n") +
    "\n\n完整分析结束",
  steps: [],
  evidence: [
    {
      id: "FIELD",
      kind: "field",
      title: "田块测试资料",
      source: "接口样本",
      text: "{}",
      scope: "仅用于界面检查",
      collectedAt: Date.now(),
    },
  ],
  adviceBasis: {
    items: [
      {
        suggestion: "先核实根区",
        applicability: "conditional",
        reason: "需要现场确认",
        conflict: "",
        verify: "补充观察",
        evidenceIds: ["FIELD"],
      },
    ],
    missingConditions: [],
  },
  hasImage: false,
  modelCalls: 1,
  toolCalls: 1,
  actionRecords: [],
  reviewReminderAt: 0,
  plan: {
    title: "现场观察",
    revision: 1,
    remark: "",
    purpose: "observation",
    facts: [],
    hypotheses: [],
    missingInfo: [],
    prerequisites: ["先核实现场情况"],
    actions: ["查看根区实际情况", "观察叶背可见线索"],
    evidenceIds: [],
    whenToReview: "记录变化后再复查",
    seekHelpIf: "界面样本：出现需专业核实的情况请联系农技人员",
  },
};
const ok = (farmData) => ({
  contentType: "application/json",
  body: JSON.stringify({ code: 200, farmData }),
});
let checks = 0;
const check = (name, value) => {
  assert.ok(value, name);
  console.log("PASS", name);
  checks++;
};
(async () => {
  const browser = await chromium.launch({
    channel: process.platform === "win32" ? "msedge" : undefined,
    headless: true,
  });
  try {
    const page = await browser.newPage({
        viewport: { width: 1440, height: 1050 },
        reducedMotion: "reduce",
      }),
      errors = [];
    page.setDefaultTimeout(15000);
    page.on("pageerror", (e) => errors.push(e.message));
    let review,
      submitted,
      actionRequests = [],
      dropOnce = true;
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(ok({ farmerId: 7, farmerName: "界面测试" })),
    );
    await page.route("**/wxapi/plot/my/7", (r) =>
      r.fulfill(
        ok([
          {
            plotId: 1,
            plotCode: run.plotCode,
            cropId: 4,
            plotStatus: 1,
            plotArea: 2,
          },
        ]),
      ),
    );
    await page.route("**/web/crop/all", (r) =>
      r.fulfill(ok([{ cropId: 4, cropName: "番茄" }])),
    );
    await page.route("**/wxapi/warn/my/7", (r) => r.fulfill(ok([])));
    await page.route("**/wxapi/sim/trend/**", (r) => r.fulfill(ok([])));
    await page.route("**/web/ai/runs**", async (r) => {
      const path = new URL(r.request().url()).pathname,
        post = r.request().method() === "POST",
        body = post ? r.request().postDataJSON() : null;
      if (path.endsWith("/actions")) {
        actionRequests.push(body);
        if (
          !run.actionRecords.some((a) => a.submissionId === body.submissionId)
        )
          run.actionRecords.push({
            ...body,
            action: run.plan.actions[body.actionIndex],
            submittedAt: Date.now(),
          });
        if (dropOnce) {
          dropOnce = false;
          return r.abort("failed");
        }
        return r.fulfill(ok(run));
      }
      if (path.endsWith("/reminder")) {
        run.reviewReminderAt = body.dueAt;
        return r.fulfill(ok(run));
      }
      if (path === "/web/ai/runs" && post) {
        submitted = body;
        run.reviewReminderAt = 0;
        review = {
          ...run,
          id: reviewId,
          mode: "review",
          previousRunId: id,
          status: "review_ready",
          plan: undefined,
          actionRecords: [],
          answer: "根据新增记录进行的界面测试复核",
          feedback: {
            ...body.observation,
            submittedAt: Date.now(),
            checks: body.observation.checks.map((c, i) => ({
              ...c,
              action: run.plan.actions[i],
            })),
            photos: [],
            priorHypotheses: [],
          },
          review: {
            facts: ["新增了实际记录"],
            changes: ["继续核实"],
            missingInfo: [],
            nextActions: ["复查调整后的观察步骤"],
            escalation: [],
            hypotheses: [],
            evidenceIds: [],
            actionReviews: [],
            whenToReview: "下次补充观察后复查",
          },
        };
        return r.fulfill(ok(review));
      }
      if (path === "/web/ai/runs")
        return r.fulfill(ok(review ? [review, run] : [run]));
      return r.fulfill(ok(path.endsWith(reviewId) && review ? review : run));
    });
    await page.goto(base + "#/assistant?run=" + id + "&plot=1");
    await page.locator(".advice-actions").waitFor();
    check(
      "Today actions are shown beside the answer",
      (await page.locator(".advice-actions .action-step").count()) === 2,
    );
    check(
      "Action controls precede the full analysis",
      await page
        .locator(".advice-actions")
        .evaluate(
          (el) =>
            !!(
              el.compareDocumentPosition(
                document.querySelector(".answer-details"),
              ) & Node.DOCUMENT_POSITION_FOLLOWING
            ),
        ),
    );
    check(
      "Long analysis starts collapsed without deleting its final paragraph",
      await page
        .locator(".answer-details")
        .evaluate((el) => !el.open && el.textContent.includes("完整分析结束")),
    );
    check(
      "Tool and basis details start folded",
      (await page.locator(".tool-details").evaluate((el) => !el.open)) &&
        (await page.locator(".basis-details").evaluate((el) => !el.open)),
    );
    check(
      "Unverified applicability is visible on the collapsed entry",
      (await page.locator(".basis-details>summary").innerText()).includes(
        "待核实",
      ),
    );
    check(
      "Help signals remain visible outside the folded analysis",
      await page.locator(".priority-help").isVisible(),
    );
    await page.locator(".answer-details>summary").click();
    check(
      "Full analysis can be opened",
      await page.locator(".answer-details .md").isVisible(),
    );
    await page.locator('.answer-details a[data-evidence="FIELD"]').click();
    check(
      "Citations open the containing sources panel",
      (await page.locator(".evidence-list").evaluate((el) => el.open)) &&
        (await page
          .locator("#evidence-" + id + "-FIELD")
          .evaluate((el) => el.open)),
    );
    await page.locator(".evidence-list>summary").click();
    await page.locator(".answer-details>summary").click();
    await page
      .getByRole("button", { name: "记录已完成", exact: true })
      .first()
      .click();
    check(
      "Opening a record never marks an action complete",
      run.actionRecords.length === 0,
    );
    await page
      .getByRole("textbox", { name: "实际记录", exact: true })
      .fill("已查看根区，表面湿润，尚未测量");
    await page
      .getByRole("button", { name: "保存实际记录", exact: true })
      .click();
    await page.locator(".advice-actions .error-banner").waitFor();
    check(
      "Uncertain network result retains the record draft",
      (
        await page
          .getByRole("textbox", { name: "实际记录", exact: true })
          .inputValue()
      ).includes("已查看根区"),
    );
    await page
      .getByRole("button", { name: "保存实际记录", exact: true })
      .click();
    await page.locator(".action-receipt").first().waitFor();
    check(
      "Retry reuses the submission ID without duplicate records",
      actionRequests[0].submissionId === actionRequests[1].submissionId &&
        run.actionRecords.length === 1,
    );
    check(
      "The saved action is explicitly farmer-reported",
      (await page.locator(".action-receipt").first().innerText()).includes(
        "自报已完成",
      ),
    );
    check(
      "Recording stays in the assistant instead of changing pages",
      new URL(page.url()).hash.startsWith("#/assistant"),
    );
    await page.getByRole("button", { name: "记录已完成", exact: true }).click();
    await page
      .getByRole("combobox", { name: "实际执行情况", exact: true })
      .selectOption("not_done");
    await page
      .getByRole("textbox", { name: "实际记录", exact: true })
      .fill("今天还没检查叶背，尚未执行");
    await page
      .getByRole("button", { name: "保存实际记录", exact: true })
      .click();
    await page.waitForFunction(
      () => document.querySelectorAll(".action-receipt").length === 2,
    );
    check(
      "Not-done records remain distinct from completed actions",
      run.actionRecords[1].result === "not_done",
    );
    await page
      .getByRole("button", { name: "设置复查时间", exact: true })
      .click();
    const due = new Date(Date.now() + 86400000);
    await page
      .getByRole("textbox", { name: "复查时间", exact: true })
      .fill(
        new Date(due.getTime() - due.getTimezoneOffset() * 60000)
          .toISOString()
          .slice(0, 16),
      );
    await page.getByRole("button", { name: "保存提醒", exact: true }).click();
    await page.locator(".action-reminder").waitFor();
    check(
      "Review reminder is persisted explicitly",
      run.reviewReminderAt > Date.now(),
    );
    run.reviewReminderAt = Date.now() - 60000;
    await page.reload();
    await page.getByText("到了复查时间", { exact: false }).waitFor();
    check(
      "Returning after the chosen time shows a due reminder",
      await page.locator(".action-reminder.due").isVisible(),
    );
    await page.getByRole("button", { name: "开始复查", exact: true }).click();
    await page.locator(".inspection-form").waitFor();
    check(
      "Starting a review does not clear its reminder early",
      run.reviewReminderAt > 0,
    );
    check(
      "Saved actual records are brought into observation notes",
      (await page.locator(".inspection-form textarea").inputValue()).includes(
        "今天还没检查叶背",
      ),
    );
    check(
      "Completion is not converted into a fabricated inspection",
      [
        ...(await page
          .locator('.inspection-form select[aria-label="检查状态"]')
          .allTextContents()),
      ].length === 2 &&
        (await page
          .locator('.inspection-form select[aria-label="检查状态"]')
          .first()
          .inputValue()) === "未检查",
    );
    await page
      .getByRole("button", { name: "保存现场记录并让 Agent 复核", exact: true })
      .click();
    await page.waitForFunction(() =>
      document
        .querySelector(".advice-actions")
        ?.textContent.includes("复查调整后的观察步骤"),
    );
    check(
      "Review uses the same field and previous task",
      submitted.plotId === 1 &&
        submitted.previousRunId === id &&
        submitted.mode === "review",
    );
    check(
      "Saved observation clears the prior reminder",
      run.reviewReminderAt === 0,
    );
    check(
      "New review actions replace the previous step list",
      !(
        await page.locator(".advice-actions .action-step").innerText()
      ).includes("查看根区实际情况"),
    );
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByRole("button", { name: "记录已完成", exact: true }).click();
    check(
      "Inline record form fits a phone",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    run.plan = undefined;
    run.status = "needs_input";
    await page.goto(base + "#/assistant?run=" + id + "&plot=1");
    await page.reload();
    await page.locator(".run-card>.msg.assistant").waitFor();
    check(
      "A plain answer without actions stays expanded",
      (await page.locator(".answer-details").count()) === 0 &&
        (await page.locator(".run-card>.msg.assistant").isVisible()),
    );
    check("No browser runtime errors", errors.length === 0);
    console.log(`${checks} advice action checks passed.`);
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
