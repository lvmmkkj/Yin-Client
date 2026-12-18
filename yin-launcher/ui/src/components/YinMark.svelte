<script lang="ts">
  /** O yin-yang do Yin, desenhado aqui: as duas metades seguem as cores do tema. */
  let { size = "100%", spin = false }: { size?: string; spin?: boolean } = $props();
</script>

<svg class="yin" class:spin viewBox="0 0 200 200" style:width={size} style:height={size} aria-hidden="true">
  <circle cx="100" cy="100" r="98" fill="var(--yin-dark, #0b0b0c)" stroke="var(--yin-line, rgba(255,255,255,.18))" stroke-width="2" />
  <path d="M100 2a98 98 0 0 1 0 196a49 49 0 0 1 0-98a49 49 0 0 0 0-98z" fill="var(--yin-light, #f4f3ef)" />
  <circle cx="100" cy="51" r="14" fill="var(--yin-dark, #0b0b0c)" />
  <circle cx="100" cy="149" r="14" fill="var(--yin-eye, var(--accent))" />
</svg>

<style>
  .yin { display: block; flex-shrink: 0; }
  .spin { animation: turn 140s linear infinite; }
  @keyframes turn { to { transform: rotate(360deg); } }
  :global(:root[data-motion="reduced"]) .spin { animation: none; }
</style>
