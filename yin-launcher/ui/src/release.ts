/** Leitura simples das notas de versão e das mudanças que vêm do GitHub. Tudo vira texto, nunca HTML. */

export const longDate = (iso: string): string => {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "" : d.toLocaleDateString("pt-BR", { day: "numeric", month: "long", year: "numeric" });
};

export const monthName = (iso: string): string => {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "" : d.toLocaleDateString("pt-BR", { month: "long", year: "numeric" });
};

/** "hoje", "ontem" ou "há N dias". */
export function ago(iso: string, now: number = Date.now()): string {
  const time = new Date(iso).getTime();
  if (Number.isNaN(time)) return "";
  const days = Math.max(0, Math.floor((now - time) / 86_400_000));
  return days === 0 ? "hoje" : days === 1 ? "ontem" : `há ${days} dias`;
}

export const plain = (text: string): string => text.replace(/\[([^\]]*)\]\([^)]*\)/g, "$1").replace(/[`*]/g, "");

/** Os itens de lista das notas, separando o nome em negrito do resto. */
export function highlights(body: string): Array<{ title: string; text: string }> {
  const joined = body.replace(/\r/g, "").replace(/\n[ \t]+(?=[^\s*-])/g, " ");
  return joined.split("\n").flatMap((line) => {
    const item = /^\s*[-*]\s+(.*)/.exec(line)?.[1];
    if (!item) return [];
    const bold = /^\*\*(.+?)\*\*:?\s*(.*)/.exec(item);
    const text = plain(bold ? bold[2]! : item).replace(/^[:\-–]\s*/, "");
    return [{ title: bold ? plain(bold[1]!) : "", text }];
  });
}

/** Tira o nome do produto do começo da mensagem e diz se é correção ou novidade. */
export function change(message: string): { text: string; fix: boolean } {
  const text = message.replace(/^Yin Launcher:\s*/i, "");
  return { text: text.charAt(0).toUpperCase() + text.slice(1), fix: /^(corrig|corrij|corre[çc]|conserta|arruma)/i.test(text) };
}
