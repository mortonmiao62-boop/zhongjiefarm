const { chromium } = require("playwright");
const assert = require("node:assert/strict"),
  fs = require("node:fs"),
  path = require("node:path");
const base = process.env.PREVIEW_URL || "http://127.0.0.1:5187/ai/";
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
    const ok = (data) => ({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ code: 200, farmData: data }),
    });
    const check = (name, value) => {
      assert.ok(value, name);
      console.log("PASS", name);
    };
    const answer =
      Array.from(
        { length: 12 },
        (_, i) =>
          `### 测试段落 ${i + 1}\n这是用于检查完整回答布局的界面样本。保留所有说明，用户可以滚动查看，不代表农学结论。`,
      ).join("\n\n") + "\n\n完整回答结束标记";
    const run = {
      contextChanged: true,
      contextNotice:
        "分析后田块资料或农事记录已变化，请读取最新资料重新分析；旧建议仅供回看。",
      id: "studio-fixture",
      mode: "diagnosis",
      plotId: 1,
      plotCode: "番茄田",
      cropName: "番茄",
      question: "测试田块长势",
      status: "care_saved",
      createdAt: Date.now(),
      updatedAt: Date.now(),
      answer,
      steps: [],
      evidence: [],
      hasImage: false,
      modelCalls: 1,
      toolCalls: 0,
    };
    await page.route("**/wxapi/farmer/me", (r) =>
      r.fulfill(ok({ farmerId: 7, farmerName: "界面测试" })),
    );
    await page.route("**/wxapi/plot/my/7", (r) =>
      r.fulfill(
        ok([
          { plotId: 1, cropId: 4, plotStatus: 1, plotCode: "番茄田" },
          { plotId: 2, cropId: 1, plotStatus: 1, plotCode: "小麦田" },
        ]),
      ),
    );
    await page.route("**/web/crop/all", (r) =>
      r.fulfill(
        ok([
          { cropId: 4, cropName: "番茄" },
          { cropId: 1, cropName: "小麦" },
        ]),
      ),
    );
    await page.route("**/wxapi/warn/my/7", (r) => r.fulfill(ok([])));
    await page.route("**/wxapi/sim/trend/**", (r) => r.fulfill(ok([])));
    let history = [run],
      failDelete = true;
    await page.route("**/web/ai/fields/*/weather", (r) => r.fulfill(ok(null)));
    await page.route("**/web/ai/runs**", (r) => {
      if (r.request().method() === "DELETE") {
        if (failDelete) {
          failDelete = false;
          return r.fulfill({
            status: 503,
            contentType: "application/json",
            body: JSON.stringify({ code: 503, msg: "暂时无法删除，请重试" }),
          });
        }
        history = [];
        return r.fulfill(ok([run.id]));
      }
      return r.fulfill(
        ok(
          new URL(r.request().url()).pathname.endsWith("/runs") ? history : run,
        ),
      );
    });
    await page.route("**/web/ai/runs/due-reminders", (r) => r.fulfill(ok([])));
    const output =
      process.env.UI_CAPTURE_DIR ||
      path.resolve(__dirname, "../../../../target/ui-agent-studio");
    const capture = async (name) => {
      if (process.env.CAPTURE_UI === "1") {
        fs.mkdirSync(output, { recursive: true });
        await page.screenshot({
          path: path.join(output, name),
          fullPage: true,
        });
      }
    };
    await page.goto(base + "#/assistant");
    await page.locator(".studio-agent .chat-welcome").waitFor();
    check(
      "Desktop field context remains visible",
      await page.locator("#agent-context-panel").isVisible(),
    );
    check(
      "Field and history panel stays to the right",
      await page.evaluate(
        () =>
          document.querySelector(".context-panel").getBoundingClientRect()
            .left >
          document.querySelector(".conversation").getBoundingClientRect().right,
      ),
    );
    await capture("assistant.png");
    await page.getByRole("button", { name: "拍照问作物", exact: true }).click();
    check(
      "Photo example starts collapsed",
      !(await page.locator(".photo-guide details").evaluate((el) => el.open)),
    );
    await capture("assistant-photo-compact.png");
    await page.locator(".photo-guide summary").click();
    check(
      "Photo upload has one main selection button without a duplicate camera button",
      (await page
        .getByRole("button", { name: "选择照片", exact: true })
        .count()) === 1 &&
        (await page
          .getByRole("button", { name: "拍摄照片", exact: true })
          .count()) === 0,
    );
    await page.locator(".photo-guide img").waitFor();
    check(
      "Photo branch shows the instructional example",
      await page
        .locator(".photo-guide img")
        .evaluate((img) => img.complete && img.naturalWidth > 0),
    );
    check(
      "Example image travels with the component",
      await page
        .locator(".photo-guide img")
        .evaluate((img) => img.src.startsWith("data:image/")),
    );
    await page.locator(".photo-guide img").dispatchEvent("error");
    await page.getByText("示例图片暂不可用", { exact: true }).waitFor();
    check(
      "Image failure shows a usable fallback",
      await page.locator(".photo-unavailable").isVisible(),
    );
    await page.getByRole("button", { name: "重新加载", exact: true }).click();
    await page.waitForFunction(
      () => document.querySelector(".photo-guide img")?.naturalWidth > 0,
    );
    check(
      "Example photo is never attached to a real question",
      (await page.locator(".attached-photo img").count()) === 0,
    );
    await page.getByRole("button", { name: /使用提问模板/ }).click();
    check(
      "Photo template uses the selected crop",
      (
        await page.getByRole("textbox", { name: "向农事助手提问" }).inputValue()
      ).includes("番茄下部叶片"),
    );
    await capture("assistant-photo.png");
    await page.getByRole("button", { name: "文字提问 ↗", exact: true }).click();
    await page
      .getByRole("textbox", { name: "向农事助手提问" })
      .fill("我的问题草稿");
    await page.setViewportSize({ width: 390, height: 844 });
    check(
      "Mobile context starts collapsed",
      !(await page.locator("#agent-context-panel").isVisible()),
    );
    await page.getByRole("button", { name: "田块与历史", exact: true }).click();
    check(
      "Mobile context can be opened explicitly",
      await page.locator("#agent-context-panel").isVisible(),
    );
    await page
      .getByRole("combobox", { name: "助手关注的地块" })
      .selectOption("2");
    await page.getByRole("button", { name: "田块与历史", exact: true }).click();
    check(
      "Opening field context retains the question draft",
      (await page
        .getByRole("textbox", { name: "向农事助手提问" })
        .inputValue()) === "我的问题草稿",
    );
    check(
      "Mobile assistant fits screen",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await capture("assistant-mobile.png");
    await page.getByRole("button", { name: "田块与历史", exact: true }).click();
    await page.locator(".run-history button").first().click();
    await page.locator(".run-card").waitFor();
    await page.waitForFunction(() =>
      document
        .querySelector(".run-card")
        ?.innerText.includes("完整回答结束标记"),
    );
    check(
      "Old advice explains that the field context has changed",
      await page
        .getByRole("button", { name: "读取最新资料重新提问", exact: true })
        .isVisible(),
    );
    check(
      "Full answer and final paragraph are preserved",
      (await page.locator(".run-card").innerText()).includes("测试段落 12"),
    );
    await page.getByRole("button", { name: "田块与历史", exact: true }).click();
    check(
      "Long answers do not cause horizontal overflow",
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.setViewportSize({ width: 1440, height: 1050 });
    check(
      "Long answers are scrollable to their final paragraph",
      await page.locator(".conversation-scroll").evaluate((el) => {
        el.scrollTop = el.scrollHeight;
        return el.scrollTop > 0;
      }),
    );
    await capture("assistant-answer.png");
    await page
      .getByRole("button", { name: "删除对话：测试田块长势", exact: true })
      .click();
    await page.getByRole("button", { name: "保留", exact: true }).click();
    check(
      "Cancelling deletion retains history",
      (await page.locator(".history-item").count()) === 1,
    );
    await page
      .getByRole("button", { name: "删除对话：测试田块长势", exact: true })
      .click();
    await page.getByRole("button", { name: "确认删除", exact: true }).click();
    await page.getByText("暂时无法删除，请重试", { exact: true }).waitFor();
    check(
      "Failed deletion retains the conversation",
      (await page.locator(".history-item").count()) === 1,
    );
    await page.getByRole("button", { name: "确认删除", exact: true }).click();
    await page
      .locator(".history-delete-dialog[open]")
      .waitFor({ state: "hidden" });
    check(
      "Confirmed deletion clears history and current answer",
      (await page.locator(".history-item").count()) === 0 &&
        (await page.locator(".run-card").count()) === 0,
    );
    await page.reload();
    await page.locator(".chat-welcome").waitFor();
    check(
      "Deleted history stays removed after reload",
      (await page.locator(".history-item").count()) === 0,
    );
    const submissions = [];
    await page.route("**/web/ai/runs", (r) => {
      if (r.request().method() !== "POST") return r.fallback();
      submissions.push(r.request().postDataJSON());
      return r.fulfill(ok(run));
    });
    await page.getByRole("button", { name: "拍照问作物", exact: true }).click();
    await page
      .locator(".agent-photo input[type=file]")
      .first()
      .setInputFiles(
        path.resolve(__dirname, "../src/assets/diagnose/wheat-example.jpeg"),
      );
    await page.locator(".attached-photo img").waitFor();
    check(
      "Photo reference collapses after attaching a real photo",
      !(await page.locator(".photo-guide details").evaluate((el) => el.open)),
    );
    const composer = page.getByRole("textbox", { name: "向农事助手提问" });
    await composer.fill("请分析这张照片");
    await composer.press("Shift+Enter");
    check(
      "Shift+Enter adds a line without sending",
      (await composer.inputValue()).endsWith("\n") && submissions.length === 0,
    );
    await composer.dispatchEvent("keydown", {
      key: "Enter",
      isComposing: true,
    });
    check("IME confirmation does not send", submissions.length === 0);
    await composer.press("Enter");
    await page.locator(".run-card").waitFor();
    check(
      "Enter sends the attached photo once",
      submissions.length === 1 &&
        submissions[0].imageBase64.startsWith("data:image/"),
    );
    check("No browser runtime errors", errors.length === 0);
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
