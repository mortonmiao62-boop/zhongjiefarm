/** Administrator requests use only the administrator Session, never a farmer identity. */
export async function adminRequest<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const controller = new AbortController();
  const cancel = () => controller.abort();
  options.signal?.addEventListener("abort", cancel, { once: true });
  if (options.signal?.aborted) cancel();
  const timeout = window.setTimeout(cancel, 20000);
  try {
    const response = await fetch("/web/admin" + path, {
      ...options,
      signal: controller.signal,
      cache: "no-store",
    });
    if (response.status === 401 || response.status === 403) {
      location.assign("/admin/login");
      throw new Error("请重新登录管理员账号");
    }
    const result = await response.json();
    if (result.code === 401) {
      location.assign("/admin/login");
      throw new Error("请重新登录管理员账号");
    }
    if (!response.ok || result.code !== 200)
      throw new Error(result.msg || "请求失败，请重试");
    return result.farmData;
  } finally {
    clearTimeout(timeout);
    options.signal?.removeEventListener("abort", cancel);
  }
}
