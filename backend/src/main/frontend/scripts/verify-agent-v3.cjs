/* UI contracts with explicit fixtures, not a crop diagnosis evaluation. */
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");
const fs = require("node:fs"),
  path = require("node:path"),
  assert = require("node:assert/strict");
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
    page.on("pageerror", (e) => { errors.push(e.message); console.error("Browser runtime error:", e.message); });
    const source = {
      id: "a1234567-1234-1234-1234-123456789012",
      plotId: 71,
      plotCode: "番茄观察田",
      cropName: "番茄",
      mode: "diagnosis",
      question: "番茄下部叶片黄化，请先检查根区。",
      status: "awaiting_confirmation",
      createdAt: Date.now() - 60000,
      updatedAt: Date.now(),
      answer: "存在根区水分相关假设，待现场核实[FIELD]。",
      steps: [],
      evidence: [
        {
          id: "FIELD",
          kind: "field",
          title: "地块登记",
          source: "界面测试",
          text: "{}",
          scope: "非真实农田数据",
          collectedAt: Date.now(),
        },
      ],
      plan: {
        title: "观察根区与叶片",
        revision: 1,
        serviceType: "田间巡查",
        remark: "只观察，不执行水肥操作",
        hypotheses: ["根区积水相关黄化"],
        missingInfo: ["根区状态未知"],
        actions: ["观察根区是否积水"],
        evidenceIds: ["FIELD"],
      },
      modelCalls: 1,
      toolCalls: 2,
    };
    const records = [source];
    let failOnce = true,
      submissions = [],
      confirmations = 0,
      polls = 0,
      last;
    const fixtureData = await page.evaluate(() => {
      const c = document.createElement("canvas");
      c.width = 320;
      c.height = 240;
      const x = c.getContext("2d");
      x.fillStyle = "#eff6ee";
      x.fillRect(0, 0, 320, 240);
      x.strokeStyle = "#4e8050";
      x.lineWidth = 7;
      x.beginPath();
      x.moveTo(160, 205);
      x.lineTo(160, 65);
      x.stroke();
      x.fillStyle = "#83ad63";
      for (const [px, py, angle] of [
        [126, 105, -0.5],
        [194, 135, 0.5],
        [128, 160, -0.5],
      ]) {
        x.beginPath();
        x.ellipse(px, py, 39, 17, angle, 0, Math.PI * 2);
        x.fill();
      }
      x.fillStyle = "#71816b";
      x.font = "13px sans-serif";
      x.fillText("UI TEST FIXTURE", 16, 24);
      return c.toDataURL("image/png");
    });
    const png = Buffer.from(fixtureData.split(",")[1], "base64");
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(ok({ farmerId: 7, farmerName: "现场反馈测试" })),
    );
    await page.route("**/wxapi/plot/my/7", (r) =>
      r.fulfill(
        ok([
          {
            plotId: 71,
            plotCode: "番茄观察田",
            cropId: 4,
            plotStatus: 1,
            plotArea: 2,
          },
          {
            plotId: 72,
            plotCode: "另一块地",
            cropId: 5,
            plotStatus: 1,
            plotArea: 3,
          },
        ]),
      ),
    );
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
    await page.route("**/web/ai/runs**", async (r) => {
      const req = r.request(),
        u = new URL(req.url());
      if (u.pathname.endsWith("/events"))
        return r.fulfill({ status: 503, body: "fixture polling fallback" });
      if (u.pathname.includes("/photos/"))
        return r.fulfill({ status: 200, contentType: "image/png", body: png });
      if (u.pathname.endsWith("/timeline")) {
        const plot = Number(u.pathname.split("/").at(-2));
        return r.fulfill(
          ok(
            records
              .filter((t) => t.plotId === plot)
              .slice()
              .reverse(),
          ),
        );
      }
      if (u.pathname.endsWith("/runs") && req.method() === "GET")
        return r.fulfill(ok(records.slice().reverse()));
      if (u.pathname.endsWith("/confirm")) {
        confirmations++;
        return r.fulfill(ok(source));
      }
      if (u.pathname.endsWith("/runs") && req.method() === "POST") {
        const data = req.postDataJSON();
        submissions.push(data);
        if (failOnce) {
          failOnce = false;
          return r.fulfill({
            status: 503,
            contentType: "application/json",
            body: '{"code":503,"msg":"测试：连接中断，请重试"}',
          });
        }
        assert.equal(data.mode, "review");
        assert.equal(data.plotId, 71);
        assert.ok(data.photos[0].base64.startsWith("data:image/jpeg;base64,"));
        const parent = records.find((t) => t.id === data.previousRunId);
        assert.ok(parent);
        polls = 0;
        last = {
          id: data.submissionId,
          previousRunId: parent.id,
          plotId: 71,
          plotCode: source.plotCode,
          cropName: "番茄",
          mode: "review",
          question: data.question,
          status: "running",
          createdAt: Date.now(),
          updatedAt: Date.now(),
          answer: "",
          steps: [],
          modelCalls: 1,
          toolCalls: 1,
          evidence: [],
          hasImage: true,
          feedback: {
            ...data.observation,
            submittedAt: Date.now(),
            checks: data.observation.checks.map((c) => ({
              action: "观察根区是否积水",
              result: c.result,
              note: c.note,
            })),
            priorHypotheses: ["根区积水相关黄化"],
            photos: data.photos.map((p, i) => ({
              id: `c1234567-1234-1234-1234-${String(records.length * 10 + i).padStart(12, "0")}`,
              angle: p.angle,
              capturedAt: p.capturedAt,
              receivedAt: Date.now(),
            })),
          },
        };
        records.push(last);
        return r.fulfill(ok(last));
      }
      const id = u.pathname.split("/").at(-1),
        task = records.find((t) => t.id === id);
      if (!task)
        return r.fulfill({
          status: 404,
          contentType: "application/json",
          body: '{"code":404,"msg":"任务不存在"}',
        });
      if (task.status === "running" && ++polls >= 2) {
        task.status = "review_ready";
        task.answer =
          "本轮自报积水线索[OBSERVATION]需要进一步核实，不表示问题已经解决。";
        task.evidence = [
          {
            id: "OBSERVATION",
            kind: "field",
            title: "本轮现场记录",
            source: "当前账号自报",
            text: JSON.stringify(task.feedback),
            scope: "未检查不代表正常",
            collectedAt: Date.now(),
          },
        ];
        task.review = {
          actionReviews:[{previousAction:'观察根区是否积水',observation:'已观察：可见积水，尚未测量',decision:'adjust',nextAction:'继续记录叶片和根区变化',reason:'新增积水自报，仍需核实',evidenceIds:['OBSERVATION']}],
          changes: ["新增积水自报，因此先核实排水，仍不能确定黄叶病因"],
          whenToReview: "记录下一次观察时的根区与叶片变化；若加重及时求助",
          facts: ["用户报告根区有积水，照片为测试图片"],
          hypotheses: [
            {
              hypothesis: "根区积水相关黄化",
              status: "uncertain",
              reason: "新增自报线索仍不足以确诊",
              evidenceIds: ["OBSERVATION"],
            },
          ],
          missingInfo: ["土壤水分尚未测量"],
          nextActions: ["继续记录叶片和根区变化"],
          escalation: ["持续加重请当地农技人员核实"],
          evidenceIds: ["OBSERVATION"],
        };
        task.feedback.photos.forEach(p=>{p.quality={status:'usable',observation:'测试图片局部可见，不是实际诊断',retake:[]};});
        task.photoComparisonNote='缺少同角度、时间先后明确且可用的照片，只分别观察，不判断前后改善或加重。';
      }
      return r.fulfill(ok(task));
    });
    await page.goto(base);
    await page.getByRole('button', { name: '选择番茄观察田', exact: true }).click();
    if (page.viewportSize().width < 900)
      await page.getByRole('button', { name: '展开详情 ↑', exact: true }).click();
    await page.locator(".plot-timeline").getByRole("link").first().waitFor();
    check(
      "Selected 3D plot exposes its own task timeline",
      (await page.locator(".plot-timeline").innerText()).includes(
        "番茄下部叶片黄化",
      ),
    );
    await page.locator(".plot-timeline").getByRole("link").first().click();
    await page
      .getByRole("button", { name: "记录现场情况 / 补拍照片", exact: true })
      .waitFor();
    check(
      "Timeline opens original diagnosis by task ID",
      page.url().includes(source.id),
    );
    await page
      .getByRole("button", { name: "记录现场情况 / 补拍照片", exact: true })
      .click();
    const form = page.locator(".inspection-form");
    await form.getByLabel("症状部位", { exact: true }).selectOption("下部老叶");
    await form.getByLabel("根区情况", { exact: true }).selectOption("有积水");
    await form.getByLabel("检查状态", { exact: true }).selectOption("已观察");
    await form
      .getByLabel("该项记录", { exact: true })
      .fill("可见积水，尚未测量含水量");
    await form
      .getByLabel("现场补充", { exact: true })
      .fill("第一轮现场记录，叶背未检查");
    await form
      .getByRole("button", { name: "添加补拍照片（0/3）", exact: true })
      .click();
    await form.getByLabel("照片角度", { exact: true }).selectOption("整株");
    await form.locator("input[type=file]").setInputFiles({
      name: "fixture.png",
      mimeType: "image/png",
      buffer: png,
    });
    await form.locator("img.preview").waitFor();
    await form
      .getByRole("button", { name: "保存现场记录并让 Agent 复核", exact: true })
      .click();
    await page.getByRole("alert").filter({ hasText: "连接中断" }).waitFor();
    check(
      "Failed submission keeps observations and compressed photo",
      (await form.getByLabel("现场补充", { exact: true }).inputValue()) ===
        "第一轮现场记录，叶背未检查" &&
        (await form.locator("img.preview").count()) === 1,
    );
    await form
      .getByRole("button", { name: "保存现场记录并让 Agent 复核", exact: true })
      .click();
    await page.waitForFunction(
      (id) => !location.hash.includes(id) && location.hash.includes("run="),
      source.id,
    );
    await page.locator('.outlined-label[data-status="review_ready"]').waitFor();
    await page.locator(".review-result").waitFor();
    check(
      "Retry reuses submission ID",
      submissions[0].submissionId === submissions[1].submissionId,
    );
    check(
      "Observation is linked to original task and checklist",
      last.previousRunId === source.id &&
        last.feedback.checks[0].action === source.plan.actions[0],
    );
    check(
      "Unchecked pest observation is preserved",
      last.feedback.pestSigns === "未检查",
    );
    check(
      "No order is created or completed by recording",
      confirmations === 0 && source.status === "awaiting_confirmation",
    );
    check(
      "Review separates uncertainty and next steps",
      (await page.locator(".review-result").innerText()).includes("仍不确定") &&
        (await page.locator(".review-result").innerText()).includes(
          "下一步观察",
        ),
    );
    check("Review explains changed advice and follow-up timing", (await page.locator('.review-result').innerText()).includes('新增积水自报') && (await page.locator('.review-result').innerText()).includes('下次复查'));
    check('Review compares old advice, reported observation and next action', (await page.locator('.review-comparison').innerText()).includes('这次实际自报') && (await page.locator('.comparison-row').innerText()).includes('调整建议'));
    check('Retake quality and comparison limitations stay visible', (await page.locator('.photo-comparison').innerText()).includes('局部可见') && (await page.locator('.inspection-feedback').count() ? await page.locator('.inspection-feedback').innerText() : await page.locator('.run-card').innerText()).includes('不判断前后改善或加重'));
    await page
      .locator(".hypothesis-review")
      .getByRole("button", { name: "OBSERVATION", exact: true })
      .click();
    check(
      "Review reference opens this round evidence",
      await page
        .locator(".evidence-list details")
        .first()
        .evaluate((e) => e.open),
    );
    const firstId = last.id;
    await page.reload();
    await page.locator(".observation-receipt").waitFor();
    check(
      "Reload restores saved observation and photo reference",
      page.url().includes(firstId) &&
        (await page.locator(".photo-comparison img").count()) === 1,
    );
    await page
      .getByRole("button", { name: "记录现场情况 / 补拍照片", exact: true })
      .click();
    await form.getByLabel("症状部位", { exact: true }).selectOption("下部老叶");
    await form
      .getByLabel("根区情况", { exact: true })
      .selectOption("湿润（用户观察）");
    await form
      .getByLabel("现场补充", { exact: true })
      .fill("第二轮现场记录，仍需观察");
    await form
      .getByRole("button", { name: "添加补拍照片（0/3）", exact: true })
      .click();
    await form.locator("input[type=file]").setInputFiles({
      name: "fixture2.png",
      mimeType: "image/png",
      buffer: png,
    });
    await form.locator("img.preview").waitFor();
    await form
      .getByRole("button", { name: "保存现场记录并让 Agent 复核", exact: true })
      .click();
    await page.waitForFunction(
      (id) => !location.hash.includes(id) && location.hash.includes("run="),
      firstId,
    );
    await page.locator('.outlined-label[data-status="review_ready"]').waitFor();
    await page.locator(".review-result").waitFor();
    check(
      "Second round preserves prior record",
      last.previousRunId === firstId &&
        records.find((t) => t.id === firstId).status === "review_ready",
    );
    await page.locator(".photo-comparison section").nth(1).waitFor();
    check(
      "Previous and current photos appear with user-entered timestamps",
      (await page.locator(".photo-comparison img").count()) === 2 &&
        (await page.locator(".photo-comparison").innerText()).includes(
          "用户填写",
        ),
    );
    await page.screenshot({
      path: path.join(output, "agent-v3-review.png"),
      fullPage: true,
    });
    await page.setViewportSize({ width: 390, height: 844 });
    await page.waitForTimeout(200);
    check(
      "Review fits mobile viewport",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.screenshot({
      path: path.join(output, "agent-v3-review-mobile.png"),
      fullPage: true,
    });
    await page.goto(base);
    await page.getByRole('button', { name: '选择番茄观察田', exact: true }).click();
    if (page.viewportSize().width < 900)
      await page.getByRole('button', { name: '展开详情 ↑', exact: true }).click();
    await page.locator(".plot-timeline").getByRole("link").first().waitFor();
    check(
      "Timeline includes latest review",
      (await page.locator(".plot-timeline").innerText()).includes("现场复核"),
    );
    await page.getByRole("button", { name: /另一块地/ }).click();
    await page.waitForTimeout(300);
    check(
      "Switching plot clears unrelated records",
      !(await page.locator(".plot-timeline").innerText()).includes(
        "番茄下部叶片黄化",
      ),
    );
    check("No runtime errors", errors.length === 0);
    fs.writeFileSync(
      path.join(output, "agent-v3-checks.json"),
      JSON.stringify({ fixtureOnly: true, checks, errors }, null, 2),
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
