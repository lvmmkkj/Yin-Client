<script lang="ts">
  import { onMount } from "svelte";
  import { api, closeLoginWindow, openLoginWindow, subscribeLauncherEvents, type AccountView, type MsLoginStart } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { go } from "../lib/nav";
  import { refreshPlay } from "../lib/play";
  import { skinFor } from "../lib/skin/view";
  import type { Skin } from "../lib/skin/render";
  import Face from "../components/Face.svelte";
  import Icon from "../components/Icon.svelte";
  import PageHead from "../components/PageHead.svelte";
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

<section class="stack">
  <PageHead title="Contas" hue={190} seed={14} />
  {#if error}<p class="alert error">{error}</p>{/if}
  {#if status}<p class="alert info">{status}</p>{/if}

  <div class="layout">
    <aside class="stack">
      <div class="card stack">
        <h2>Suas contas</h2>
        {#if accounts.length === 0}<p class="muted small">Nenhuma conta ainda. Entre com a Microsoft ou crie uma pirata abaixo.</p>{/if}
        {#each accounts as a (a.uuid)}
          <button class="account tile" class:selected={a.uuid === selected?.uuid} onclick={() => { selectedUuid = a.uuid; removing = false; }}>
            <Face uuid={a.uuid} {revision} name={a.username} />
            <span class="grow"><strong>{a.username}</strong><small class="muted">{a.kind === "offline" ? "Pirata" : "Microsoft"}</small></span>
            {#if a.uuid === selected?.uuid}<Icon name="check" />{/if}
          </button>
        {/each}
      </div>

      <div class="card stack">
        <h2>Adicionar</h2>
        {#if !hasMicrosoft}
          {#if login && "url" in login}
            {@const pageLogin = login}
            <div class="stack">
              <p class="small">Entre na janela da Microsoft.</p>
              <button class="btn sm" onclick={() => void openLoginWindow(pageLogin.url).catch((e: unknown) => (error = errorText(e)))}><Icon name="key" /> Abrir a janela de novo</button>
              <button class="btn ghost sm" disabled={starting} onclick={() => void signIn(true)}>Entrar com código</button>
            </div>
          {:else if login}
            {@const codeLogin = login}
            <div class="stack">
              <p class="small">{copied ? "Cole o código na janela da Microsoft (Ctrl+V):" : "Digite o código na janela da Microsoft:"}</p>
              <p class="code mono selectable">{codeLogin.userCode}</p>
              <button class="btn sm" onclick={() => void openMicrosoft(codeLogin.userCode)}><Icon name="key" /> Abrir a janela de novo</button>
              <p class="muted xs"><span class="spinner"></span> Aguardando o login…</p>
            </div>
          {:else}
            <button class="btn primary" disabled={starting} onclick={() => void signIn()}><Icon name="key" /> {starting ? "Abrindo…" : "Entrar com a Microsoft"}</button>
          {/if}
        {/if}
        <div class="joined">
          <input bind:value={nick} maxlength="16" onkeydown={(e) => { if (e.key === "Enter") void add(); }} placeholder="Nick de conta pirata" aria-label="Nick offline" />
          <button class="btn icon" onclick={() => void add()} disabled={busy || !nick} aria-label="Adicionar conta pirata"><Icon name="plus" /></button>
        </div>
      </div>
    </aside>

    <div class="card stage">
      <div class="viewer"><SkinViewer {skin} label={selected ? `Skin de ${selected.username}` : "Personagem padrão"} /></div>
      <div class="stack detail">
        <div class="inline">
          <h2 class="name">{selected?.username ?? "Sem conta"}</h2>
          {#if selected}<span class="chip" class:ok={selected.kind === "microsoft"}>{selected.kind === "microsoft" ? "Original" : "Offline"}</span>{/if}
        </div>

        <button class="btn" onclick={() => go("cosmetics")}><Icon name="shirt" /> Ver e editar cosméticos</button>

        {#if selected?.kind === "offline"}
          {@const offline = selected}
          <label class="btn primary file">
            <Icon name="upload" /> {busy ? "Aguarde…" : "Enviar skin (PNG)"}
            <input type="file" accept="image/png" disabled={busy} onchange={(e) => { void upload(e.currentTarget.files?.[0]); e.currentTarget.value = ""; }} />
          </label>
          <button class="btn" disabled={busy} onclick={() => void run(async () => { await api.removeOfflineSkin(offline.uuid); revision += 1; })}>Voltar à skin padrão</button>
          <p class="xs muted">PNG 64x64 ou 64x32</p>
          <div class="joined">
            <input bind:value={rename} maxlength="16" placeholder="Novo nick" aria-label="Novo nick" />
            <button class="btn" onclick={() => void changeNick()} disabled={busy || !rename}>Trocar</button>
          </div>
        {/if}

        {#if selected}
          {#if removing}
            <div class="inline">
              <button class="btn danger-solid" onclick={() => void remove()} disabled={busy}><Icon name="trash" /> Confirmar</button>
              <button class="btn ghost" onclick={() => (removing = false)}>Cancelar</button>
            </div>
          {:else}
            <button class="btn danger" onclick={() => (removing = true)}><Icon name="trash" /> {selected.kind === "microsoft" ? "Desconectar" : "Remover conta"}</button>
          {/if}
        {/if}
      </div>
    </div>
  </div>
</section>

<style>
  .layout { display: grid; grid-template-columns: minmax(15rem, 20rem) minmax(0, 1fr); gap: var(--s-3); align-items: start; }
  .account { display: flex; align-items: center; gap: var(--s-3); padding: var(--s-2) var(--s-3); cursor: pointer; text-align: left; color: inherit; }
  .account span { display: flex; flex-direction: column; min-width: 0; }
  .account.selected { border-color: var(--accent); background: var(--accent-soft); }
  .account :global(svg) { width: 1rem; height: 1rem; color: var(--accent); }
  .code { font-size: var(--fs-xl); letter-spacing: 0.15em; text-align: center; padding: var(--s-2); border-radius: var(--r-sm); background: var(--layer); }
  .joined { display: flex; gap: var(--s-2); }
  .stage { display: grid; grid-template-columns: minmax(10rem, 1fr) minmax(0, 1.2fr); gap: var(--s-4); align-items: center; }
  .viewer { aspect-ratio: 3 / 4; max-height: 24rem; }
  .detail { align-items: stretch; }
  .name { font-size: var(--fs-xl); }
  .file { position: relative; overflow: hidden; }
  .file input { position: absolute; inset: 0; opacity: 0; cursor: pointer; }
  @media (max-width: 860px) { .layout, .stage { grid-template-columns: 1fr; } .viewer { max-height: 16rem; } }
</style>
