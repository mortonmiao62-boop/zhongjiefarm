const captureEnabled = process.env.CAPTURE_UI === "1";
async function capture(target, options) {
  if (captureEnabled) await target.screenshot(options);
}
/* UI flow fixtures only: no real inference, planting, database or orders. */
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");
const assert = require("node:assert/strict"),
  fs = require("node:fs"),
  path = require("node:path");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5176/ai/";
const output = path.resolve(__dirname, "../../../../doc/ui-review");
if (captureEnabled) fs.mkdirSync(output, { recursive: true });
(async () => {
  const browser = await chromium.launch({
    channel:
      process.env.PLAYWRIGHT_CHANNEL ||
      (process.platform === "win32" ? "msedge" : undefined),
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
    page.on("pageerror", (e) => errors.push(e.message));
    const ok = (data) => ({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ code: 200, farmData: data }),
    });
    let signedIn = true,
      task = null,
      previousTask = null,
      sent,
      confirmations = 0,
      polls = 0,
      failStart = false,
      occupied = false;
    const fields = () => [
      {
        plotId: 71,
        plotCode: "真实休耕试验田",
        cropId: null,
        plotArea: 2.4,
        soilType: "壤土",
        plotStatus: occupied ? 1 : 0,
      },
      {
        plotId: 72,
        plotCode: "已有番茄田",
        cropId: 4,
        plotArea: 3,
        soilType: "壤土",
        plotStatus: 1,
      },
    ];
    await page.route("**/web/ai/fields/*/conditions", (r) =>
      r.fulfill(
        ok({
          region: "山东寿光",
          waterSource: "有滴灌水源",
          growingMethod: "露地",
        }),
      ),
    );
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(
        signedIn
          ? ok({ farmerId: 7, farmerName: "规划测试农户" })
          : {
              status: 401,
              contentType: "application/json",
              body: '{"code":401}',
            },
      ),
    );
    await page.route("**/wxapi/plot/my/7", (r) => r.fulfill(ok(fields())));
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
        reason: "测试建议：结合已有条件，先核实当地品种。",
        conditions: ["水源稳定", "前茬需要核实"],
        risks: ["需要管理投入"],
        evidenceIds: ["CONDITIONS", "CATALOG"],
      },
      {
        cropId: 5,
        cropName: "小麦",
        reason: "测试建议：作为另一种有条件的比较。",
        conditions: ["核实播种季节"],
        risks: ["品种尚待确定"],
        evidenceIds: ["CONDITIONS", "CATALOG"],
      },
    ];
    await page.route("**/web/ai/runs**", async (r) => {
      const req = r.request(),
        u = new URL(req.url());
      if (u.pathname.endsWith("/runs") && req.method() === "GET")
        return r.fulfill(ok(task ? [task] : []));
      if (u.pathname.endsWith("/runs") && req.method() === "POST") {
        sent = req.postDataJSON();
        if (failStart)
          return r.fulfill({
            status: 503,
            contentType: "application/json",
            body: '{"code":503,"msg":"测试：规划服务暂不可用"}',
          });
        polls = 0;
        task = {
          id: "b1234567-1234-1234-1234-123456789012",
          mode: "planting",
          plotId: sent.plotId,
          plotCode: sent.plotId == null ? "示意预留地" : "真实休耕试验田",
          cropName: "未登记作物",
          question: sent.question,
          plantingConditions: sent.plantingConditions,
          status: "running",
          createdAt: Date.now(),
          updatedAt: Date.now(),
          answer: "",
          steps: [
            {
              name: "list_planting_crops",
              label: "读取可比较的作物目录",
              status: "success",
              startedAt: Date.now(),
              finishedAt: Date.now(),
              summary: "测试数据",
            },
          ],
          evidence: [],
          modelCalls: 1,
          toolCalls: 1,
        };
        return r.fulfill(ok(task));
      }
      if (u.pathname.endsWith("/planting/confirm")) {
        confirmations++;
        const body = req.postDataJSON();
        assert.equal(body.cropId, 4);
        assert.equal(body.revision, 1);
        task.planting.selectedCropId = body.cropId;
        task.planting.note = body.note;
        task.planting.savedAt = Date.now();
        task.status = "planting_saved";
        return r.fulfill(ok(task));
      }
      if (previousTask && u.pathname.endsWith("/" + previousTask.id))
        return r.fulfill(ok(previousTask));
      if (!task)
        return r.fulfill({
          status: 404,
          contentType: "application/json",
          body: '{"code":404,"msg":"任务不存在"}',
        });
      if (task.status === "running" && ++polls >= 2) {
        task.status = "planting_review";
        task.answer = "以下是测试生成的条件性建议，尚未保存。";
        task.planting = {
          revision: 1,
          candidates,
          missingInfo: ["请现场核实灌溉条件"],
        };
        task.evidence = [
          {
            id: "CATALOG",
            kind: "catalog",
            title: "作物目录",
            source: "测试数据库",
            text: "仅为界面测试数据",
            scope: "不能作为本地农技验证",
            collectedAt: Date.now(),
          },
        ];
      }
      return r.fulfill(ok(task));
    });
    await page.goto(base + "#/assistant?mode=planting&target=virtual");
    await page.getByRole("heading", { name: /田块条件/ }).waitFor();
    check("Empty field opens structured planning form");
    const studioOutput = path.resolve(
      __dirname,
      "../../../../target/ui-agent-studio",
    );
    if (captureEnabled) fs.mkdirSync(studioOutput, { recursive: true });
    await capture(page, {
      path: path.join(studioOutput, "planning-form.png"),
      fullPage: true,
    });
    const fill = async () => {
      for (const [label, text] of [
        ["地区（市 / 县）", "山东寿光"],
        ["计划种植时间与设施", "2027 年春季，露地"],
        ["土壤情况", "壤土，排水良好"],
        ["灌溉条件", "有滴灌水源"],
        ["上一茬作物", "小麦"],
        ["种植目标", "家庭采摘，重视管理成本"],
      ])
        await page.getByLabel(label, { exact: true }).fill(text);
    };
    await fill();
    await page
      .getByRole("button", { name: "比较候选作物", exact: true })
      .click();
    await page.locator(".crop-candidate").first().waitFor();
    check(
      "Only explicit virtual target and user conditions are sent",
      sent.mode === "planting" &&
        sent.plotId === null &&
        sent.plantingConditions.region === "山东寿光" &&
        !sent.imageBase64,
    );
    await page
      .locator(".crop-candidate .candidate-evidence summary")
      .first()
      .click();
    check(
      "Candidates are rendered with conditions risks and references",
      (await page.locator(".crop-candidate").count()) === 2 &&
        (await page.locator(".crop-candidate").first().innerText()).includes(
          "CATALOG",
        ),
    );
    check("No save occurs automatically", confirmations === 0);
    await page
      .getByRole("button", { name: "补充条件 / 重新比较", exact: true })
      .click();
    await page
      .getByLabel("灌溉条件", { exact: true })
      .fill("尚未核实的新水源条件");
    await page
      .getByText("条件已修改，请重新比较后再保存。下方仍是上次结果。", {
        exact: true,
      })
      .waitFor();
    check(
      "Edited conditions cannot confirm a stale proposal",
      await page
        .getByRole("button", { name: "确认保存种植规划", exact: true })
        .isDisabled(),
    );
    await page.getByLabel("灌溉条件", { exact: true }).fill("有滴灌水源");
    await page.getByRole("button", { name: "收起条件表", exact: true }).click();
    await page
      .locator(".crop-candidate")
      .first()
      .getByRole("button", { name: "选择并预览", exact: true })
      .click();
    await page.locator(".planting-scene-stage canvas").waitFor();
    check(
      "Candidate selection previews inline without navigation",
      page.url().includes("#/assistant") &&
        (
          await page.locator(".planning-live-preview>header").innerText()
        ).includes("番茄") &&
        confirmations === 0,
    );
    check(
      "Unsaved preview status is explicit",
      (
        await page.locator(".planning-live-preview>header").innerText()
      ).includes("尚未保存"),
    );
    await page
      .locator(".crop-candidate")
      .nth(1)
      .getByRole("button", { name: "选择并预览", exact: true })
      .click();
    check(
      "Choosing a different candidate updates inline preview",
      (await page.locator(".planting-scene>header").innerText()).includes(
        "小麦",
      ),
    );
    await page
      .locator(".crop-candidate")
      .first()
      .getByRole("button", { name: "选择并预览", exact: true })
      .click();
    await capture(page, {
      path: path.join(output, "planting-agent-candidates.png"),
      fullPage: true,
    });
    await page
      .locator(".crop-candidate")
      .first()
      .getByRole("button", { name: /选择并预览|正在预览/ })
      .click();
    await page
      .locator(".planning-live-preview button")
      .filter({ hasText: "在 3D 农场预览" })
      .click();
    await page.locator(".agent-preview-notice").waitFor();
    check(
      "Candidate opens server-validated 3D preview",
      (await page.locator(".agent-preview-notice").innerText()).includes(
        "Agent 推荐预览 · 番茄",
      ),
    );
    check(
      "Virtual planning renders its own single empty plot",
      (await page.locator(".vacant-chip").count()) === 1,
    );
    check(
      "Preview does not replace registered crops",
      (
        await page
          .locator(".field-chip")
          .filter({ hasText: "已有番茄田" })
          .innerText()
      ).includes("番茄"),
    );
    await page.reload();
    await page.locator(".agent-preview-notice").waitFor();
    check("Preview restores on reload from task ID");
    await capture(page.locator(".sunny-farm"), {
      path: path.join(output, "planting-agent-preview.png"),
    });
    await page
      .getByRole("link", { name: "返回推荐卡片 / 保存规划 ↗", exact: true })
      .click();
    await page.locator(".crop-candidate").first().waitFor();
    await page
      .locator(".crop-candidate")
      .first()
      .getByRole("button", { name: /选择并预览|正在预览/ })
      .click();
    await page
      .getByLabel("规划备注（选填）", { exact: true })
      .fill("播前复核土壤与当地品种");
    await page
      .getByRole("button", { name: "确认保存「番茄」规划", exact: true })
      .click();
    await page.getByText("种植规划已保存 · 番茄", { exact: true }).waitFor();
    check(
      "Selected crop and note save only after confirmation",
      confirmations === 1 && task.planting.note.includes("复核"),
    );
    check(
      "Saved proposal cannot be submitted again",
      (await page
        .getByRole("button", { name: "确认保存「番茄」规划", exact: true })
        .count()) === 0,
    );
    await page.reload();
    await page.getByText("种植规划已保存 · 番茄", { exact: true }).waitFor();
    check("Saved planning record survives reload");
    previousTask = {
      ...task,
      id: "c1234567-1234-1234-1234-123456789012",
      planting: {
        ...task.planting,
        candidates: task.planting.candidates.map((c) => ({
          ...c,
          reason: "旧条件下的候选理由",
        })),
      },
    };
    task.previousRunId = previousTask.id;
    task.changes = ["灌溉条件：原条件 → 有滴灌水源"];
    await page.reload();
    await page.locator(".planning-comparison").waitFor();
    await page.locator(".planning-comparison>summary").click();
    check(
      "Changed candidates show actual previous and current reasons",
      (await page.locator(".planning-comparison").innerText()).includes(
        "旧条件下的候选理由",
      ) &&
        (await page.locator(".planning-comparison").innerText()).includes(
          "先核实当地品种",
        ),
    );
    check(
      "Condition edits remain visible beside the comparison",
      (await page.locator(".revision-changes").innerText()).includes(
        "灌溉条件",
      ),
    );
    await page
      .locator(".crop-candidate")
      .nth(1)
      .getByRole("button", { name: /选择并预览|正在预览/ })
      .click();
    check(
      "Previewing an alternative leaves the saved crop unchanged",
      (
        await page
          .getByText("种植规划已保存 · 番茄", { exact: true })
          .innerText()
      ).includes("番茄") &&
        (
          await page.locator(".planning-live-preview>header").innerText()
        ).includes("尚未保存"),
    );
    await page
      .locator(".planning-live-preview button")
      .filter({ hasText: "在 3D 农场预览" })
      .click();
    await page.locator(".agent-preview-notice").waitFor();
    check(
      "Previewing another candidate does not claim it was saved",
      !(await page.locator(".agent-preview-notice").innerText()).includes(
        "规划备忘已保存",
      ),
    );
    await page
      .getByRole("link", { name: "返回推荐卡片 / 保存规划 ↗", exact: true })
      .click();
    await page.getByText("种植规划已保存 · 番茄", { exact: true }).waitFor();
    await page.setViewportSize({ width: 390, height: 844 });
    await page.waitForTimeout(350);
    await capture(page, {
      path: path.join(output, "planting-agent-mobile.png"),
      fullPage: true,
    });
    check(
      "Planning works on mobile without overflow",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.goto(base + "#/?previewRun=" + task.id + "&crop=999");
    await page
      .getByRole("alert")
      .filter({ hasText: "这不是该任务推荐" })
      .waitFor();
    check(
      "Forged preview candidate is rejected",
      (await page.locator(".agent-preview-notice").count()) === 0,
    );
    task.plotId = 71;
    await page.goto(base + "#/?previewRun=" + task.id + "&crop=4");
    await page.locator(".agent-preview-notice").waitFor();
    check(
      "Real planning does not add a second virtual plot",
      (await page.locator(".vacant-chip").count()) === 0,
    );
    check(
      "Real idle field previews keep their own target",
      (await page.locator(".agent-preview-notice").innerText()).includes(
        "绑定的真实休耕地",
      ),
    );
    occupied = true;
    await page.goto(base + "#/?previewRun=" + task.id + "&crop=5");
    await page
      .getByRole("alert")
      .filter({ hasText: "休耕地当前不可用" })
      .waitFor();
    check("An occupied plot cannot accept a planning preview");
    occupied = false;
    await page.goto(base + "#/assistant?mode=planting&target=71");
    await page.getByRole("heading", { name: /田块条件/ }).waitFor();
    await page.waitForFunction(
      () => document.querySelector('[aria-label="规划哪块地"]')?.value === "71",
    );
    check(
      "Real idle land is preselected",
      (await page.getByLabel("规划哪块地", { exact: true }).inputValue()) ===
        "71",
    );
    await page
      .locator(".planning-profile-hint")
      .filter({ hasText: "已带入" })
      .waitFor();
    check(
      "Registered region and water source fill missing form values",
      (await page
        .getByLabel("地区（市 / 县）", { exact: true })
        .inputValue()) === "山东寿光" &&
        (await page.getByLabel("灌溉条件", { exact: true }).inputValue()) ===
          "有滴灌水源",
    );
    check(
      "Registered growing method is not invented as a planned season",
      (await page
        .getByLabel("计划种植时间与设施", { exact: true })
        .inputValue()) === "",
    );
    await page
      .getByLabel("地区（市 / 县）", { exact: true })
      .fill("用户手工地区");
    await page
      .getByLabel("规划哪块地", { exact: true })
      .selectOption("virtual");
    await page.getByLabel("规划哪块地", { exact: true }).selectOption("71");
    await page
      .locator(".planning-profile-hint")
      .filter({ hasText: "已带入" })
      .waitFor();
    check(
      "Automatic registration fill preserves manually edited region",
      (await page
        .getByLabel("地区（市 / 县）", { exact: true })
        .inputValue()) === "用户手工地区",
    );
    await page.getByRole("button", { name: "规划记录", exact: true }).click();
    check(
      "Mobile planning history opens on demand",
      await page.locator("#planning-context-panel").isVisible(),
    );
    await page.getByRole("button", { name: "规划记录", exact: true }).click();
    check(
      "Closing history preserves the selected target",
      (await page.getByLabel("规划哪块地", { exact: true }).inputValue()) ===
        "71",
    );
    await capture(page, {
      path: path.join(studioOutput, "planning-mobile.png"),
      fullPage: true,
    });
    await fill();
    failStart = true;
    await page
      .getByRole("button", { name: "比较候选作物", exact: true })
      .click();
    await page
      .getByRole("alert")
      .filter({ hasText: "规划服务暂不可用" })
      .waitFor();
    check(
      "Failed submission keeps planning conditions",
      (await page
        .getByLabel("地区（市 / 县）", { exact: true })
        .inputValue()) === "山东寿光",
    );
    signedIn = false;
    await page.goto(base + "#/assistant?mode=planting&target=virtual");
    await page.reload();
    await page
      .getByRole("heading", { name: "回到你的农田", exact: true })
      .waitFor();
    check(
      "Guest must log in before starting analysis",
      (await page.locator(".planting-form").count()) === 0,
    );
    check("No browser runtime errors", errors.length === 0);
    if (captureEnabled)
      fs.writeFileSync(
        path.join(output, "planting-agent-checks.json"),
        JSON.stringify({ fixtureOnly: true, checks, errors }, null, 2),
      );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
