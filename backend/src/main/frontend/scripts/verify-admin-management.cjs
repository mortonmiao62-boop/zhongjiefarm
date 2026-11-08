const { chromium } = require("playwright");
const http = require("node:http"),
  fs = require("node:fs"),
  path = require("node:path"),
  assert = require("node:assert/strict");
const resources = path.resolve(__dirname, "../../resources");
const staticRoot = path.join(resources, "static");
const json = (res, data, code = 200, status = 200) => {
  res.writeHead(status, { "Content-Type": "application/json" });
  res.end(JSON.stringify({ code, farmData: data }));
};
let rows = [
  {
    plotId: 1,
    plotCode: "番茄田",
    plotArea: 2,
    farmerId: 7,
    farmerName: "测试农户",
    cropId: 4,
    cropName: "番茄",
    plotStatus: 1,
    soilType: "壤土",
    plotLng: 119.16,
    plotLat: 36.71,
  },
  {
    plotId: 2,
    plotCode: "历史空地",
    plotArea: 1,
    farmerId: 0,
    cropId: null,
    plotStatus: 0,
  },
];
let failDelete = true,
  saved = null;
const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, "http://localhost"),
      pathname = url.pathname;
    if (pathname === "/web/plot/page") return (json(res, rows, 200), undefined);
    if (pathname === "/web/plot/map-config")
      return json(res, { key: "", securityCode: "" });
    if (pathname === "/web/plot/locations")
      return json(res, [
        { name: "潍坊", region: "山东", longitude: 119.16, latitude: 36.71 },
      ]);
    if (pathname === "/web/plot/1") return json(res, rows[0]);
    if (pathname === "/web/plot/modify") {
      let body = "";
      for await (const part of req) body += part;
      saved = JSON.parse(body);
      assert.deepEqual(Object.keys(saved).sort(), [
        "plotId",
        "plotLat",
        "plotLng",
      ]);
      return json(res, null);
    }
    if (pathname === "/web/plot/remove/2") {
      if (failDelete) {
        failDelete = false;
        res.writeHead(503, { "Content-Type": "application/json" });
        return res.end(
          JSON.stringify({ code: 503, msg: "临时删除失败，请重试" }),
        );
      }
      rows = rows.filter((r) => r.plotId !== 2);
      return json(res, null);
    }
    if (pathname === "/admin/overview") {
      res.writeHead(302, { Location: "/ai/admin-screen.html" });
      return res.end();
    }
    if (pathname === "/admin/login") {
      res.setHeader("Content-Type", "text/html;charset=utf-8");
      return res.end(
        fs.readFileSync(path.join(resources, "templates/admin/login.html")),
      );
    }
    if (pathname === "/admin/plots") {
      let html = fs.readFileSync(
        path.join(resources, "templates/admin/index.html"),
        "utf8",
      );
      html = html.replace(
        /<th:block[\s\S]*?<\/th:block>/,
        fs.readFileSync(
          path.join(resources, "templates/admin/plots.html"),
          "utf8",
        ),
      );
      res.setHeader("Content-Type", "text/html;charset=utf-8");
      return res.end(html);
    }
    const file = path.resolve(staticRoot, "." + pathname);
    if (!file.startsWith(staticRoot + path.sep) || !fs.existsSync(file)) {
      res.writeHead(404);
      return res.end();
    }
    const types = {
      ".js": "application/javascript",
      ".css": "text/css",
      ".html": "text/html;charset=utf-8",
      ".png": "image/png",
      ".svg": "image/svg+xml",
      ".woff2": "font/woff2",
    };
    res.setHeader(
      "Content-Type",
      types[path.extname(file)] || "application/octet-stream",
    );
    res.end(fs.readFileSync(file));
  } catch (e) {
    res.writeHead(500);
    res.end(e.message);
  }
});
(async () => {
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const origin = "http://127.0.0.1:" + server.address().port;
  const browser = await chromium.launch({
    channel: process.platform === "win32" ? "msedge" : undefined,
    headless: true,
  });
  try {
    const context = await browser.newContext({
      viewport: { width: 1440, height: 1000 },
      permissions: ["geolocation"],
      reducedMotion: "reduce",
      geolocation: { longitude: 119.11, latitude: 36.74 },
    });
    const page = await context.newPage();
    const errors = [];
    page.on("pageerror", (e) => errors.push(e.message));
    const check = (name, value) => {
      assert.ok(value, name);
      console.log("PASS", name);
    };
    await page.route("**/web/plot/page**", (r) =>
      r.fulfill({ json: { code: 200, total: rows.length, farmData: rows } }),
    );
    await page.goto(origin + "/admin/plots");
    await page.locator("#aplotTbody tr").first().waitFor();
    check(
      "Administrator cannot add a field",
      (await page
        .getByRole("button", { name: "新增地块", exact: true })
        .count()) === 0,
    );
    check(
      "Unassigned historical field remains visible for deletion",
      await page.getByText("未关联用户（历史）", { exact: true }).isVisible(),
    );
    check(
      "Farmer and crop names resolve in management table",
      (await page.locator("#aplotTbody").innerText()).includes("测试农户") &&
        (await page.locator("#aplotTbody").innerText()).includes("番茄"),
    );
    await page.locator('[data-edit="1"]').click();
    await page
      .getByText("地图预览未加载。地点搜索、当前位置与手动坐标仍可使用。", {
        exact: true,
      })
      .waitFor();
    await page.getByRole("textbox", { name: "搜索地区或城市" }).fill("潍坊");
    await page.getByRole("textbox", { name: "搜索地区或城市" }).press("Enter");
    await page.locator("#placeResults button").click();
    check(
      "Place lookup fills coordinates without a map SDK",
      (await page.locator("#plotLng").inputValue()) === "119.160000" &&
        (await page.locator("#plotLat").inputValue()) === "36.710000",
    );
    await page.getByRole("button", { name: "当前位置", exact: true }).click();
    await page.waitForFunction(
      () => document.getElementById("plotLng").value === "119.110000",
    );
    check(
      "Current location uses browser permission and updates both coordinates",
      (await page.locator("#plotLat").inputValue()) === "36.740000",
    );
    await page.getByRole("button", { name: "保存位置", exact: true }).click();
    await page
      .getByText("位置已保存，后续天气查询会使用新坐标。", { exact: true })
      .waitFor();
    check(
      "Position edit never changes owner or crop",
      saved.plotId === 1 &&
        saved.plotLng === 119.11 &&
        !("farmerId" in saved) &&
        !("cropId" in saved),
    );
    await page.setViewportSize({width:390,height:844});
    check('Management page fits a phone viewport',await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    await page.locator('[data-edit="1"]').click();await page.locator('#plotModal.show').waitFor();
    check('Location editor fits a phone viewport',await page.locator('#plotModal .modal-content').evaluate(el=>el.scrollWidth<=el.clientWidth+1&&el.getBoundingClientRect().width<=innerWidth));
    if(process.env.CAPTURE_DIR)await page.screenshot({path:path.join(process.env.CAPTURE_DIR,'location-fixed.png')});
    await page.getByRole('button',{name:'取消',exact:true}).click();await page.locator('#plotModal.show').waitFor({state:'hidden'});await page.setViewportSize({width:1440,height:1000});
    page.on("dialog", (d) => d.accept());
    await page.locator('[data-delete="2"]').click();
    await page.getByText("临时删除失败，请重试", { exact: true }).waitFor();
    check(
      "Delete failure retains the historical field",
      await page.locator('[data-delete="2"]').isVisible(),
    );
    await page.locator('[data-delete="2"]').click();
    await page
      .getByText("田块已删除，用户端刷新后同步。", { exact: true })
      .waitFor();
    check(
      "Historical field can be deleted without removing another field",
      (await page.locator("#aplotTbody tr").count()) === 1 &&
        rows[0].plotId === 1,
    );
    const overview = await page.request.get(origin + "/admin/overview");
    check(
      "Overview redirect reaches the built dashboard",
      overview.ok() &&
        overview.url().endsWith("/ai/admin-screen.html") &&
        (await overview.text()).includes('id="admin-screen"'),
    );
    await page.goto(origin + "/admin/login");
    await page.locator("#adminPassword").fill("fixture-password");
    await page.getByRole("button", { name: "显示密码", exact: true }).click();
    check(
      "Administrator password eye reveals the existing value",
      (await page.locator("#adminPassword").getAttribute("type")) === "text" &&
        (await page.locator("#adminPassword").inputValue()) ===
          "fixture-password",
    );
    await page.getByRole("button", { name: "隐藏密码", exact: true }).click();
    check(
      "Administrator password eye hides it again",
      (await page.locator("#adminPassword").getAttribute("type")) ===
        "password",
    );
    await page.setViewportSize({width:390,height:844});
    check('Administrator login fits a phone viewport',await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    if(process.env.CAPTURE_DIR)await page.screenshot({path:path.join(process.env.CAPTURE_DIR,'admin-login-fixed.png')});
    check("No browser runtime errors", errors.length === 0);
  } finally {
    await browser.close();
  }
})()
  .catch((e) => {
    console.error(e);
    process.exitCode = 1;
  })
  .finally(() => server.close());
