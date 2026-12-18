import { readFileSync } from "node:fs";
import { defineConfig } from "vite";
import { svelte } from "@sveltejs/vite-plugin-svelte";

// Versão do launcher (mesma do package.json) para mostrar na barra do título.
const { version } = JSON.parse(readFileSync(new URL("../package.json", import.meta.url), "utf8")) as { version: string };

// base "./" para o bundle funcionar dentro do WebView do Tauri (protocolo tauri://).
export default defineConfig({
  plugins: [svelte()],
  define: { __APP_VERSION__: JSON.stringify(version) },
  base: "./",
  build: { outDir: "dist", target: "es2022", sourcemap: false, cssCodeSplit: true },
  server: { port: 5173, strictPort: true },
});
