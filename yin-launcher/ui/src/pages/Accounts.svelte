<script lang="ts">
  import { onMount } from "svelte";
  import { api, closeLoginWindow, openLoginWindow, subscribeLauncherEvents, type AccountView, type MsLoginStart } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { go } from "../lib/nav";
  import { refreshPlay } from "../lib/play";
  import { skinFor } from "../lib/skin/view";
  import type { Skin } from "../lib/skin/render";
  import { KeyRound, Plus, Upload, Trash2, Check, Sparkles } from "@lucide/svelte";
  import Face from "../components/Face.svelte";
  import Head from "../components/Head.svelte";
  import { chosenAccount } from "../lib/play";
  import SkinViewer from "../components/SkinViewer.svelte";

  const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;
  const MAX_SKIN = 64 * 1024;

  function readBase64(file: File): Promise<string> {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        const result = String(reader.result ?? "");
        resolve(result.slice(result.indexOf(",") + 1));
      };
      reader.onerror = () => reject(new Error("Não foi possível ler o arquivo."));
      reader.readAsDataURL(file);
    });
  }

  let accounts = $state<AccountView[]>([]);
  let selectedUuid = $state("");
  let revision = $state(0);
  let error = $state<string | null>(null);
  // Com url, o login direto na janela; com código, o login alternativo.
  let login = $state<MsLoginStart | { url: string } | null>(null);
  let status = $state<string | null>(null);
  let starting = $state(false);
  let copied = $state(false);
  let nick = $state("");
  let rename = $state("");
  let busy = $state(false);
  let removing = $state(false);
  let skin = $state<Skin | null>(null);

  const selected = $derived(accounts.find((a) => a.uuid === selectedUuid) ?? accounts[0]);
  const hasMicrosoft = $derived(accounts.some((a) => a.kind === "microsoft"));

  $effect(() => {
    const uuid = selected?.uuid ?? "";
    void revision;
    let cancelled = false;
    void skinFor(uuid).then((s) => { if (!cancelled) skin = s; });
    return () => { cancelled = true; };
  });

  onMount(() => {
    api.listAccounts().then((l) => (accounts = l)).catch((e: unknown) => (error = errorText(e)));
    // Resultado do login Microsoft chega como evento, quando a pessoa confirma no navegador.
    let stop: (() => void) | undefined;
    let cancelled = false;
    void subscribeLauncherEvents((event, data) => {
      if (event !== "ms-login") return;
      const result = data as { status: "ok" | "error"; username?: string; ownsGame?: boolean; message?: string };
      login = null;
      void closeLoginWindow();
      if (result.status === "ok") {
        status = result.ownsGame === false
          ? `Entrou como ${result.username}, mas esta conta não possui o Minecraft Java.`
          : `Conta Microsoft ${result.username} adicionada.`;
        void refresh();
      } else {
        status = result.message ?? "O login Microsoft falhou.";
      }
    }).then((fn) => (cancelled ? fn() : (stop = fn)));
    return () => { cancelled = true; stop?.(); };
  });

  async function run(action: () => Promise<void>): Promise<void> {
    busy = true;
    error = null;
    try {
      await action();
    } catch (e) {
      error = errorText(e);
    } finally {
      busy = false;
    }
  }

  async function refresh(select?: string): Promise<void> {
    accounts = await api.listAccounts();
    if (select) selectedUuid = select;
    revision += 1;
    if (select) chosenAccount.set(select);
    void refreshPlay().catch(() => undefined);
  }

  // O código vai para a área de transferência: na janela da Microsoft é só colar.
  async function openMicrosoft(code: string): Promise<void> {
    await navigator.clipboard.writeText(code).then(() => (copied = true), () => (copied = false));
    await openLoginWindow().catch((e: unknown) => (error = errorText(e)));
  }

  async function signIn(withCode = false): Promise<void> {
    starting = true;
    status = null;
    error = null;
    copied = false;
    try {
      if (withCode) {
        const started = await api.startMicrosoftLogin();
        login = started;
        await openMicrosoft(started.userCode);
      } else {
        const started = await api.startMicrosoftPageLogin();
        login = started;
        await openLoginWindow(started.url);
      }
    } catch (e) {
      error = errorText(e);
    } finally {
      starting = false;
    }
  }

  const add = () => run(async () => {
    if (!USERNAME_RE.test(nick)) throw new Error("O nome deve ter de 3 a 16 caracteres: letras, números ou _.");
    const account = await api.addOfflineAccount(nick);
    nick = "";
    await refresh(account.uuid);
  });

  const changeNick = () => run(async () => {
    if (!selected || !USERNAME_RE.test(rename)) throw new Error("O novo nick deve ter de 3 a 16 caracteres: letras, números ou _.");
    const account = await api.renameOfflineAccount(selected.uuid, rename);
    rename = "";
    await refresh(account.uuid);
  });

  const upload = (file: File | undefined) => run(async () => {
    if (!file || !selected) return;
    if (file.size > MAX_SKIN) throw new Error("A skin deve ter no máximo 64 KB.");
    await api.setOfflineSkin(selected.uuid, await readBase64(file));
    revision += 1;
  });

  const remove = () => run(async () => {
    if (!selected) return;
    await api.removeAccount(selected.uuid);
    removing = false;
    await refresh();
  });
</script>

<section class="space-y-4">
  <Head title="Contas" text="Entre com a Microsoft ou use um nick offline." />
  {#if error}<p class="notice notice-error select-text">{error}</p>{/if}
  {#if status}<p class="notice notice-info">{status}</p>{/if}

  <div class="grid grid-cols-[minmax(0,300px)_minmax(0,1fr)] gap-4 items-start">
    <div class="space-y-2.5">
      {#each accounts as a (a.uuid)}
        <button type="button" class="glass-card rounded-2xl p-3 w-full flex items-center gap-3 text-left" class:accent-border={a.uuid === selected?.uuid} class:accent-bg-soft={a.uuid === selected?.uuid}
          onclick={() => { selectedUuid = a.uuid; chosenAccount.set(a.uuid); removing = false; }}>
          <Face uuid={a.uuid} {revision} name={a.username} />
          <span class="flex-1 min-w-0"><span class="block text-xs font-bold text-white truncate">{a.username}</span><span class="block text-[10px] text-slate-400">{a.kind === "offline" ? "Offline" : "Microsoft"}</span></span>
          {#if a.uuid === selected?.uuid}<Check class="w-4 h-4 accent-text" />{/if}
        </button>
      {:else}
        <p class="notice notice-info">Nenhuma conta ainda.</p>
      {/each}

      <div class="glass-card rounded-2xl p-4 space-y-2.5">
        <div class="text-xs font-bold text-white">Adicionar</div>
        {#if !hasMicrosoft}
          {#if login && "url" in login}
            {@const pageLogin = login}
            <p class="text-xs text-slate-300">Entre na janela da Microsoft.</p>
            <button type="button" class="btn-ghost w-full py-2 rounded-xl text-xs font-semibold text-white" onclick={() => void openLoginWindow(pageLogin.url).catch((e: unknown) => (error = errorText(e)))}>Abrir a janela de novo</button>
            <button type="button" class="btn-ghost w-full py-2 rounded-xl text-xs text-slate-300" disabled={starting} onclick={() => void signIn(true)}>Entrar com código</button>
          {:else if login}
            {@const codeLogin = login}
            <p class="text-xs text-slate-300">{copied ? "Cole o código na janela da Microsoft (Ctrl+V):" : "Digite o código na janela da Microsoft:"}</p>
            <p class="font-mono-num text-xl tracking-[0.15em] text-center py-2 rounded-lg bg-black/40 select-text">{codeLogin.userCode}</p>
            <button type="button" class="btn-ghost w-full py-2 rounded-xl text-xs font-semibold text-white" onclick={() => void openMicrosoft(codeLogin.userCode)}>Abrir a janela de novo</button>
            <p class="text-[11px] text-slate-500">Aguardando o login...</p>
          {:else}
            <button type="button" class="btn-play w-full py-2.5 rounded-xl text-xs font-bold flex items-center justify-center gap-2" disabled={starting} onclick={() => void signIn()}><KeyRound class="w-3.5 h-3.5" /> {starting ? "Abrindo..." : "Entrar com a Microsoft"}</button>
          {/if}
        {/if}
        <div class="flex gap-2">
          <input bind:value={nick} maxlength="16" placeholder="Nick de conta offline" aria-label="Nick offline" class="field-input" onkeydown={(e) => { if (e.key === "Enter") void add(); }} />
          <button type="button" class="btn-ghost px-3 rounded-xl text-white" aria-label="Adicionar conta offline" disabled={busy || !nick} onclick={() => void add()}><Plus class="w-4 h-4" /></button>
        </div>
      </div>
    </div>

    <div class="glass-card rounded-2xl p-5 grid grid-cols-2 gap-5 items-center">
      <div class="h-80"><SkinViewer {skin} label={selected ? `Skin de ${selected.username}` : "Personagem padrão"} /></div>
      <div class="space-y-2.5">
        <div class="flex items-center gap-2">
          <span class="text-lg font-bold text-white">{selected?.username ?? "Sem conta"}</span>
          {#if selected}<span class="text-[10px] px-2 py-0.5 rounded-full border bg-white/5 text-slate-300 border-white/10">{selected.kind === "microsoft" ? "Original" : "Offline"}</span>{/if}
        </div>
        <button type="button" class="btn-ghost w-full py-2 rounded-xl text-xs font-semibold text-white flex items-center justify-center gap-2" onclick={() => go("cosmetics")}><Sparkles class="w-3.5 h-3.5" /> Ver cosméticos</button>
        {#if selected?.kind === "offline"}
          {@const offline = selected}
          <label class="btn-play relative overflow-hidden w-full py-2 rounded-xl text-xs font-bold flex items-center justify-center gap-2 cursor-pointer">
            <Upload class="w-3.5 h-3.5" /> {busy ? "Aguarde..." : "Enviar skin (PNG 64x64 ou 64x32)"}
            <input type="file" accept="image/png" class="absolute inset-0 opacity-0 cursor-pointer" disabled={busy} onchange={(e) => { void upload(e.currentTarget.files?.[0]); e.currentTarget.value = ""; }} />
          </label>
          <button type="button" class="btn-ghost w-full py-2 rounded-xl text-xs text-slate-300" disabled={busy} onclick={() => void run(async () => { await api.removeOfflineSkin(offline.uuid); revision += 1; })}>Voltar à skin padrão</button>
          <div class="flex gap-2">
            <input bind:value={rename} maxlength="16" placeholder="Novo nick" aria-label="Novo nick" class="field-input" />
            <button type="button" class="btn-ghost px-3 rounded-xl text-xs text-white" disabled={busy || !rename} onclick={() => void changeNick()}>Trocar</button>
          </div>
        {/if}
        {#if selected}
          {#if removing}
            <div class="flex gap-2">
              <button type="button" class="flex-1 py-2 rounded-xl text-xs font-bold bg-rose-500/80 text-white" disabled={busy} onclick={() => void remove()}>Confirmar</button>
              <button type="button" class="btn-ghost flex-1 py-2 rounded-xl text-xs text-slate-300" onclick={() => (removing = false)}>Cancelar</button>
            </div>
          {:else}
            <button type="button" class="btn-ghost w-full py-2 rounded-xl text-xs font-semibold text-rose-300 flex items-center justify-center gap-2" onclick={() => (removing = true)}><Trash2 class="w-3.5 h-3.5" /> {selected.kind === "microsoft" ? "Desconectar" : "Remover conta"}</button>
          {/if}
        {/if}
      </div>
    </div>
  </div>
</section>
