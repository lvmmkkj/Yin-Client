import { launch } from "./running";
import { api, type InstanceView } from "./bridge";

/** Texto legível para qualquer erro lançado pelo Rust ou pela ponte. */
export function errorText(error: unknown): string {
  if (error instanceof Error) {
    return error.message;
  }
  if (typeof error === "string") {
    return error;
  }
  return "Erro inesperado.";
}

/** Formata minutos como "3 h 12 min" ou "45 min". */
export function formatPlaytime(minutes: number): string {
  if (minutes < 60) {
    return `${minutes} min`;
  }
  return `${Math.floor(minutes / 60)} h ${minutes % 60} min`;
}

/** Data relativa curta em português. */
export function formatLastPlayed(at: number | null): string {
  if (at === null) {
    return "Nunca jogada";
  }
  const diff = Date.now() - at;
  const hours = Math.floor(diff / 3_600_000);
  if (hours < 1) {
    return "Há pouco";
  }
  if (hours < 24) {
    return `Há ${hours} h`;
  }
  return `Há ${Math.floor(hours / 24)} dia(s)`;
}

export const LOADER_LABEL: Record<InstanceView["loader"], string> = {
  vanilla: "Vanilla",
  forge: "Forge",
  fabric: "Fabric",
  neoforge: "NeoForge",
  quilt: "Quilt",
};

/** Nome do perfil nas listas; a versão só entra se o nome ainda não a disser. */
export function instanceLabel(i: InstanceView): string {
  return i.name.includes(i.minecraftVersion) ? i.name : `${i.name} (${i.minecraftVersion})`;
}

/** Cor estável por versão, para cada uma ter identidade própria. */
export function versionHue(version: string): number {
  let hash = 0;
  for (const ch of version) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return 180 + (hash % 160);
}

/** Joga com a primeira conta válida. Devolve o aviso a mostrar, ou null se não há conta. */
export async function playWithDefaultAccount(instance: InstanceView): Promise<string | null> {
  const account = (await api.listAccounts()).find((a) => a.ownsGame !== false);
  if (!account) return null;
  const result = await launch(instance.id, () => api.play(instance.id, account.uuid));
  return result.notes.join(" ") || `${instance.name} iniciada com ${account.username}.`;
}
