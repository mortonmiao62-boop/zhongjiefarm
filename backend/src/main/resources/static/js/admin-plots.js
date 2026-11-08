(function () {
  var page = 1,
    listVersion = 0,
    editVersion = 0,
    searchVersion = 0,
    current = null,
    map = null,
    marker = null,
    sdkPromise = null;
  var modal = document.getElementById("plotModal");
  var message = document.getElementById("plotMessage");
  var locationMessage = document.getElementById("locationMessage");
  function escapeHtml(value) {
    return String(value == null ? "" : value).replace(/[&<>"']/g, function (c) {
      return {
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;",
      }[c];
    });
  }
  async function request(url, options) {
    var response = await fetch(url, options),
      data;
    try {
      data = await response.json();
    } catch (_) {
      throw new Error("返回内容异常，请刷新后重试");
    }
    if (!response.ok || data.code !== 200)
      throw new Error(data.msg || "操作失败，请重试");
    return data;
  }
  async function load(target) {
    page = target || 1;
    var version = ++listVersion;
    try {
      var data = await request(
        "/web/plot/page?pageNum=" +
          page +
          "&pageSize=10&showcaseOnly=false&plotCode=" +
          encodeURIComponent(document.getElementById("aplotKw").value),
      );
      if (version !== listVersion) return;
      var pages = Math.max(1, Math.ceil((data.total || 0) / 10));
      if (page > pages) return load(pages);
      document.getElementById("aplotTbody").innerHTML =
        (data.farmData || [])
          .map(function (plot) {
            var owner =
              plot.farmerName ||
              (plot.farmerId > 0 ? "关联用户不存在" : "未关联用户（历史）");
            var crop =
              plot.cropName || (plot.cropId ? "需用户核对作物" : "休耕地");
            var kind = /番茄|西红柿/.test(crop)
              ? "tomato"
              : /小麦/.test(crop)
                ? "wheat"
                : /玉米/.test(crop)
                  ? "corn"
                  : "fallow";
            var status =
              plot.plotStatus === 1 && plot.cropId
                ? plot.cropName
                  ? "种植中"
                  : "待核对"
                : "休耕";
            return (
              '<tr><td><strong class="ad-cell-title">' +
              escapeHtml(plot.plotCode) +
              '</strong><small class="ad-cell-note">地块 #' +
              Number(plot.plotId) +
              "</small></td>" +
              '<td><strong class="ad-area">' +
              escapeHtml(plot.plotArea) +
              '</strong><small class="ad-unit">亩</small></td><td>' +
              escapeHtml(owner) +
              (plot.farmerId > 0
                ? '<small class="ad-cell-note">用户 #' +
                  Number(plot.farmerId) +
                  "</small>"
                : "") +
              "</td>" +
              '<td><span class="ad-crop" data-crop="' +
              kind +
              '"><i aria-hidden="true"></i>' +
              escapeHtml(crop) +
              "</span></td><td>" +
              escapeHtml(plot.soilType || "待补充") +
              '</td><td><span class="fj-badge ' +
              (status === "种植中" ? "fj-badge-green" : "fj-badge-gray") +
              '">' +
              status +
              '</span></td><td class="ad-date">' +
              FARM.formatDate(plot.createTime) +
              "</td>" +
              '<td><div class="ad-row-actions"><button class="btn-ad-ghost btn-sm" data-edit="' +
              Number(plot.plotId) +
              '">核对位置</button><button class="btn-ad-danger btn-sm" data-delete="' +
              Number(plot.plotId) +
              '">删除</button></div></td></tr>'
            );
          })
          .join("") ||
        '<tr><td colspan="8" class="text-center text-muted py-4">暂无田块记录</td></tr>';
      var buttons =
        '<span class="ad-list-count">共 ' +
        Number(data.total || 0) +
        " 块地</span>";
      for (var i = 1; i <= pages; i++)
        buttons +=
          '<button class="' +
          (i === page ? "on" : "") +
          '" data-page="' +
          i +
          '">' +
          i +
          "</button>";
      document.getElementById("aplotPager").innerHTML = buttons;
      message.textContent = "";
    } catch (e) {
      if (version === listVersion) message.textContent = e.message;
    }
  }
  function coordinates() {
    var lngText = document.getElementById("plotLng").value,
      latText = document.getElementById("plotLat").value;
    if (!lngText || !latText) return null;
    var lng = Number(lngText),
      lat = Number(latText);
    return Number.isFinite(lng) &&
      Number.isFinite(lat) &&
      Math.abs(lng) <= 180 &&
      Math.abs(lat) <= 90
      ? [lng, lat]
      : null;
  }
  function setPoint(lng, lat) {
    document.getElementById("plotLng").value = Number(lng).toFixed(6);
    document.getElementById("plotLat").value = Number(lat).toFixed(6);
    if (map && window.AMap) {
      if (marker) map.remove(marker);
      marker = new AMap.Marker({ position: [lng, lat] });
      map.add(marker);
      map.setZoomAndCenter(13, [lng, lat]);
    }
  }
  function unavailableMap() {
    var box = document.getElementById("plotMap");
    box.classList.remove("ready");
    box.textContent = "地图预览未加载。地点搜索、当前位置与手动坐标仍可使用。";
  }
  async function loadSdk() {
    if (window.AMap) return true;
    if (sdkPromise) return sdkPromise;
    sdkPromise = (async function () {
      try {
        var config = (await request("/web/plot/map-config")).farmData;
        if (!config || !config.key) return false;
        if (config.securityCode)
          window._AMapSecurityConfig = { securityJsCode: config.securityCode };
        return await new Promise(function (resolve) {
          var script = document.createElement("script"),
            settled = false;
          function finish(value) {
            if (!settled) {
              settled = true;
              clearTimeout(timer);
              resolve(value);
            }
          }
          var timer = setTimeout(function () {
            finish(false);
          }, 6000);
          script.onload = function () {
            finish(!!window.AMap);
          };
          script.onerror = function () {
            finish(false);
          };
          script.src =
            "https://webapi.amap.com/maps?v=2.0&key=" +
            encodeURIComponent(config.key);
          document.head.appendChild(script);
        });
      } catch (_) {
        return false;
      }
    })();
    return sdkPromise;
  }
  modal.addEventListener("shown.bs.modal", async function () {
    var version = editVersion;
    unavailableMap();
    if (
      !(await loadSdk()) ||
      version !== editVersion ||
      !modal.classList.contains("show")
    )
      return;
    var box = document.getElementById("plotMap");
    box.textContent = "";
    box.classList.add("ready");
    try {
      map = new AMap.Map("plotMap", {
        zoom: 13,
        center: coordinates() || [119.16, 36.71],
      });
      var point = coordinates();
      if (point) setPoint(point[0], point[1]);
      map.on("click", function (event) {
        setPoint(event.lnglat.getLng(), event.lnglat.getLat());
      });
    } catch (_) {
      unavailableMap();
    }
  });
  modal.addEventListener("hidden.bs.modal", function () {
    editVersion++;
    searchVersion++;
    current = null;
    if (map) map.destroy();
    map = null;
    marker = null;
  });
  async function edit(id) {
    var version = ++editVersion;
    try {
      var plot = (await request("/web/plot/" + id)).farmData;
      if (version !== editVersion) return;
      current = plot;
      document.getElementById("plotIdentity").textContent =
        plot.plotCode +
        " · " +
        (plot.farmerName ||
          (plot.farmerId > 0 ? "用户 #" + plot.farmerId : "未关联用户")) +
        " · " +
        (plot.cropName || (plot.cropId ? "作物需核对" : "休耕地"));
      document.getElementById("plotLng").value =
        plot.plotLng == null ? "" : plot.plotLng;
      document.getElementById("plotLat").value =
        plot.plotLat == null ? "" : plot.plotLat;
      document.getElementById("placeQuery").value = "";
      document.getElementById("placeResults").replaceChildren();
      locationMessage.textContent = "";
      bootstrap.Modal.getOrCreateInstance(modal).show();
    } catch (e) {
      message.textContent = e.message;
    }
  }
  document.getElementById("placeSearch").onclick = async function () {
    var query = document.getElementById("placeQuery").value.trim(),
      version = ++searchVersion,
      editing = editVersion;
    if (query.length < 2) {
      locationMessage.textContent = "请填写至少两个字的地区名称";
      return;
    }
    locationMessage.textContent = "正在搜索地点…";
    document.getElementById("placeResults").replaceChildren();
    try {
      var rows =
        (await request("/web/plot/locations?q=" + encodeURIComponent(query)))
          .farmData || [];
      if (version !== searchVersion || editing !== editVersion) return;
      locationMessage.textContent = rows.length
        ? "请选择匹配地区，再核对实际农田坐标。"
        : "没有匹配地点，请尝试城市名称或手动填写坐标。";
      rows.forEach(function (row) {
        var button = document.createElement("button");
        button.type = "button";
        button.className = "btn-ad-ghost";
        button.textContent = row.name + " · " + row.region;
        button.onclick = function () {
          setPoint(row.longitude, row.latitude);
          locationMessage.textContent = "已填入地区中心坐标，请核对后保存。";
        };
        document.getElementById("placeResults").appendChild(button);
      });
    } catch (e) {
      if (version === searchVersion && editing === editVersion)
        locationMessage.textContent = e.message;
    }
  };
  document
    .getElementById("placeQuery")
    .addEventListener("keydown", function (event) {
      if (event.key === "Enter") {
        event.preventDefault();
        document.getElementById("placeSearch").click();
      }
    });
  document.getElementById("locateHere").onclick = function () {
    var version = editVersion;
    if (!navigator.geolocation) {
      locationMessage.textContent = "浏览器不支持定位，请搜索地点或手动填写";
      return;
    }
    locationMessage.textContent = "正在获取当前位置…";
    navigator.geolocation.getCurrentPosition(
      function (position) {
        if (version !== editVersion) return;
        setPoint(position.coords.longitude, position.coords.latitude);
        locationMessage.textContent =
          "已填入当前位置，误差约 " +
          Math.round(position.coords.accuracy) +
          " 米，请核对。";
      },
      function () {
        if (version === editVersion)
          locationMessage.textContent =
            "未取得定位权限或当前位置；公网访问请使用HTTPS，也可搜索地点或手动填写。";
      },
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 60000 },
    );
  };
  document.getElementById("plotEditForm").onsubmit = async function (event) {
    event.preventDefault();
    var point = coordinates(),
      button = document.getElementById("plotSaveBtn"),
      version = editVersion;
    if (!current || !point) {
      locationMessage.textContent = "请填写有效的一组经纬度";
      return;
    }
    var id = current.plotId;
    button.disabled = true;
    try {
      await request("/web/plot/modify", {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          plotId: id,
          plotLng: point[0],
          plotLat: point[1],
        }),
      });
      if (version === editVersion) bootstrap.Modal.getInstance(modal).hide();
      await load(page);
      message.textContent = "位置已保存，后续天气查询会使用新坐标。";
    } catch (e) {
      if (version === editVersion) locationMessage.textContent = e.message;
    } finally {
      button.disabled = false;
    }
  };
  async function remove(id) {
    if (
      !confirm(
        "删除该田块及关联的农事、环境、预警、协助和分析记录？此操作无法撤销。",
      )
    )
      return;
    try {
      await request("/web/plot/remove/" + id, { method: "DELETE" });
      await load(page);
      message.textContent = "田块已删除，用户端刷新后同步。";
    } catch (e) {
      message.textContent = e.message;
    }
  }
  document.getElementById("aplotTbody").onclick = function (event) {
    var button = event.target.closest("button");
    if (!button) return;
    if (button.dataset.edit) void edit(Number(button.dataset.edit));
    if (button.dataset.delete) void remove(Number(button.dataset.delete));
  };
  document.getElementById("aplotPager").onclick = function (event) {
    var button = event.target.closest("[data-page]");
    if (button) void load(Number(button.dataset.page));
  };
  document.getElementById("aplotKw").addEventListener("input", function () {
    void load(1);
  });
  window.addEventListener("focus", function () {
    if (!modal.classList.contains("show")) void load(page);
  });
  void load(1);
})();
