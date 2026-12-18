<script lang="ts">
  import { api, type InstalledModView, type InstanceView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { installLoader, instanceLoader, LOADER_NAME, type LoaderChoice } from "../lib/yin";
  import Icon from "./Icon.svelte";
  import Compatibility from "./Compatibility.svelte";
  import LoaderPicker from "./LoaderPicker.svelte";
  import ModIcon from "./ModIcon.svelte";
  import ModSearch from "./ModSearch.svelte";

  /** Mods de uma instância, pelo Modrinth. Exige um loader instalado nela. */
  let { instance, oninstance, onerror }: {
    instance: InstanceView; oninstance: (instance: InstanceView) => void; onerror: (message: string | null) => void;
  } = $props();

  let installed = $state<InstalledModView[]>([]);
  let tab = $state<"installed" | "search">("installed");
  let pending = $state<string | null>(null);
  let choice = $state<LoaderChoice>({ loader: null, version: "" });
  let installingLoader = $state(false);

  $effect(() => {
    const id = instance.id;
    api.installedMods(id).then((list) => (installed = list)).catch((e: unknown) => onerror(errorText(e)));
  });

  const loader = $derived(instanceLoader(instance));
  const enabledCount = $derived(installed.filter((m) => m.enabled !== false).length);
  const loaderVersion = $derived(instance.fabricLoaderVersion ?? instance.quiltLoaderVersion ?? "");

  async function run(projectId: string, action: () => Promise<InstalledModView[]>): Promise<void> {
    pending = projectId;
    onerror(null);
    try {
      installed = await action();
    } catch (e) {
      onerror(errorText(e));
    } finally {
      pending = null;
    }
  }

  async function installChosenLoader(): Promise<void> {
    if (!choice.loader) return;
    installingLoader = true;
    onerror(null);
    try {
      oninstance(await installLoader(instance.id, choice.loader, choice.version));
    } catch (e) {
      onerror(errorText(e));
    } finally {
      installingLoader = false;
    }
  }
</script>

{#if !loader}
  <div class="card stack">
    <h2>Escolha um loader de mods</h2>
    <LoaderPicker minecraftVersion={instance.minecraftVersion} disabled={installingLoader} bind:value={choice} />
    <div>
      <button class="btn primary" onclick={() => void installChosenLoader()} disabled={installingLoader || !choice.loader}>
        {#if installingLoader}<span class="spinner"></span> Instalando… pode levar alguns minutos
        {:else}<Icon name="download" /> {choice.loader ? `Instalar ${LOADER_NAME[choice.loader]} ${choice.version}` : "Escolha um loader"}{/if}
      </button>
    </div>
  </div>
{:else}
  <div class="stack">
    <div class="between">
      <div class="segmented" role="tablist">
        <button role="tab" aria-selected={tab === "installed"} onclick={() => (tab = "installed")}>Instalados <span class="chip">{installed.length}</span></button>
        <button role="tab" aria-selected={tab === "search"} onclick={() => (tab = "search")}><Icon name="search" /> Buscar no Modrinth</button>
      </div>
      <span class="chip accent">{LOADER_NAME[loader]} {loaderVersion}</span>
    </div>

    <Compatibility {instance} {loader} mods={installed} />

    {#if tab === "installed"}
      {#if installed.length === 0}
        <div class="empty card">
          <div class="empty-icon"><Icon name="box" /></div>
          <h2>Nenhum mod instalado</h2>
          <p>Busque mods no Modrinth e instale na instância. Eles aparecem aqui para você ativar, desativar ou remover.</p>
          <button class="btn primary" onclick={() => (tab = "search")}>Buscar mods</button>
        </div>
      {:else}
        <p class="xs muted">{enabledCount} de {installed.length} ativos. Mods desativados ficam na pasta, mas não entram no jogo.</p>
        <ul class="list">
          {#each installed as m (m.projectId)}
            {@const off = m.enabled === false}
            <li class="row tile" class:off>
              <ModIcon url={m.iconUrl} title={m.title} />
              <div class="grow">
                <strong>{m.title}</strong>
                <div class="inline xs muted">
                  <span>versão {m.versionNumber}</span>
                  {#if m.dependency}<span class="chip">dependência</span>{/if}
                  {#if off}<span class="chip danger">desativado</span>{/if}
                </div>
              </div>
              <span class="switch" title={off ? "Ativar" : "Desativar"}>
                <input type="checkbox" role="switch" checked={!off} disabled={pending !== null} aria-label={`${m.title} ativo`}
                  onchange={() => void run(m.projectId, () => api.setModEnabled(instance.id, m.projectId, off))} />
                <span></span>
              </span>
              <button class="btn sm danger" disabled={pending !== null} onclick={() => void run(m.projectId, () => api.removeMod(instance.id, m.projectId))}>Remover</button>
            </li>
          {/each}
        </ul>
      {/if}
    {:else}
      <ModSearch {instance} {loader} installedIds={installed.map((m) => m.projectId)} oninstalled={(list) => (installed = list)} {onerror} />
    {/if}
  </div>
{/if}

<style>
  .list { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--s-2); }
  .row { display: flex; align-items: center; gap: var(--s-3); padding: var(--s-2) var(--s-3); }
  .row.off { opacity: 0.6; }
  .row strong { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
</style>
