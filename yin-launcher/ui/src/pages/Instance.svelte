<script lang="ts">
  import { onMount } from "svelte";
  import { api, type InstanceView } from "../lib/bridge";
  import { errorText, LOADER_LABEL, playWithDefaultAccount, versionHue } from "../lib/util";
  import { go } from "../lib/nav";
  import { running } from "../lib/running";
  import Icon from "../components/Icon.svelte";
  import Modal from "../components/Modal.svelte";
  import ModsPanel from "../components/ModsPanel.svelte";
  import PageHead from "../components/PageHead.svelte";
  import YinToggle from "../components/YinToggle.svelte";

  let { instanceId }: { instanceId: string } = $props();

  /** Mods de desempenho oferecidos nas instâncias Fabric (identificadores do Modrinth). */
  const BOOSTERS = ["AANobbMI", "gvQqBUqZ", "uXXizFIs", "5ZwdcRci"];
  const MEMORY = [1024, 2048, 3072, 4096, 6144, 8192, 12288, 16384];
  const FOLDERS = [
    { sub: "", label: "Pasta do jogo" },
    { sub: "mods", label: "Mods" },
    { sub: "saves", label: "Mundos" },
    { sub: "screenshots", label: "Capturas" },
    { sub: "resourcepacks", label: "Texturas" },
  ];

  let instance = $state<InstanceView | null>(null);
  let tab = $state<"general" | "mods">("general");
  let error = $state<string | null>(null);
  let notice = $state<string | null>(null);
  let name = $state("");
  let memory = $state(2048);
  let jvm = $state("");
  let busy = $state<string | null>(null);
  let dialog = $state<"clone" | "delete" | null>(null);
  let text = $state("");
  let yinDefault = $state(true);

  function show(found: InstanceView): void {
    instance = found;
    name = found.name;
    memory = found.maxMemoryMb ?? 2048;
    jvm = (found.jvmArgs ?? []).join(" ");
  }

  onMount(() => {
    api.getSettings().then((s) => (yinDefault = s.installYin)).catch(() => undefined);
    api.listInstances()
      .then((list) => {
        const found = list.find((i) => i.id === instanceId);
        if (found) show(found);
        else error = "Instância não encontrada.";
      })
      .catch((e: unknown) => (error = errorText(e)));
  });

  async function run(label: string, action: () => Promise<void>): Promise<void> {
    busy = label;
    error = null;
    notice = null;
    try {
      await action();
    } catch (e) {
      error = errorText(e);
      dialog = null;
    } finally {
      busy = null;
    }
  }

  const memories = $derived([...new Set([...MEMORY, memory])].sort((a, b) => a - b));

  const save = () => run("save", async () => {
    show(await api.updateInstance(instance!.id, { name: name.trim() || instance!.name, maxMemoryMb: memory, jvmArgs: jvm }));
    notice = "Alterações salvas.";
  });

  const boost = () => run("boost", async () => {
    let missing = 0;
    const have = new Set((await api.installedMods(instance!.id)).map((m) => m.projectId));
    for (const id of BOOSTERS) {
      if (have.has(id)) continue;
      try {
        (await api.installMod(instance!.id, id)).forEach((m) => have.add(m.projectId));
      } catch {
        missing += 1;
      }
    }
    notice = missing ? `${missing} mod(s) de desempenho ainda não têm versão para esta instância. O resto está instalado.` : "Mods de desempenho instalados.";
  });
</script>

<section class="stack">
  <button class="link" onclick={() => go("instances")}><Icon name="back" /> Versões</button>

  {#if !instance}
    {#if error}<p class="alert error">{error}</p>{:else}<div class="skeleton" style="height:7.5rem"></div><div class="skeleton" style="height:16rem"></div>{/if}
  {:else}
    {@const inst = instance}
    <PageHead title={inst.name} text={`Minecraft ${inst.minecraftVersion} · ${LOADER_LABEL[inst.loader]}`} hue={versionHue(inst.minecraftVersion)} seed={versionHue(inst.minecraftVersion) + 3}>
      <button class="btn primary lg" disabled={busy !== null || $running.has(inst.id)} onclick={() => void run("play", async () => {
        const message = await playWithDefaultAccount(inst);
        if (message === null) go("accounts");
        else notice = message;
      })}>
        <Icon name="play" /> {busy === "play" ? "Abrindo…" : $running.has(inst.id) ? "Em jogo" : "Jogar"}
      </button>
    </PageHead>

    <div class="segmented" role="tablist">
      <button role="tab" aria-selected={tab === "general"} onclick={() => (tab = "general")}><Icon name="sliders" /> Geral</button>
      <button role="tab" aria-selected={tab === "mods"} onclick={() => (tab = "mods")}><Icon name="puzzle" /> Mods</button>
    </div>

    {#if error}<p class="alert error">{error}</p>{/if}
    {#if notice}<p class="alert info">{notice}</p>{/if}

    {#if tab === "mods"}
      <ModsPanel instance={inst} oninstance={show} onerror={(m) => (error = m)} />
    {:else}
      <div class="split">
        <div class="card stack">
          <h2>Ajustes</h2>
          <YinToggle version={inst.minecraftVersion} loader={inst.loader} checked={inst.useYin ?? yinDefault} disabled={busy !== null}
            onchange={(on) => void run("yin", async () => {
              instance = await api.updateInstance(inst.id, { useYin: on });
              notice = on ? "Yin Client ligado. Ele entra no próximo Jogar." : "Yin Client desligado. Ele sai no próximo Jogar.";
            })} />
          <label class="field">Nome<input bind:value={name} maxlength="40" /></label>
          <label class="field">Memória máxima
            <select bind:value={memory}>
              {#each memories as m (m)}<option value={m}>{m % 1024 === 0 ? `${m / 1024} GB` : `${m} MB`}</option>{/each}
            </select>
          </label>
          <label class="field">Argumentos do Java só desta instância<input bind:value={jvm} maxlength="500" placeholder="Opcional" /></label>
          <div><button class="btn primary" onclick={() => void save()} disabled={busy !== null}><Icon name="save" /> Salvar</button></div>
        </div>

        <div class="stack">
          <div class="card stack">
            <h2>Ações</h2>
            <button class="action tile" onclick={() => go("cosmetics", inst.id)}><Icon name="shirt" /><span><strong>Cosméticos</strong><small>Capas, asas e acessórios</small></span></button>
            {#if inst.loader === "fabric"}
              <button class="action tile" onclick={() => void boost()} disabled={busy !== null}><Icon name="bolt" /><span><strong>{busy === "boost" ? "Instalando…" : "Mais FPS"}</strong><small>Deixa o jogo mais leve</small></span></button>
            {/if}
            <button class="action tile" onclick={() => { text = `${inst.name} (cópia)`; dialog = "clone"; }}><Icon name="copy" /><span><strong>Duplicar</strong><small>Sem os mundos</small></span></button>
            <button class="action tile danger" onclick={() => { text = ""; dialog = "delete"; }}><Icon name="trash" /><span><strong>Excluir</strong><small>Apaga a instância e os mundos dela</small></span></button>
          </div>
          <div class="card stack">
            <h2>Pastas</h2>
            <div class="inline">
              {#each FOLDERS as f (f.sub)}
                <button class="btn sm" onclick={() => void run("folder", () => api.openInstanceFolder(inst.id, f.sub))}><Icon name="folder" /> {f.label}</button>
              {/each}
            </div>
          </div>
        </div>
      </div>
    {/if}

    {#if dialog === "clone"}
      <Modal title={`Duplicar ${inst.name}`} onclose={() => { if (!busy) dialog = null; }}>
        <p class="small muted">Mundos, logs e capturas não são copiados.</p>
        <!-- svelte-ignore a11y_autofocus -->
        <label class="field">Nome da cópia<input bind:value={text} maxlength="40" autofocus /></label>
        <button class="btn primary" disabled={busy !== null || !text.trim()} onclick={() => void run("clone", async () => {
          const copy = await api.cloneInstance(inst.id, text.trim());
          dialog = null;
          go("instance", copy.id);
        })}><Icon name="copy" /> {busy === "clone" ? "Duplicando…" : "Duplicar instância"}</button>
      </Modal>
    {/if}

    {#if dialog === "delete"}
      <Modal title={`Excluir ${inst.name}?`} onclose={() => { if (!busy) dialog = null; }}>
        <p class="alert error">Isto apaga a pasta da instância, com mundos, mods, configurações e capturas. Não dá para desfazer.</p>
        <!-- svelte-ignore a11y_autofocus -->
        <label class="field">Para confirmar, digite o nome da instância<input bind:value={text} placeholder={inst.name} autofocus /></label>
        <button class="btn danger-solid" disabled={busy !== null || text.trim() !== inst.name.trim()} onclick={() => void run("delete", async () => {
          await api.deleteInstance(inst.id);
          go("instances");
        })}><Icon name="trash" /> {busy === "delete" ? "Excluindo…" : "Excluir para sempre"}</button>
      </Modal>
    {/if}
  {/if}
</section>

<style>
  .split { display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(0, 1fr); gap: var(--s-3); align-items: start; }
  .action { display: flex; align-items: center; gap: var(--s-3); padding: var(--s-3); text-align: left; cursor: pointer; color: inherit; }
  .action :global(svg) { width: 1.2rem; height: 1.2rem; color: var(--accent); }
  .action span { display: flex; flex-direction: column; }
  .action small { color: var(--text-2); font-size: var(--fs-xs); }
  .action.danger :global(svg), .action.danger strong { color: var(--danger); }
  .action:disabled { opacity: 0.5; cursor: default; }
  @media (max-width: 860px) { .split { grid-template-columns: 1fr; } }
</style>
