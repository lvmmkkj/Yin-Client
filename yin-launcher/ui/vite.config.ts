import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// base "./" para o bundle funcionar dentro do WebView do Tauri (protocolo tauri://).
export default defineConfig({
  plugins: [react()],
  base: "./",
  build: { outDir: "dist", target: "es2022", sourcemap: false },
  server: { port: 5173, strictPort: true },
});
