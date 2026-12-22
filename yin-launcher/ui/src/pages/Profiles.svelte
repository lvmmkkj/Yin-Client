<script lang="ts">
  import { Plus, Copy, Trash2, FolderOpen, Save, Wrench } from "@lucide/svelte";
  import { api, type InstanceView, type LoaderId, type LoaderVersionsView } from "../lib/bridge";
  import { errorText, formatLastPlayed, formatPlaytime, LOADER_LABEL } from "../lib/util";
  import { chosenAccount, chosenInstance, instances, playChosen, refreshPlay } from "../lib/play";
  import { settings } from "../lib/settings";
  import { installLoader, instanceLoader, LOADER_IDS, LOADER_NAME, yinHint } from "../lib/yin";
  import { showToast } from "../lib/toast";
  import { go } from "../lib/nav";
  import Head from "../components/Head.svelte";
  import Toggle from "../components/Toggle.svelte";

  const MEMORY = [1024, 2048, 3072, 4096, 6144, 8192, 12288, 16384];
  const FOLDERS = [["", "Pasta do jogo"], ["mods", "Mods"], ["saves", "Mundos"], ["screenshots", "Capturas"], ["resourcepacks", "Texturas"], ["backups-yin", "Backups"]] as const;

  let openId = $state("");
  let name = $state("");
  let memory = $state(2048);
  let jvm = $state("");
  let busy = $state<string | null>(null);
  let error = $state<string | null>(null);
  let creating = $state(false);
  let newName = $state("");
  let newVersion = $state("1.8.9");
  let versions = $state<string[]>([]);
  let confirming = $state(false);
  let loader = $state<LoaderId>("forge");
  let loaderVersions = $state<LoaderVersionsView | null>(null);
  let loaderVersion = $state("");

  const open = $derived($instances?.find((i) => i.id === openId) ?? $instances?.find((i) => i.id === $chosenInstance) ?? $instances?.[0]);
  const useYin = $derived(open?.useYin ?? $settings?.installYin ?? true);
  const hint = $derived(open ? yinHint(open.minecraftVersion, open.loader) : null);
  const memories = $derived([...new Set([...MEMORY, memory])].sort((a, b) => a - b));

  // O formulário acompanha o perfil aberto; salvar não o recarrega por cima do que se digita.
  let loaded = "";
  $effect(() => {
    if (!open || open.id === loaded) return;
    loaded = open.id;
    name = open.name;
    memory = open.maxMemoryMb ?? $settings?.defaultMemoryMb ?? 2048;
    jvm = (open.jvmArgs ?? []).join(" ");
    confirming = false;
    loader = instanceLoader(open) ?? (open.minecraftVersion === "1.8.9" ? "forge" : "fabric");
  });

  $effect(() => {
    const id = loader;
    const version = open?.minecraftVersion;
    loaderVersions = null;
    loaderVersion = "";
    if (!version) return;
    let cancelled = false;
    api.listLoaderVersions(id, version).then((found) => {
      if (cancelled) return;
      loaderVersions = found;
      loaderVersion = found.recommended ?? found.versions[0] ?? "";
    }).catch(() => { if (!cancelled) loaderVersions = { versions: [], recommended: null }; });
    return () => { cancelled = true; };
  });

  async function run(label: string, action: () => Promise<void>, done?: string): Promise<void> {
    busy = label;
    error = null;
    try {
      await action();
      await refreshPlay();
      if (done) showToast(done);
    } catch (e) {
      error = errorText(e);
    } finally {
      busy = null;
    }
  }

  function startCreate(): void {
    creating = !creating;
    newName = "";
    if (versions.length === 0) void api.availableVersions().then((v) => (versions = v)).catch((e: unknown) => (error = errorText(e)));
  }

  const create = () => run("create", async () => {
    const made = await api.createInstance(newName.trim() || `Minecraft ${newVersion}`, newVersion, $settings?.installYin ?? true);
    await refreshPlay();
    openId = made.id;
    chosenInstance.set(made.id);
    creating = false;
  }, "Perfil criado");

  const save = () => run("save", async () => {
    await api.updateInstance(open!.id, { name: name.trim() || open!.name, maxMemoryMb: memory, jvmArgs: jvm });
  }, "Alterações salvas");

  const clone = (source: InstanceView) => run("clone", async () => {
    openId = (await api.cloneInstance(source.id, `${source.name} (cópia)`)).id;
  }, "Perfil duplicado");

  const repair = (id: string) => run("repair", async () => {
    if (!$chosenAccount) throw new Error("Adicione uma conta antes de reparar.");
    const notes = await playChosen(id, undefined, true);
    showToast(notes.join(" ") || "Arquivos conferidos. O jogo está abrindo.");
  });

  const remove = () => run("delete", async () => {
    await api.deleteInstance(open!.id);
    openId = "";
    confirming = false;
  }, "Perfil excluído");
</script>

<section class="space-y-4">
  <Head title="Perfis" text="Cada perfil guarda versão, memória, mods, mundos e configurações próprias.">
    <button type="button" class="btn-play px-3.5 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5" onclick={startCreate}><Plus class="w-3.5 h-3.5" /> Novo perfil</button>
  </Head>
  {#if error}<p class="notice notice-error select-text">{error}</p>{/if}

  {#if creating}
    <div class="glass-card rounded-2xl p-4 flex flex-wrap items-end gap-3">
      <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Nome</span>
        <input bind:value={newName} placeholder="Minecraft {newVersion}" class="field-input !w-56" /></label>
      <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Versão</span>
        <select bind:value={newVersion} class="field-input !w-40 font-mono-num">{#each versions as v (v)}<option value={v}>{v}</option>{/each}</select></label>
      <button type="button" class="btn-play px-5 py-2 rounded-xl text-xs font-bold" disabled={busy !== null} onclick={() => void create()}>Criar</button>
    </div>
  {/if}

  {#if $instances?.length === 0}
    <p class="notice notice-info">Nenhum perfil ainda. Crie um aqui ou escolha uma versão em <button type="button" class="underline" onclick={() => go("versions")}>Versões</button>.</p>
  {:else}
    <div class="grid grid-cols-[minmax(0,240px)_minmax(0,1fr)] gap-4 items-start">
      <div class="space-y-2.5">
        {#each $instances ?? [] as i (i.id)}
          <button type="button" class="glass-card rounded-2xl p-3.5 w-full text-left" class:accent-border={open?.id === i.id} class:accent-bg-soft={open?.id === i.id} onclick={() => { openId = i.id; chosenInstance.set(i.id); }}>
            <div class="text-sm font-bold text-white truncate">{i.name}</div>
            <div class="text-[10px] font-mono-num accent-text">{i.minecraftVersion} · {LOADER_LABEL[i.loader]}</div>
            <div class="text-[11px] text-slate-400 mt-1">{formatPlaytime(i.playtimeMinutes)} · {formatLastPlayed(i.lastPlayed)}</div>
          </button>
        {/each}
      </div>

      {#if open}
        <div class="glass-card rounded-2xl p-5 space-y-4">
          <div class="grid grid-cols-2 gap-4">
            <label class="block"><span class="text-xs font-semibold text-slate-200 block mb-1.5">Nome</span><input bind:value={name} class="field-input" /></label>
            <label class="block"><span class="text-xs font-semibold text-slate-200 block mb-1.5">Memória</span>
              <select bind:value={memory} class="field-input font-mono-num">{#each memories as mb (mb)}<option value={mb}>{mb / 1024} GB</option>{/each}</select></label>
          </div>
          <label class="block"><span class="text-xs font-semibold text-slate-200 block mb-1.5">Argumentos JVM</span><input bind:value={jvm} class="field-input font-mono-num" /></label>
          <div class="flex justify-end">
            <button type="button" class="btn-play px-5 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5" disabled={busy !== null} onclick={() => void save()}><Save class="w-3.5 h-3.5" /> Salvar</button>
          </div>

          <div class="border-t border-white/10 pt-4 flex items-center justify-between gap-4">
            <div>
              <div class="text-xs font-semibold text-white">Yin Client</div>
              <div class="text-[11px] text-slate-400">{hint?.hint}</div>
            </div>
            <Toggle on={useYin && (hint?.possible ?? false)} label="Yin Client" disabled={busy !== null || !hint?.possible}
              onchange={(on) => void run("yin", async () => { await api.updateInstance(open!.id, { useYin: on }); })} />
          </div>

          <div class="border-t border-white/10 pt-4">
            <div class="text-xs font-semibold text-white mb-2">Loader de mods</div>
            <div class="flex flex-wrap items-center gap-2">
              {#each LOADER_IDS as id (id)}
                <button type="button" class="px-3 py-1.5 rounded-lg text-xs font-semibold {loader === id ? 'accent-bg-soft border accent-border text-white' : 'btn-ghost text-slate-300'}" onclick={() => (loader = id)}>{LOADER_NAME[id]}</button>
              {/each}
              <select bind:value={loaderVersion} class="field-input !w-44 font-mono-num" aria-label="Versão do loader" disabled={!loaderVersions?.versions.length}>
                {#each loaderVersions?.versions ?? [] as v (v)}<option value={v}>{v}</option>{/each}
              </select>
              <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-white" disabled={busy !== null || !loaderVersion}
                onclick={() => void run("loader", async () => { await installLoader(open!.id, loader, loaderVersion); }, `${LOADER_NAME[loader]} instalado`)}>
                {busy === "loader" ? "Instalando..." : "Instalar"}
              </button>
            </div>
            {#if loaderVersions && loaderVersions.versions.length === 0}<p class="text-[11px] text-slate-500 mt-1.5">Sem versão de {LOADER_NAME[loader]} para a {open.minecraftVersion}.</p>{/if}
          </div>

          <div class="border-t border-white/10 pt-4 flex flex-wrap gap-2">
            {#each FOLDERS as [sub, label] (label)}
              <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-[11px] font-semibold text-white flex items-center gap-1.5" onclick={() => void api.openInstanceFolder(open!.id, sub).catch((e: unknown) => (error = errorText(e)))}><FolderOpen class="w-3 h-3" /> {label}</button>
            {/each}
          </div>

          <div class="border-t border-white/10 pt-4 flex flex-wrap justify-end gap-2">
            <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-white flex items-center gap-1.5" disabled={busy !== null} onclick={() => void clone(open!)}><Copy class="w-3.5 h-3.5" /> Duplicar</button>
            <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-white flex items-center gap-1.5" disabled={busy !== null} title="Relê os arquivos do jogo, baixa de novo os que estiverem errados e abre o jogo" onclick={() => void repair(open!.id)}><Wrench class="w-3.5 h-3.5" /> Reparar e jogar</button>
            {#if confirming}
              <!-- "Cancelar" fica onde estava o "Excluir": um clique duplo nunca apaga o perfil. -->
              <button type="button" class="px-3 py-2 rounded-lg text-xs font-bold bg-rose-500/80 text-white" disabled={busy !== null} onclick={() => void remove()}>Excluir com mundos e mods</button>
              <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs text-slate-300" onclick={() => (confirming = false)}>Cancelar</button>
            {:else}
              <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-rose-300 flex items-center gap-1.5" onclick={() => (confirming = true)}><Trash2 class="w-3.5 h-3.5" /> Excluir</button>
            {/if}
          </div>
        </div>
      {/if}
    </div>
  {/if}
</section>
