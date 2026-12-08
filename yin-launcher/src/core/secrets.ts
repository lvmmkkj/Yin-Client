import { spawn } from "node:child_process";

/**
 * Proteção de segredos em repouso. No Windows usa DPAPI (ProtectedData, escopo do
 * usuário atual): o arquivo só abre no mesmo usuário e na mesma máquina. Fora do
 * Windows não há proteção nativa aqui; o valor é guardado com o prefixo "plain:"
 * para que fique claro que não está cifrado.
 */

const PS_PROTECT = [
  "Add-Type -AssemblyName System.Security;",
  "$in = [Console]::In.ReadToEnd();",
  "$bytes = [Convert]::FromBase64String($in);",
  "$out = [Security.Cryptography.ProtectedData]::Protect($bytes, $null, 'CurrentUser');",
  "[Console]::Out.Write([Convert]::ToBase64String($out));",
].join(" ");

const PS_UNPROTECT = [
  "Add-Type -AssemblyName System.Security;",
  "$in = [Console]::In.ReadToEnd();",
  "$bytes = [Convert]::FromBase64String($in);",
  "$out = [Security.Cryptography.ProtectedData]::Unprotect($bytes, $null, 'CurrentUser');",
  "[Console]::Out.Write([Convert]::ToBase64String($out));",
].join(" ");

function runPowerShell(script: string, input: string): Promise<string> {
  return new Promise((resolve, reject) => {
    const child = spawn("powershell.exe", ["-NoProfile", "-NonInteractive", "-Command", script], {
      windowsHide: true,
      stdio: ["pipe", "pipe", "pipe"],
    });
    let out = "";
    let err = "";
    child.stdout.setEncoding("utf8");
    child.stderr.setEncoding("utf8");
    child.stdout.on("data", (d: string) => (out += d));
    child.stderr.on("data", (d: string) => (err += d));
    child.on("error", (e) => reject(new Error(`PowerShell indisponível: ${e.message}`)));
    child.on("close", (code) => {
      if (code === 0) {
        resolve(out.trim());
      } else {
        reject(new Error(`Falha ao proteger os dados (código ${code}): ${err.trim().slice(0, 200)}`));
      }
    });
    child.stdin.end(input);
  });
}

/** Cifra um texto. Devolve um valor com prefixo "dpapi:" ou "plain:". */
export async function protectSecret(plain: string): Promise<string> {
  if (process.platform !== "win32") {
    return `plain:${Buffer.from(plain, "utf8").toString("base64")}`;
  }
  const b64 = Buffer.from(plain, "utf8").toString("base64");
  return `dpapi:${await runPowerShell(PS_PROTECT, b64)}`;
}

/** Reverte `protectSecret`. Lança erro se o valor foi cifrado por outro usuário ou máquina. */
export async function unprotectSecret(value: string): Promise<string> {
  if (value.startsWith("plain:")) {
    return Buffer.from(value.slice("plain:".length), "base64").toString("utf8");
  }
  if (value.startsWith("dpapi:")) {
    if (process.platform !== "win32") {
      throw new Error("Este segredo foi protegido pelo Windows e não pode ser lido nesta plataforma.");
    }
    const b64 = await runPowerShell(PS_UNPROTECT, value.slice("dpapi:".length));
    return Buffer.from(b64, "base64").toString("utf8");
  }
  throw new Error("Formato de segredo desconhecido.");
}
