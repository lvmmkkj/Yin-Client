<script lang="ts">
  import { scene } from "../lib/scene";

  let { seed, hue }: { seed: number; hue: number } = $props();
  const id = `sky-${Math.random().toString(36).slice(2)}`;
  const s = $derived(scene(seed));
</script>

<svg class="scene" viewBox="0 0 800 240" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
  <defs>
    <linearGradient {id} x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color={`hsl(${hue} 55% 11%)`} />
      <stop offset="1" stop-color={`hsl(${(hue + 40) % 360} 62% 36%)`} />
    </linearGradient>
  </defs>
  <rect width="800" height="240" fill={`url(#${id})`} />
  {#each s.stars as [x, y, size], i}<rect {x} {y} width={size} height={size} fill="#fff" opacity={0.25 + (i % 4) * 0.17} />{/each}
  <rect x={s.moonX - 8} y="28" width="48" height="48" fill="#fff" opacity="0.08" />
  <rect x={s.moonX} y="36" width="32" height="32" fill="#f4f1ff" />
  <rect x={s.moonX + 8} y="44" width="8" height="8" fill="#cfc8ee" />
  <path d={s.far.path} fill={`hsl(${hue} 42% 27%)`} />
  <path d={s.mid.path} fill={`hsl(${hue} 45% 18%)`} />
  <path d={s.near.path} fill={`hsl(${hue} 45% 10%)`} />
  {#each s.mid.tops as [x, y]}<rect {x} {y} width="16" height="4" fill={`hsl(${hue} 60% 42%)`} opacity="0.55" />{/each}
  {#each s.trees as [x, y]}
    <g fill={`hsl(${hue} 48% 8%)`}>
      <rect x={x + 5} y={y - 24} width="6" height="24" />
      <rect x={x - 5} y={y - 38} width="26" height="16" />
      <rect x={x + 1} y={y - 48} width="14" height="10" />
    </g>
  {/each}
</svg>

<style>
  .scene { position: absolute; inset: 0; width: 100%; height: 100%; }
</style>
