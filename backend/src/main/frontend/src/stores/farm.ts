import { defineStore } from "pinia";
import { computed, ref, onScopeDispose } from "vue";
import { http } from "../api/client";
import { useUserStore } from "./user";

export interface Plot {
  plotId: number;
  plotCode: string;
  plotArea: number;
  cropId: number;
  soilType: string;
  plotStatus: number;
}
export interface Crop {
  cropId: number;
  cropName: string;
}
export interface Reading {
  plotId?: number;
  weatherId?: number;
  dataSource?: string;
  sourceInfo?: string;
  createTime?: string;
  simTime: string;
  temperature: number | null;
  humidity: number | null;
  lightVal: number | null;
  rainfall: number | null;
}
export interface Warning {
  dealTime?: string;
  dealRemark?: string;
  environmentSource?: string;
  observedAt?: string;
  warnId: number;
  plotId: number;
  warnKind: string;
  dealFlag: number;
  farmerAck?: number;
  realVal: number;
  triggerVal: number;
}
const samplePlots: Plot[] = [
  {
    plotId: 1,
    plotCode: "01 · 南边的番茄田",
    plotArea: 2.4,
    cropId: 1,
    soilType: "壤土",
    plotStatus: 1,
  },
  {
    plotId: 2,
    plotCode: "02 · 河畔小麦田",
    plotArea: 5.6,
    cropId: 2,
    soilType: "砂壤土",
    plotStatus: 1,
  },
  {
    plotId: 3,
    plotCode: "03 · 东侧玉米田",
    plotArea: 4.2,
    cropId: 3,
    soilType: "壤土",
    plotStatus: 1,
  },
];

export const useFarmStore = defineStore("farm", () => {
  const freshnessNow = ref(Date.now());
  const freshnessTimer = setInterval(() => {
    freshnessNow.value = Date.now();
  }, 60000);
  onScopeDispose(() => clearInterval(freshnessTimer));
  const user = useUserStore();
  const warningRefreshing = ref(false),
    warningError = ref("");
  async function refreshWarnings() {
    const fid = user.farmer?.farmerId;
    if (!fid || warningRefreshing.value) return;
    warningRefreshing.value = true;
    warningError.value = "";
    try {
      const rows = await http.get<Warning[]>(`/wxapi/warn/my/${fid}`);
      if (user.farmer?.farmerId === fid) warnings.value = rows || [];
    } catch (e) {
      if (user.farmer?.farmerId === fid)
        warningError.value = (e as Error).message;
    } finally {
      warningRefreshing.value = false;
    }
  }
  async function ackWarning(id: number) {
    await http.put(`/wxapi/warn/ack/${id}`);
    const target = warnings.value.find((w) => w.warnId === id);
    if (target) target.farmerAck = 1;
  }
  const plots = ref<Plot[]>([]),
    crops = ref<Crop[]>([]),
    warnings = ref<Warning[]>([]);
  const readings = ref<Reading[]>([]),
    selectedId = ref<number | null>(null);
  const loading = ref(false),
    error = ref(""),
    readingError = ref("");
  const demo = computed(() => !user.farmer);
  const selected = computed(() =>
    plots.value.find((p) => p.plotId === selectedId.value),
  );
  const latest = computed(
    () =>
      readings.value
        .slice()
        .sort(
          (a, b) =>
            new Date(a.createTime || a.simTime).getTime() -
              new Date(b.createTime || b.simTime).getTime() ||
            (a.weatherId || 0) - (b.weatherId || 0),
        )
        .slice(-1)[0],
  );
  const pending = computed(() =>
    warnings.value.filter(
      (w) =>
        w.farmerAck !== 1 &&
        w.dealFlag !== 3 &&
        (demo.value ||
          (w.environmentSource === "weather_api" &&
            w.warnKind.endsWith("（参考）") &&
            w.observedAt &&
            freshnessNow.value - new Date(w.observedAt).getTime() <= 10800000 &&
            new Date(w.observedAt).getTime() <= freshnessNow.value + 300000)),
    ),
  );
  const unverifiedWarnings = computed(() =>
    warnings.value.filter(
      (w) => w.farmerAck !== 1 && w.dealFlag !== 3 && !pending.value.includes(w),
    ),
  );
  const area = computed(() =>
    plots.value.reduce((sum, p) => sum + Number(p.plotArea), 0).toFixed(1),
  );
  let requestVersion = 0;
  let loadVersion = 0;
  let loadedFarmerId: number | null | undefined;
  let excludedCropIds = new Set<number>();
  let refreshingPlots = false;
  async function refreshPlots() {
    const fid = user.farmer?.farmerId;
    if (!fid || loading.value || refreshingPlots) return;
    refreshingPlots = true;
    try {
      const fresh = await http.get<Plot[]>(`/wxapi/plot/my/${fid}`);
      if (user.farmer?.farmerId !== fid) return;
      const rows = (fresh || []).filter(
        (p) =>
          !(p.plotId === 5 && p.plotCode === "LP-WF-005") &&
          !excludedCropIds.has(p.cropId),
      );
      if (JSON.stringify(rows) !== JSON.stringify(plots.value)) {
        plots.value = rows;
        if (!rows.some((p) => p.plotId === selectedId.value)) {
          if (rows.length) await select(rows[0].plotId);
          else {
            selectedId.value = null;
            readings.value = [];
          }
        } else if (selectedId.value != null) await select(selectedId.value);
      }
    } catch {
      /* A failed background refresh retains the last confirmed field list. */
    } finally {
      refreshingPlots = false;
    }
  }
  function cropName(id: number) {
    return crops.value.find((c) => c.cropId === id)?.cropName || "未设置作物";
  }
  async function select(id: number) {
    selectedId.value = id;
    const version = ++requestVersion;
    readings.value = [];
    readingError.value = "";
    if (demo.value) {
      readings.value = Array.from({ length: 24 }, (_, hour) => ({
        simTime: new Date(Date.now() - (23 - hour) * 3600000).toISOString(),
        dataSource: "simulated",
        sourceInfo: JSON.stringify({
          temperature: "simulated",
          humidity: "simulated",
          lightVal: "simulated",
          rainfall: "missing",
          reason: "前端演示样本，不参与真实预警",
        }),
        temperature: +(19 + Math.sin((hour - 6) / 4) * 5 + id).toFixed(1),
        humidity: +(59 + Math.cos(hour / 5) * 12 - id * 3).toFixed(1),
        lightVal: Math.max(0, Math.round(Math.sin((hour - 6) / 4) * 24000)),
        rainfall: null,
      }));
      return;
    }
    try {
      if (!user.farmer?.showcase) {
        try {
          await http.post(`/web/ai/fields/${id}/weather`, {});
        } catch (error) {
          if (version === requestVersion)
            readingError.value = (error as Error).message;
        }
      }
      if (version !== requestVersion) return;
      const data = await http.get<Reading[]>(`/wxapi/sim/trend/${id}?days=1`);
      if (version === requestVersion)
        readings.value = (data || [])
          .filter((row) => row.plotId == null || row.plotId === id)
          .slice()
          .sort(
            (a, b) =>
              new Date(a.simTime).getTime() - new Date(b.simTime).getTime(),
          );
    } catch {
      if (version === requestVersion)
        readingError.value = "环境记录暂时未能加载，请重试。";
    }
  }
  async function load() {
    const version = ++loadVersion;
    const fid = user.farmer?.farmerId ?? null,
      previousId = selectedId.value;
    loading.value = true;
    error.value = "";
    if (loadedFarmerId !== fid) {
      excludedCropIds = new Set();
      plots.value = [];
      crops.value = [];
      warnings.value = [];
      readings.value = [];
      selectedId.value = null;
    }
    loadedFarmerId = fid;
    ++requestVersion;
    try {
      if (demo.value) {
        plots.value = samplePlots.map((p) => ({ ...p }));
        crops.value = [
          { cropId: 1, cropName: "番茄" },
          { cropId: 2, cropName: "小麦" },
          { cropId: 3, cropName: "玉米" },
        ];
        warnings.value = [
          {
            warnId: 1,
            plotId: 1,
            warnKind: "空气湿度偏低",
            dealFlag: 0,
            realVal: 38,
            triggerVal: 45,
          },
        ];
      } else {
        const fid = user.farmer!.farmerId;
        const results = await Promise.allSettled([
          http.get<Plot[]>(`/wxapi/plot/my/${fid}`),
          http.get<Crop[]>("/web/crop/all"),
          http.get<Warning[]>(`/wxapi/warn/my/${fid}`),
        ]);
        if (version !== loadVersion) return;
        if (results[0].status === "rejected")
          throw new Error("地块数据加载失败");
        plots.value = (results[0].value || []).filter(
          (plot) => !(plot.plotId === 5 && plot.plotCode === "LP-WF-005"),
        );
        if (results[1].status === "fulfilled") {
          const catalog = results[1].value || [];
          const excluded = new Set(
            catalog.filter((c) => /黄瓜/.test(c.cropName)).map((c) => c.cropId),
          );
          excludedCropIds = excluded;
          plots.value = plots.value.filter(
            (plot) => !excluded.has(plot.cropId),
          );
          crops.value = catalog.filter((c) => !excluded.has(c.cropId));
        }
        if (results[2].status === "fulfilled")
          warnings.value = results[2].value || [];
        if (
          results[1].status === "rejected" ||
          results[2].status === "rejected"
        )
          error.value = "部分作物或预警信息暂时不可用。";
      }
      if (plots.value.length)
        await select(
          plots.value.some((p) => p.plotId === previousId)
            ? previousId!
            : plots.value[0].plotId,
        );
      else {
        selectedId.value = null;
        readings.value = [];
      }
    } catch (e) {
      if (version === loadVersion) error.value = (e as Error).message;
    } finally {
      if (version === loadVersion) loading.value = false;
    }
  }
  return {
    plots,
    crops,
    warnings,
    readings,
    selectedId,
    selected,
    latest,
    pending,
    freshnessNow,
    unverifiedWarnings,
    area,
    demo,
    loading,
    error,
    readingError,
    cropName,
    select,
    load,
    refreshWarnings,
    ackWarning,
    refreshPlots,
    warningRefreshing,
    warningError,
  };
});
