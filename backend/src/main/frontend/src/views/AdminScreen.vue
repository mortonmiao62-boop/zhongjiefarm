<script setup lang="ts">
import {
  computed,
  onMounted,
  onBeforeUnmount,
  ref,
  shallowRef,
  watch,
  nextTick,
} from "vue";
import Icon from "../components/Icon.vue";
import brandLogo from "../assets/brand/zhongjie-logo-optimized.png";
import AdminFieldDetail from "../components/AdminFieldDetail.vue";
import AdminAlertDialog from "../components/AdminAlertDialog.vue";
import type { FarmWorld, SceneField } from "../components/farmWorld";
import type { Reading } from "../stores/farm";
import {
  weatherSource,
  metricSource,
  observationAge,
} from "../utils/environment";
interface Field {
  id: number;
  name: string;
  area: number;
  status: number;
  cropId: number | null;
  cropName: string | null;
  soil: string | null;
  assigned: boolean;
  environment: Reading | null;
}
interface Snapshot {
  updatedAt: number;
  scope?: { crop: string; query: string };
  stats: {
    plots: number;
    area: number;
    planted: number;
    fallow: number;
    farmers: number;
    pendingOrders: number;
  };
  fields: Field[];
  fieldsLimited: boolean;
  crops: { name: string; plots: number; area: number }[];
  alerts: {
    id: number;
    plotId: number;
    plotName: string;
    kind: string;
    value: number;
    grade: number;
    time: string;
    state?: string;
    version?: number;
  }[];
  alertsLimited: boolean;
  trend: {
    time: string;
    temperature: number | null;
    humidity: number | null;
  }[];
  trendSource: string;
  records: { id: number; stage: string; plotName: string; time: string }[];
  agent: {
    available: boolean;
    total: number | null;
    running: number | null;
    needsInput: number | null;
    failed: number | null;
  };
}
const data = ref<Snapshot>(),
  loading = ref(false),
  error = ref(""),
  clock = ref(Date.now()),
  selectedId = ref<number>(),
  page = ref(0),
  hovered = ref<number | null>(null);
const stage = ref<HTMLElement>(),
  world = shallowRef<FarmWorld>(),
  sceneError = ref(""),
  sceneLoading = ref(true),
  flat = ref(false),
  orbit = ref(!matchMedia("(prefers-reduced-motion:reduce)").matches),
  full = ref(false),
  menu = ref<HTMLDialogElement>(),
  notice = ref("");
const metric = ref<"temperature" | "humidity">("temperature");
const allFields = ref<Field[]>([]);
const sceneLayer = ref<"overview" | "environment">("overview");
const detailPanel = ref<HTMLElement>();
const cropChoice = ref("all"),
  searchDraft = ref(""),
  activeCrop = ref("all"),
  activeQuery = ref("");
const alertState = ref("active"),
  followAlert = ref<Snapshot["alerts"][number]>();
const cropChoices = [
  ["all", "全部田块"],
  ["tomato", "番茄"],
  ["wheat", "小麦"],
  ["corn", "玉米"],
  ["fallow", "空地"],
];
const scopeText = computed(() => {
  const scope = data.value?.scope;
  return (
    (cropChoices.find(([key]) => key === (scope?.crop || "all"))?.[1] ||
      "全部田块") + (scope?.query ? " · " + scope.query : "")
  );
});
const filteredAlerts = computed(
  () =>
    data.value?.alerts.filter(
      (a) =>
        alertState.value === "all" ||
        (alertState.value === "processed"
          ? a.state === "resolved"
          : a.state !== "resolved"),
    ) || [],
);
const stateLabels: Record<string, string> = {
  waiting: "待核实",
  contacted: "已跟进",
  review: "待复查",
  resolved: "天气提醒已解除",
  processed: "已跟进（历史）",
};
let disposed = false,
  request = 0,
  controller: AbortController | undefined,
  poll: number | undefined,
  ticker: number | undefined,
  sceneKey = "";
const palette = ["#62d8b0", "#dbbb75", "#69afd0", "#9ba6d6", "#b4ce86"];
const pages = computed(() =>
  Math.max(1, Math.ceil(allFields.value.length / 6)),
);
const visibleFields = computed(() =>
  allFields.value.slice(page.value * 6, page.value * 6 + 6),
);
const selected = computed(() =>
  allFields.value.find((f) => f.id === selectedId.value),
);
const sceneFields = computed<SceneField[]>(() =>
  visibleFields.value.map((f, i) => ({
    key: f.id,
    name: f.name,
    crop: f.cropName || "",
    fallow: f.status !== 1,
    environment: sceneLayer.value === "environment",
    accent: sceneLayer.value === "environment" ? "#72b8cb" : undefined,
    badge:
      sceneLayer.value === "environment"
        ? f.environment && f.environment.dataSource !== "unavailable"
          ? `${number(f.environment.temperature, 1)}°C · ${number(f.environment.humidity)}% · ${f.environment.dataSource === "simulated" ? "模拟" : "天气参考"}`
          : "暂无可用环境记录"
        : undefined,
    warning: !!data.value?.alerts.some(
      (a) =>
        a.plotId === f.id &&
        a.state !== "resolved" &&
        clock.value - new Date(a.time).getTime() <= 10800000,
    ),
    position: { x: (i % 3) * 8.3 - 8.3, z: Math.floor(i / 3) * 8.3 - 4.7 },
  })),
);
const updated = computed(() =>
  data.value ? time(data.value.updatedAt) : "等待连接",
);
const stale = computed(
  () => !!data.value && clock.value - data.value.updatedAt > 90000,
);
const kpis = computed(() => [
  {
    label: "登记田块",
    value: data.value?.stats.plots,
    unit: "块",
    icon: "grid",
  },
  {
    label: "登记面积",
    value: data.value?.stats.area,
    unit: "亩",
    icon: "leaf",
  },
  {
    label: "种植中",
    value: data.value?.stats.planted,
    unit: "块",
    icon: "sun",
  },
  {
    label: "农户 · 全平台",
    value: data.value?.stats.farmers,
    unit: "人",
    icon: "user",
  },
  {
    label: "待办工单 · 全平台",
    value: data.value?.stats.pendingOrders,
    unit: "项",
    icon: "book",
  },
]);
const cropTotal = computed(
  () => data.value?.crops.reduce((n, c) => n + c.plots, 0) || 0,
);
const ring = computed(() => {
  if (!cropTotal.value) return "#233b33";
  let start = 0;
  return (
    "conic-gradient(" +
    data
      .value!.crops.map((c, i) => {
        const end = start + (c.plots / cropTotal.value) * 360;
        const part = `${palette[i % palette.length]} ${start}deg ${end}deg`;
        start = end;
        return part;
      })
      .join(",") +
    ")"
  );
});
const validTrend = computed(
  () =>
    data.value?.trend.filter(
      (row) =>
        row[metric.value] != null && Number.isFinite(Number(row[metric.value])),
    ) || [],
);
const range = computed(() => {
  const values = validTrend.value.map((r) => Number(r[metric.value]));
  if (!values.length) return { min: 0, max: 1 };
  const low = Math.min(...values),
    high = Math.max(...values),
    padding = Math.max(
      (high - low) * 0.2,
      metric.value === "temperature" ? 2 : 5,
    );
  return { min: Math.floor(low - padding), max: Math.ceil(high + padding) };
});
const segments = computed(() => {
  const rows = data.value?.trend || [];
  const result: { x: number; y: number }[][] = [];
  let current: { x: number; y: number }[] = [];
  let lastTime = 0;
  rows.forEach((row, index) => {
    const value = row[metric.value],
      at = new Date(row.time).getTime();
    if (
      value == null ||
      !Number.isFinite(Number(value)) ||
      (lastTime && at - lastTime > 7200000)
    ) {
      if (current.length) result.push(current);
      current = [];
    }
    if (value != null && Number.isFinite(Number(value))) {
      current.push({
        x: rows.length === 1 ? 350 : 30 + (index / (rows.length - 1)) * 650,
        y:
          125 -
          ((Number(value) - range.value.min) /
            (range.value.max - range.value.min)) *
            100,
      });
    }
    lastTime = at;
  });
  if (current.length) result.push(current);
  return result;
});
const management = [
  ["grid", "地块管理", "plots"],
  ["leaf", "作物目录", "crops"],
  ["user", "用户管理", "users"],
  ["clock", "预警记录", "warns"],
  ["book", "人工协助", "orders"],
  ["book", "农事记录", "growths"],
];
function number(value: number | null | undefined, digits = 0) {
  return value == null
    ? "—"
    : Number(value).toLocaleString("zh-CN", { maximumFractionDigits: digits });
}
function time(value: string | number | undefined, fullDate = false) {
  if (value == null) return "暂无时间";
  const d = new Date(value);
  return Number.isNaN(d.getTime())
    ? "时间待核实"
    : new Intl.DateTimeFormat("zh-CN", {
        timeZone: "Asia/Shanghai",
        ...(fullDate ? { month: "2-digit", day: "2-digit" } : {}),
        hour: "2-digit",
        minute: "2-digit",
        hour12: false,
      }).format(d);
}
function percent(value: number) {
  return data.value?.stats.plots
    ? Math.round((value / data.value.stats.plots) * 100)
    : 0;
}
function applyFilters() {
  activeCrop.value = cropChoice.value;
  activeQuery.value = searchDraft.value.trim();
  void load();
}
function resetFilters() {
  cropChoice.value = "all";
  searchDraft.value = "";
  applyFilters();
}
function choose(id: number) {
  orbit.value = false;
  selectedId.value = id;
  world.value?.select(id, true);
}
function focusAlert(id: number) {
  const index = allFields.value.findIndex((f) => f.id === id);
  if (index < 0) {
    notice.value = "田块不在已载入范围，请打开地块管理";
    return;
  }
  page.value = Math.floor(index / 6);
  choose(id);
}
function syncScene() {
  const key = JSON.stringify(sceneFields.value);
  if (key !== sceneKey) {
    world.value?.fields(sceneFields.value);
    sceneKey = key;
  }
  world.value?.select(selectedId.value ?? -2);
}
function changePage(delta: number) {
  page.value = Math.max(0, Math.min(pages.value - 1, page.value + delta));
  selectedId.value = visibleFields.value[0]?.id;
}
async function initScene() {
  sceneError.value = "";
  sceneLoading.value = true;
  try {
    const { createFarmWorld } = await import("../components/farmWorld");
    if (disposed || !stage.value) return;
    world.value?.dispose();
    world.value = createFarmWorld(
      stage.value,
      choose,
      () => {
        sceneError.value = "三维视图暂不可用";
        flat.value = true;
      },
      (id) => (hovered.value = id),
    );
    world.value.fields(sceneFields.value);
    sceneKey = JSON.stringify(sceneFields.value);
    world.value.select(selectedId.value ?? -2);
    world.value.motion(!matchMedia("(prefers-reduced-motion:reduce)").matches);
    world.value.ambient(orbit.value);
    world.value.active(!document.hidden);
  } catch {
    sceneError.value = "设备未能加载三维视图，可使用田块列表";
    flat.value = true;
  } finally {
    sceneLoading.value = false;
  }
}
async function load() {
  const version = ++request;
  controller?.abort();
  const activeController = new AbortController();
  controller = activeController;
  const timeout = window.setTimeout(() => activeController.abort(), 20000);
  loading.value = true;
  error.value = "";
  const requestedScope = { crop: activeCrop.value, query: activeQuery.value };
  const params = new URLSearchParams();
  if (requestedScope.crop !== "all") params.set("crop", requestedScope.crop);
  if (requestedScope.query) params.set("q", requestedScope.query);
  try {
    const requests = [
      fetch(
        "/web/admin/screen" + (params.size ? "?" + params.toString() : ""),
        {
          signal: activeController.signal,
          cache: "no-store",
        },
      ),
    ];
    if (params.size)
      requests.push(
        fetch("/web/admin/screen", {
          signal: activeController.signal,
          cache: "no-store",
        }),
      );
    const responses = await Promise.all(requests);
    const response = responses[0];
    if (version !== request || disposed) return;
    if (response.status === 401 || response.status === 403) {
      location.assign("/admin/login");
      return;
    }
    const result = await response.json();
    let sceneSnapshot: Snapshot | undefined;
    if (responses[1]) {
      const full = await responses[1].json();
      if (!responses[1].ok || full.code !== 200)
        throw new Error("完整场景读取失败");
      sceneSnapshot = full.farmData;
    }
    if (result.code === 401) {
      location.assign("/admin/login");
      return;
    }
    if (!response.ok || result.code !== 200)
      throw new Error(result.msg || "数据加载失败");
    if (version !== request || disposed) return;
    const next: Snapshot = result.farmData;
    next.scope = next.scope || requestedScope;
    const scopeChanged =
      JSON.stringify(next.scope) !== JSON.stringify(data.value?.scope);
    allFields.value = sceneSnapshot?.fields || next.fields;
    data.value = next;
    page.value = Math.min(page.value, pages.value - 1);
    if (scopeChanged && params.size && next.fields.length) {
      const id = next.fields[0]!.id;
      page.value = Math.floor(
        allFields.value.findIndex((f) => f.id === id) / 6,
      );
      await nextTick();
      if (version === request && !disposed) choose(id);
    } else if (!allFields.value.some((f) => f.id === selectedId.value))
      selectedId.value = allFields.value[0]?.id;
  } catch {
    if (version === request && !disposed)
      error.value = data.value
        ? "更新失败，保留上次结果"
        : "数据暂不可用，请重试";
  } finally {
    window.clearTimeout(timeout);
    if (version === request) loading.value = false;
  }
}
async function fullscreen() {
  try {
    if (document.fullscreenElement) await document.exitFullscreen();
    else await document.documentElement.requestFullscreen();
  } catch {
    notice.value = "浏览器未允许全屏，可使用 F11";
  }
}
function visibility() {
  world.value?.active(!document.hidden && !flat.value);
  if (
    !document.hidden &&
    !loading.value &&
    (!data.value || Date.now() - data.value.updatedAt > 30000)
  )
    void load();
}
function fullChanged() {
  full.value = !!document.fullscreenElement;
}
watch(sceneFields, syncScene);
watch(selectedId, async () => {
  world.value?.select(selectedId.value ?? -2);
  await nextTick();
  detailPanel.value?.scrollTo({ top: 0 });
});
watch(orbit, (value) => world.value?.ambient(value), { flush: "sync" });
watch(flat, (value) => world.value?.active(!value && !document.hidden));
onMounted(() => {
  void load();
  void initScene();
  poll = window.setInterval(() => {
    if (!document.hidden && !loading.value) void load();
  }, 30000);
  ticker = window.setInterval(() => (clock.value = Date.now()), 1000);
  document.addEventListener("visibilitychange", visibility);
  document.addEventListener("fullscreenchange", fullChanged);
});
onBeforeUnmount(() => {
  disposed = true;
  controller?.abort();
  clearInterval(poll);
  clearInterval(ticker);
  world.value?.dispose();
  document.removeEventListener("visibilitychange", visibility);
  document.removeEventListener("fullscreenchange", fullChanged);
});
</script>
<template>
  <div class="admin-screen">
    <header class="screen-header">
      <a class="screen-brand" href="/admin/index" aria-label="种界 · AI 农事助手管理中心"
        ><img
          :src="brandLogo"
          class="screen-brand-logo"
          alt="种界 ZHONGJIE"
          width="138"
          height="55"
      /></a>
      <div class="screen-heading">
        <h1>农田运行总览</h1>
        <span>数据可视化 · 示意农田</span>
      </div>
      <div class="screen-tools">
        <time>{{
          new Intl.DateTimeFormat("zh-CN", {
            timeZone: "Asia/Shanghai",
            month: "2-digit",
            day: "2-digit",
            hour: "2-digit",
            minute: "2-digit",
            second: "2-digit",
            hour12: false,
          }).format(clock)
        }}</time
        ><a class="screen-back" href="/admin/plots">返回管理后台</a
        ><button @click="menu?.showModal()">
          <Icon name="menu" :size="16" />管理功能</button
        ><button @click="fullscreen" :aria-pressed="full">
          {{ full ? "退出全屏" : "全屏" }}
        </button>
      </div>
    </header>
    <form
      class="screen-filters"
      aria-label="田块筛选"
      @submit.prevent="applyFilters"
    >
      <label
        >作物<select
          v-model="cropChoice"
          aria-label="筛选作物"
          @change="applyFilters"
        >
          <option v-for="[key, label] in cropChoices" :key="key" :value="key">
            {{ label }}
          </option>
        </select></label
      >
      <div class="screen-search">
        <Icon name="pin" :size="15" /><input
          v-model="searchDraft"
          maxlength="60"
          aria-label="搜索田块"
          placeholder="搜索田块名称"
        /><button type="submit">搜索</button>
      </div>
      <button
        v-if="activeCrop !== 'all' || activeQuery"
        type="button"
        class="filter-reset"
        @click="resetFilters"
      >
        清除
      </button>
      <span class="scope-caption"
        >{{ loading ? "读取范围…" : scopeText
        }}<small>{{
          data && !data.fields.length && allFields.length
            ? "当前范围没有匹配田块，保留完整场景"
            : "筛选后聚焦田块，保留完整场景"
        }}</small></span
      >
    </form>
    <div v-if="error || notice" class="screen-notice" role="status">
      {{ error || notice
      }}<button v-if="error" :disabled="loading" @click="load">重试</button
      ><button v-else @click="notice = ''">关闭</button>
    </div>
    <section class="screen-kpis" aria-label="农田统计">
      <article v-for="item in kpis" :key="item.label">
        <span class="kpi-icon"><Icon :name="item.icon" :size="21" /></span>
        <div>
          <span>{{ item.label }}</span
          ><strong
            >{{ number(item.value, item.unit === "亩" ? 1 : 0)
            }}<small>{{ item.unit }}</small></strong
          >
        </div>
        <i></i>
      </article>
    </section>
    <main class="screen-main">
      <aside class="screen-column">
        <section class="screen-panel crop-panel">
          <header>
            <h2>作物分布</h2>
            <span>种植田块</span>
          </header>
          <div class="crop-ring-wrap">
            <div class="crop-ring" :style="{ background: ring }">
              <div>
                <b>{{ data ? number(cropTotal) : "—" }}</b
                ><span>种植中 / 块</span>
              </div>
            </div>
          </div>
          <ul class="crop-legend">
            <li v-for="(crop, i) in data?.crops" :key="crop.name">
              <i :style="{ background: palette[i % palette.length] }"></i
              ><span>{{ crop.name }}</span
              ><b>{{ number(crop.plots) }}<small>块</small></b
              ><em>{{ number(crop.area, 1) }}亩</em>
            </li>
          </ul>
          <p v-if="data && !data.crops.length" class="screen-empty">
            暂无种植登记
          </p>
        </section>
        <section class="screen-panel land-panel">
          <header>
            <h2>田块状态</h2>
            <a href="/admin/plots">管理 ↗</a>
          </header>
          <template v-if="data"
            ><div class="land-status">
              <span
                >种植中<b>{{ data.stats.planted }} 块</b></span
              >
              <div>
                <i :style="{ width: percent(data.stats.planted) + '%' }"></i>
              </div>
            </div>
            <div class="land-status fallow">
              <span
                >休耕 / 空闲<b>{{ data.stats.fallow }} 块</b></span
              >
              <div>
                <i :style="{ width: percent(data.stats.fallow) + '%' }"></i>
              </div>
            </div>
            <p>
              登记面积 <strong>{{ number(data.stats.area, 1) }}</strong> 亩
            </p></template
          >
          <p v-else class="screen-empty">等待数据</p>
        </section>
      </aside>
      <section class="screen-panel scene-panel">
        <header>
          <h2><Icon name="grid" :size="17" />农田空间总览</h2>
          <div>
            <span class="screen-tag">示意布局</span
            ><button :aria-pressed="flat" @click="flat = !flat">
              {{ flat ? "3D视图" : "田块列表" }}
            </button>
          </div>
        </header>
        <div class="screen-world">
          <div
            ref="stage"
            class="screen-world-stage"
            @pointerdown="orbit = false"
            v-show="!flat"
          ></div>
          <div v-if="sceneLoading && !flat" class="scene-state" role="status">
            正在加载三维农田…
          </div>
          <div v-if="flat" class="screen-flat">
            <button
              v-for="field in visibleFields"
              :key="field.id"
              :class="{ selected: field.id === selectedId }"
              @click="choose(field.id)"
            >
              <Icon name="leaf" /><b>{{ field.name }}</b
              ><span>{{
                field.status === 1
                  ? field.cropName || "未登记作物"
                  : "休耕 / 空闲"
              }}</span
              ><small>{{ number(field.area, 1) }}亩</small>
            </button>
          </div>
          <div v-if="sceneError" class="screen-scene-error">
            {{ sceneError }}
            <button
              @click="
                flat = false;
                initScene();
              "
            >
              重试
            </button>
          </div>
          <div v-if="data && !allFields.length" class="scene-state">
            {{
              activeCrop !== "all" || activeQuery
                ? "当前范围没有匹配田块"
                : "暂无登记田块"
            }}
            <button
              v-if="activeCrop !== 'all' || activeQuery"
              @click="resetFilters"
            >
              清除筛选</button
            ><a v-else href="/admin/plots">添加田块 ↗</a>
          </div>
          <div v-if="!flat" class="screen-world-controls">
            <button
              @click="
                orbit = false;
                world?.zoom(1.15);
              "
            >
              −</button
            ><button
              @click="
                orbit = false;
                world?.zoom(0.87);
              "
            >
              ＋</button
            ><button
              @click="
                orbit = false;
                sceneLayer = 'overview';
                world?.overview();
              "
            >
              全景</button
            ><button
              @click="sceneLayer = 'environment'"
              :aria-pressed="sceneLayer === 'environment'"
            >
              环境</button
            ><button @click="orbit = !orbit" :aria-pressed="orbit">环绕</button>
          </div>
        </div>
        <footer>
          <span>{{
            hovered != null
              ? data?.fields.find((f) => f.id === hovered)?.name
              : selected?.name || "点击田块查看详情"
          }}</span>
          <div>
            <button :disabled="page === 0" @click="changePage(-1)">‹</button
            ><span>{{ page + 1 }} / {{ pages }}</span
            ><button :disabled="page === pages - 1" @click="changePage(1)">
              ›
            </button>
          </div>
          <small>{{
            data?.fieldsLimited
              ? "仅载入前300块田"
              : "拖动旋转 · Ctrl + 滚轮缩放"
          }}</small>
        </footer>
      </section>
      <aside class="screen-column">
        <section class="screen-panel alert-panel">
          <header>
            <h2>
              参考提醒
              <b>{{
                data
                  ? filteredAlerts.length + (data.alertsLimited ? "+" : "")
                  : "—"
              }}</b>
            </h2>
            <a href="/admin/warns">全部 ↗</a>
          </header>
          <div class="alert-filters">
            <span>近7天 · 天气参考</span
            ><select v-model="alertState" aria-label="提醒处理状态">
              <option value="active">待跟进</option>
              <option value="processed">天气提醒已解除</option>
              <option value="all">全部</option>
            </select>
          </div>
          <div class="alert-list">
            <div
              v-for="alert in filteredAlerts.slice(0, 8)"
              :key="alert.id"
              class="alert-row"
            >
              <button class="alert-jump" @click="focusAlert(alert.plotId)">
                <i></i>
                <div>
                  <b>{{ alert.kind }}</b
                  ><span
                    >{{ alert.plotName }} · {{ time(alert.time)
                    }}<small
                      v-if="clock - new Date(alert.time).getTime() > 10800000"
                    >
                      · 观测已过期</small
                    ></span
                  >
                </div>
                <em>{{ stateLabels[alert.state || "waiting"] }}</em>
              </button>
              <button
                class="alert-follow"
                :aria-label="'跟进' + alert.plotName"
                @click="followAlert = alert"
              >
                跟进
              </button>
            </div>
            <p v-if="filteredAlerts.length > 8" class="alert-more">
              显示前8条，可在预警管理查看其余记录
            </p>
            <div v-if="data && !filteredAlerts.length" class="screen-empty">
              <Icon name="check" :size="24" /><span>当前状态暂无提醒</span
              ><small>不代表已排除田间风险</small>
            </div>
          </div>
        </section>
        <section ref="detailPanel" class="screen-panel detail-panel">
          <header>
            <h2>田块详情</h2>
            <span v-if="selected">#{{ selected.id }}</span>
          </header>
          <template v-if="selected"
            ><h3>{{ selected.name }}</h3>
            <p>
              {{
                selected.status === 1
                  ? selected.cropName || "作物未登记"
                  : "休耕 / 空闲"
              }}<span>·</span>{{ number(selected.area, 1) }} 亩
            </p>
            <dl>
              <div>
                <dt>
                  气温
                  <small>{{
                    metricSource(
                      selected.environment || undefined,
                      "temperature",
                    )
                  }}</small>
                </dt>
                <dd>
                  {{ number(selected.environment?.temperature, 1)
                  }}<small>°C</small>
                </dd>
              </div>
              <div>
                <dt>
                  空气湿度
                  <small>{{
                    metricSource(selected.environment || undefined, "humidity")
                  }}</small>
                </dt>
                <dd>
                  {{ number(selected.environment?.humidity) }}<small>%</small>
                </dd>
              </div>
            </dl>
            <p class="environment-origin">
              {{ weatherSource(selected.environment || undefined)
              }}<br /><span>{{
                selected.environment
                  ? time(selected.environment.simTime, true)
                  : "暂无环境记录"
              }}</span>
            </p>
            <small v-if="selected.environment" class="environment-age">{{
              observationAge(selected.environment, clock)
            }}</small
            ><AdminFieldDetail
              :key="selected.id"
              :plot-id="selected.id"
              :updated-at="data?.updatedAt"
            /><a class="screen-detail-link" href="/admin/plots"
              >打开地块管理 ↗</a
            ></template
          >
          <p v-else class="screen-empty">选择田块查看</p>
        </section>
      </aside>
    </main>
    <section class="screen-bottom">
      <section class="screen-panel trend-panel">
        <header>
          <h2>
            {{
              data?.trendSource === "simulated"
                ? "展示环境趋势"
                : "区域环境参考"
            }}
          </h2>
          <div class="trend-switch">
            <button
              @click="metric = 'temperature'"
              :aria-pressed="metric === 'temperature'"
            >
              气温 °C</button
            ><button
              @click="metric = 'humidity'"
              :aria-pressed="metric === 'humidity'"
            >
              湿度 %
            </button>
          </div>
        </header>
        <div v-if="validTrend.length" class="trend-chart">
          <svg
            viewBox="0 0 700 150"
            preserveAspectRatio="none"
            role="img"
            :aria-label="
              metric === 'temperature'
                ? '近24小时气温参考趋势'
                : '近24小时空气湿度参考趋势'
            "
          >
            <line
              v-for="y in [25, 75, 125]"
              :key="y"
              x1="30"
              x2="680"
              :y1="y"
              :y2="y"
            />
            <text x="0" y="29">{{ range.max }}</text>
            <text x="0" y="129">{{ range.min }}</text>
            <g v-for="(segment, i) in segments" :key="i">
              <polyline
                :points="segment.map((p) => `${p.x},${p.y}`).join(' ')"
              />
              <circle
                v-for="(point, j) in segment"
                :key="j"
                :cx="point.x"
                :cy="point.y"
                r="2.6"
              />
            </g>
          </svg>
          <div class="trend-times">
            <span>{{ time(data?.trend[0]?.time) }}</span
            ><span>{{ time(data?.trend[data.trend.length - 1]?.time) }}</span>
          </div>
        </div>
        <p v-else class="screen-empty">暂无可用观测，缺失值不补零</p>
        <footer>
          <span>{{
            data?.trendSource === "simulated"
              ? "展示模拟 · 非田间实测"
              : data?.trendSource === "weather_api"
                ? "天气接口有效观测 · 按小时平均"
                : "等待有效观测"
          }}</span
          ><small>最近24小时</small>
        </footer>
      </section>
      <section class="screen-panel agent-panel">
        <header>
          <h2>Agent 运行</h2>
          <span>全平台 · 近7天</span>
        </header>
        <div class="agent-count">
          <strong>{{ number(data?.agent.total) }}</strong
          ><span>分析任务</span><Icon name="spark" :size="35" />
        </div>
        <div class="agent-breakdown">
          <div>
            <b>{{ number(data?.agent.running) }}</b
            ><span>分析中</span>
          </div>
          <div>
            <b>{{ number(data?.agent.needsInput) }}</b
            ><span>待补充</span>
          </div>
          <div>
            <b>{{ number(data?.agent.failed) }}</b
            ><span>失败</span>
          </div>
        </div>
        <small v-if="data && !data.agent.available">尚无任务统计表</small>
      </section>
      <section class="screen-panel activity-panel">
        <header>
          <h2>近期农事</h2>
        </header>
        <ol>
          <li v-for="record in data?.records.slice(0, 4)" :key="record.id">
            <i></i>
            <div>
              <b>{{ record.stage }}</b
              ><span>{{ record.plotName }}</span>
            </div>
            <time>{{ time(record.time, true) }}</time>
          </li>
        </ol>
        <p v-if="data && !data.records.length" class="screen-empty">
          暂无农事记录
        </p>
      </section>
    </section>
    <footer class="screen-footer">
      <span :class="{ offline: error || stale }"
        ><i></i
        >{{
          loading ? "更新中" : error || stale ? "数据待更新" : "30秒自动更新"
        }}</span
      ><span>更新于 {{ updated }}</span
      ><span>天气参考与展示模拟均有来源标识</span
      ><button :disabled="loading" @click="load">刷新数据</button>
    </footer>
    <dialog
      ref="menu"
      class="screen-menu"
      @click="$event.target === menu && menu?.close()"
    >
      <header>
        <div>
          <span>种界管理中心</span>
          <h2>管理功能</h2>
        </div>
        <button aria-label="关闭管理菜单" @click="menu?.close()">✕</button>
      </header>
      <nav>
        <a
          v-for="[icon, label, path] in management"
          :key="path"
          :href="'/admin/' + path"
          ><Icon :name="icon" /><span>{{ label }}</span
          ><b>↗</b></a
        >
      </nav>
      <footer>
        <a href="/ai/#/">农户端 ↗</a><a href="/admin/logout">退出登录</a>
      </footer>
    </dialog>
    <AdminAlertDialog
      v-if="followAlert"
      :key="followAlert.id"
      :alert="followAlert"
      @close="followAlert = undefined"
      @saved="load"
    />
  </div>
</template>
