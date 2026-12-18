<script lang="ts">
  /** Ícone do mod: a imagem do Modrinth, ou a inicial se não houver ou se falhar ao carregar. */
  let { url, title }: { url?: string | null; title: string } = $props();
  let failed = $state(false);
</script>

<div class="mod-icon" aria-hidden="true">
  {#if url && !failed}<img src={url} alt="" loading="lazy" onerror={() => (failed = true)} />{:else}{title.slice(0, 1).toUpperCase()}{/if}
</div>

<style>
  .mod-icon {
    width: 2.6rem; height: 2.6rem; flex-shrink: 0; border-radius: var(--r-sm); overflow: hidden;
    display: grid; place-items: center; background: var(--accent-soft); color: var(--accent); font-weight: 600;
  }
  img { width: 100%; height: 100%; object-fit: cover; }
</style>
