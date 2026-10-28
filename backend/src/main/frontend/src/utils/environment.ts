import type { Reading } from "../stores/farm";
export interface WeatherMetadata {
  provider?: string;
  location?: string;
  timeVerified?: boolean;
  reason?: string;
  fetchedAt?: number;
  temperature?: string;
  humidity?: string;
  lightVal?: string;
  rainfall?: string;
}
export function weatherMetadata(reading?: Reading): WeatherMetadata {
  try {
    return reading?.sourceInfo ? JSON.parse(reading.sourceInfo) : {};
  } catch {
    return {};
  }
}
const labels: Record<string, string> = {
  weather_api: "区域天气接口",
  simulated: "演示模拟",
  estimated: "估算值",
  missing: "未提供",
  legacy_unknown: "历史来源未核实",
  unavailable: "本次未取得观测值",
};
export function weatherSource(reading?: Reading) {
  return reading
    ? labels[reading.dataSource || "legacy_unknown"] || "来源未核实"
    : "暂无环境记录";
}
export function metricSource(
  reading: Reading | undefined,
  metric: "temperature" | "humidity" | "lightVal" | "rainfall",
) {
  if (!reading || reading[metric] == null) return "未提供";
  const source = weatherMetadata(reading)[metric];
  return (
    labels[source || ""] ||
    (reading.dataSource === "simulated" ? "演示模拟" : "来源未核实")
  );
}
export function observationAge(reading?: Reading, now = Date.now()) {
  if (!reading || reading.dataSource !== "weather_api") return "";
  if (!weatherMetadata(reading).timeVerified)
    return "接口未提供有效观测时间，不能视为实时值";
  const age = now - new Date(reading.simTime).getTime();
  return !Number.isFinite(age) || age < -300000
    ? "观测时间异常"
    : age > 10800000
      ? "观测值已超过3小时，请先刷新核实"
      : "";
}
