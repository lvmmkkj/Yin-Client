<script lang="ts">
  import { versionHue } from "../lib/util";

  /** Capa limpa de uma instância: gradiente pela versão e o número grande. */
  let { version, size = "md" }: { version: string; size?: "sm" | "md" } = $props();
  const hue = $derived(versionHue(version));
</script>

<div class="cover {size}" style:--h={hue} aria-hidden="true">
  <span>{version}</span>
</div>

<style>
  .cover {
    position: relative; overflow: hidden; display: flex; align-items: flex-end;
    background:
      radial-gradient(120% 90% at 100% 0%, hsl(var(--h) 80% 55% / 0.55), transparent 60%),
      radial-gradient(90% 80% at 0% 100%, hsl(calc(var(--h) + 50) 70% 40% / 0.45), transparent 65%),
      hsl(var(--h) 35% 12%);
  }
  .cover::after {
    content: ""; position: absolute; inset: 0;
    background-image: linear-gradient(rgba(255,255,255,.05) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,.05) 1px, transparent 1px);
    background-size: 16px 16px; mask-image: linear-gradient(180deg, #000, transparent 80%);
  }
  .md { height: 6.5rem; padding: var(--s-3) var(--s-4); }
  .md span { font-size: 1.7rem; }
  .sm { width: 3.4rem; height: 3.4rem; border-radius: var(--r-sm); justify-content: center; align-items: center; }
  .sm span { font-size: 0.72rem; }
  span { position: relative; z-index: 1; font-weight: 600; color: #fff; letter-spacing: -0.02em; text-shadow: 0 2px 12px rgba(0,0,0,.4); }
</style>
