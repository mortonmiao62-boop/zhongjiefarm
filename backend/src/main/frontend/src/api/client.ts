// 统一请求封装：对齐后端 FarmResponse{code,msg,farmData,total} 结构
export interface FarmResponse<T = unknown> {
  code: number;
  msg: string;
  farmData: T;
  total?: number | null;
}

export class ApiError extends Error {
  code: number;
  constructor(code: number, msg: string) {
    super(msg);
    this.code = code;
  }
}

async function request<T>(
  url: string,
  options: RequestInit = {},
  timeout = 90000,
): Promise<T> {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeout);
  let res: Response;
  try {
    res = await fetch(url, {
      headers: {
        "Content-Type": "application/json",
        ...(options.headers || {}),
      },
      ...options,
      signal: controller.signal,
    });
  } catch (e) {
    if (controller.signal.aborted)
      throw new ApiError(408, "请求超时，请稍后重试");
    throw new ApiError(503, "暂时无法连接服务，请检查后端是否启动");
  } finally {
    window.clearTimeout(timer);
  }

  let data: FarmResponse<T>;
  try {
    data = await res.json();
  } catch {
    throw new ApiError(res.status || 500, "网络异常，请稍后重试");
  }

  // 后端登录拦截器返回 HTTP 401 + 业务 code 可能也是 401
  if (res.status === 401 || data.code === 401) {
    throw new ApiError(401, data.msg || "请先登录");
  }
  if (data.code !== 200) {
    throw new ApiError(data.code, data.msg || "操作失败");
  }
  return data.farmData;
}

export const http = {
  delete<T>(url: string) {
    return request<T>(url, { method: "DELETE" }, 12000);
  },
  get<T>(url: string) {
    return request<T>(url, { method: "GET" }, 12000);
  },
  post<T>(url: string, body?: unknown) {
    return request<T>(url, {
      method: "POST",
      body: JSON.stringify(body ?? {}),
    });
  },
  put<T>(url: string, body?: unknown) {
    return request<T>(url, {
      method: "PUT",
      body: JSON.stringify(body ?? {}),
    });
  },
  // 登录接口用 @RequestParam，需要表单编码
  postForm<T>(url: string, params: Record<string, string>) {
    const body = new URLSearchParams(params);
    return request<T>(url, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body,
    });
  },
};
