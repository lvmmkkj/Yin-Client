// Copia o Node.js desta máquina para dentro do app: quem instala o launcher não precisa ter o Node.
import { copyFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const alvo = join(dirname(fileURLToPath(import.meta.url)), "..", "src-tauri", "node");
mkdirSync(alvo, { recursive: true });
copyFileSync(process.execPath, join(alvo, "node.exe"));
console.log(`Node ${process.version} copiado para o app`);
