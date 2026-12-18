import { defineConfig } from "vite";
import { svelte } from "@sveltejs/vite-plugin-svelte";

// base "./" para o bundle funcionar dentro do WebView do Tauri (protocolo tauri://).
export default defineConfig({
  plugins: [svelte()],
  base: "./",
  build: { outDir: "dist", target: "es2022", sourcemap: false, cssCodeSplit: true },
  server: { port: 5173, strictPort: true },
});
