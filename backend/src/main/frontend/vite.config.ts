import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

// 构建产物打进 Spring 的 static/ai/，同源部署（复用 Session Cookie，零 CORS）
export default defineConfig({
  plugins: [vue()],
  base: "/ai/",
  build: {
    outDir: "../resources/static/ai",
    emptyOutDir: true,
    rollupOptions: { input: { app: "index.html", admin: "admin-screen.html" } },
  },
  server: {
    proxy: {
      "/web": "http://localhost:8088",
      "/wxapi": "http://localhost:8088",
      "/uploads": "http://localhost:8088",
      "/register": "http://localhost:8088",
      "/css": "http://localhost:8088",
      "/js": "http://localhost:8088",
    },
  },
});
