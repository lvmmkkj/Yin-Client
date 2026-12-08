import { memo, useId, type ReactNode } from "react";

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
export const SceneArt = memo(function SceneArt({ seed, hue }: { seed: number; hue: number }) {
  const id = useId();
  const next = random(seed);
  const stars = Array.from({ length: 46 }, () => [next() * 800, next() * 130, next() * 2 + 1] as const);
  const far = ridge(next, 140, 36, 20);
  const mid = ridge(next, 172, 30, 16);
  const near = ridge(next, 204, 18, 16);
  const moonX = 520 + next() * 200;
  const trees = near.tops.filter(() => next() < 0.14);
  return (
    <svg className="scene" viewBox="0 0 800 240" preserveAspectRatio="xMidYMax slice" aria-hidden>
      <defs>
        <linearGradient id={id} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor={`hsl(${hue} 55% 11%)`} />
          <stop offset="1" stopColor={`hsl(${(hue + 40) % 360} 62% 36%)`} />
        </linearGradient>
      </defs>
      <rect width="800" height="240" fill={`url(#${id})`} />
      {stars.map(([x, y, size], i) => <rect key={i} x={x} y={y} width={size} height={size} fill="#fff" opacity={0.25 + (i % 4) * 0.17} />)}
      <rect x={moonX - 8} y="28" width="48" height="48" fill="#fff" opacity="0.08" />
      <rect x={moonX} y="36" width="32" height="32" fill="#f4f1ff" />
      <rect x={moonX + 8} y="44" width="8" height="8" fill="#cfc8ee" />
      <path d={far.path} fill={`hsl(${hue} 42% 27%)`} />
      <path d={mid.path} fill={`hsl(${hue} 45% 18%)`} />
      <path d={near.path} fill={`hsl(${hue} 45% 10%)`} />
      {mid.tops.map(([x, y]) => <rect key={x} x={x} y={y} width="16" height="4" fill={`hsl(${hue} 60% 42%)`} opacity="0.55" />)}
      {trees.map(([x, y]) => (
        <g key={x} fill={`hsl(${hue} 48% 8%)`}>
          <rect x={x + 5} y={y - 24} width="6" height="24" />
          <rect x={x - 5} y={y - 38} width="26" height="16" />
          <rect x={x + 1} y={y - 48} width="14" height="10" />
        </g>
      ))}
    </svg>
  );
});

/** Cabeçalho de cada seção, com a paisagem ou uma foto do client ao fundo. */
export function Banner({ title, text, hue, seed, image, children }: {
  title: string;
  text?: string;
  hue: number;
  seed: number;
  image?: string;
  children?: ReactNode;
}) {
  return (
    <header className="banner">
      <SceneArt seed={seed} hue={hue} />
      {image && <img className="banner-shot" src={image} alt="" />}
      <div className="banner-text">
        <h1>{title}</h1>
        {text && <p>{text}</p>}
      </div>
      {children && <div className="banner-actions">{children}</div>}
    </header>
  );
}
