<script lang="ts">
  import { api, type InstanceView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { go } from "../lib/nav";
  import { chosenInstance, instances } from "../lib/play";
  import Icon from "../components/Icon.svelte";
  import PageHead from "../components/PageHead.svelte";
  import ModsPanel from "../components/ModsPanel.svelte";

  /** Mods em qualquer instância, sem precisar entrar em Configurar. */
  let { instanceId = "" }: { instanceId?: string } = $props();
  // svelte-ignore state_referenced_locally
  let selectedId = $state(instanceId || $chosenInstance);
  let error = $state<string | null>(null);

  $effect(() => {
    if (!selectedId && $instances?.length) selectedId = $instances[0]!.id;
  });
  const selected = $derived<InstanceView | undefined>($instances?.find((i) => i.id === selectedId));

  function refresh(updated: InstanceView): void {
    instances.update((list) => list?.map((i) => (i.id === updated.id ? updated : i)) ?? null);
    void api.listInstances().catch(() => undefined);
  }
</script>

<section class="stack">
  <PageHead title="Mods" text="Busque no Modrinth, instale, ative ou desative por instância." hue={180} seed={17}>
    {#if $instances && $instances.length > 0}
      <select class="pick" bind:value={selectedId} aria-label="Instância">
        {#each $instances as i (i.id)}<option value={i.id}>{i.name} · {i.minecraftVersion}</option>{/each}
      </select>
    {/if}
  </PageHead>

  {#if error}<p class="alert error">{error}</p>{/if}

  {#if $instances === null}
    <div class="skeleton" style="height:12rem"></div>
  {:else if $instances.length === 0}
    <div class="empty card">
      <div class="empty-icon"><Icon name="puzzle" /></div>
      <h2>Crie uma instância primeiro</h2>
      <p>Os mods ficam dentro de cada instância.</p>
      <button class="btn primary" onclick={() => go("new")}><Icon name="plus" /> Nova instância</button>
    </div>
  {:else if selected}
    {#key selected.id}
      <ModsPanel instance={selected} oninstance={refresh} onerror={(m) => (error = m ? errorText(m) : null)} />
    {/key}
  {/if}
</section>

<style>
  .pick { min-width: 14rem; background: rgba(0, 0, 0, 0.45); color: #fff; }
</style>
