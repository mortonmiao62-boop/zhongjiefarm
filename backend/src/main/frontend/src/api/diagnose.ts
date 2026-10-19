import { http } from "./client";

/** 拍照识病（多模态） */
export async function diagnose(imageBase64: string): Promise<string> {
  return http.post<string>("/web/ai/diagnose", { imageBase64 });
}
