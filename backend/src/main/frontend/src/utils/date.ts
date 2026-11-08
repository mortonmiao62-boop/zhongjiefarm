const formatter = new Intl.DateTimeFormat("zh-CN", {
  timeZone: "Asia/Shanghai",
  month: "long",
  day: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

export function formatDate(
  value: string | number | Date | null | undefined,
): string {
  if (value == null || value === "") return "时间未填写";
  let input = value;
  if (
    typeof input === "string" &&
    /^\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}(:\d{2}(\.\d+)?)?$/.test(input)
  ) {
    input = input.replace(" ", "T") + "+08:00";
  }
  const date = input instanceof Date ? input : new Date(input);
  return Number.isNaN(date.getTime()) ? "时间未填写" : formatter.format(date);
}
