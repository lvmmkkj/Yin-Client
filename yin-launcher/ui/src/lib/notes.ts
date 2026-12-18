/** Trecho de texto com ou sem negrito. Nada do que vem do GitHub é tratado como HTML. */
export type Inline = { text: string; bold: boolean }[];
export type Block = { kind: "h" | "p"; parts: Inline } | { kind: "ul"; items: Inline[] };

/** Negrito e links do Markdown viram texto. */
export function inline(text: string): Inline {
  return text.replace(/\[([^\]]*)\]\([^)]*\)/g, "$1").replace(/`/g, "").split("**")
    .map((part, i) => ({ text: part, bold: i % 2 === 1 }));
}

export function blocks(body: string): Block[] {
  const out: Block[] = [];
  let items: Inline[] = [];
  const flush = () => {
    if (items.length) out.push({ kind: "ul", items });
    items = [];
  };
  // Linhas quebradas à mão dentro de um item voltam a ser uma só.
  for (const line of body.replace(/\r/g, "").replace(/\n[ \t]+(?=[^\s*-])/g, " ").split("\n")) {
    const item = /^\s*[-*]\s+(.*)/.exec(line);
    const heading = /^#{1,6}\s*(.*)/.exec(line);
    if (item) {
      items.push(inline(item[1]!));
      continue;
    }
    flush();
    if (heading) out.push({ kind: "h", parts: inline(heading[1]!) });
    else if (line.trim()) out.push({ kind: "p", parts: inline(line) });
  }
  flush();
  return out;
}
