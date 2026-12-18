/** Gerador simples e repetível: a mesma semente desenha sempre a mesma paisagem. */
function random(seed: number) {
  let state = seed * 2654435761 || 1;
  return () => {
    state ^= state << 13;
    state ^= state >>> 17;
    state ^= state << 5;
    return (state >>> 0) / 4294967296;
  };
}

/** Morros em degraus de blocos, de uma ponta à outra. */
function ridge(next: () => number, base: number, swing: number, block: number): { path: string; tops: [number, number][] } {
  let y = base;
  let path = `M0 240V${y}`;
  const tops: [number, number][] = [];
  for (let x = 0; x < 800; x += block) {
    const step = Math.round((next() - 0.5) * 2.4);
    y = Math.max(base - swing, Math.min(base + swing, y + step * block));
    tops.push([x, y]);
    path += `V${y}H${x + block}`;
  }
  return { path: `${path}V240Z`, tops };
}

/** Paisagem noturna em blocos, desenhada aqui mesmo: nenhuma imagem de terceiros. */
export function scene(seed: number) {
  const next = random(seed);
  const stars = Array.from({ length: 46 }, () => [next() * 800, next() * 130, next() * 2 + 1] as const);
  const far = ridge(next, 140, 36, 20);
  const mid = ridge(next, 172, 30, 16);
  const near = ridge(next, 204, 18, 16);
  const moonX = 520 + next() * 200;
  const trees = near.tops.filter(() => next() < 0.14);
  return { stars, far, mid, near, moonX, trees };
}
