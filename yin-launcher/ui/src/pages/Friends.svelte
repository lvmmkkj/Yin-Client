<script lang="ts">
  import { onMount } from "svelte";
  import { UserPlus, Trash2, Plus, LogIn } from "@lucide/svelte";
  import { api, type ServerStatusView, type ServerView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { friends } from "../lib/friends";
  import { chosenAccount, chosenInstance, playChosen } from "../lib/play";
  import { running } from "../lib/running";
  import { showToast } from "../lib/toast";
  import { go } from "../lib/nav";
  import Head from "../components/Head.svelte";

  let nick = $state("");
  let servers = $state<ServerView[]>([]);
  let statuses = $state<Record<string, ServerStatusView>>({});
  let adding = $state(false);
  let serverName = $state("");
  let serverAddress = $state("");
  let error = $state<string | null>(null);
  let joining = $state<string | null>(null);

  function ask(server: ServerView): void {
    void api.serverStatus(server.id).then((s) => (statuses[server.id] = s)).catch(() => undefined);
  }

  onMount(() => {
    api.listServers().then((list) => {
      servers = list;
      list.forEach(ask);
    }).catch((e: unknown) => (error = errorText(e)));
  });

  function addFriend(): void {
    const name = nick.trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) return showToast("Digite um nick válido");
    if ($friends.some((f) => f.toLowerCase() === name.toLowerCase())) return showToast(`${name} já está na lista`);
    friends.update((list) => [name, ...list]);
    nick = "";
  }

  async function addServer(): Promise<void> {
    if (!serverName.trim() || !serverAddress.trim()) return showToast("Preencha nome e IP");
    try {
      const server = await api.addServer(serverName.trim(), serverAddress.trim());
      servers = [...servers, server];
      ask(server);
      serverName = "";
      serverAddress = "";
      adding = false;
      error = null;
    } catch (e) {
      error = errorText(e);
    }
  }

  async function removeServer(id: string): Promise<void> {
    try {
      await api.removeServer(id);
      servers = servers.filter((s) => s.id !== id);
    } catch (e) {
      error = errorText(e);
    }
  }

  async function join(server: ServerView): Promise<void> {
    if (!$chosenInstance) return go("versions");
    if (!$chosenAccount) return go("accounts");
    joining = server.id;
    error = null;
    try {
      showToast(`Entrando em ${server.name}...`);
      await playChosen($chosenInstance, server.id);
    } catch (e) {
      error = errorText(e);
    } finally {
      joining = null;
    }
  }
</script>

<section class="space-y-4">
  <Head title="Amigos" text="Seus nicks anotados neste computador e os servidores para entrar com um clique.">
    <div class="flex items-center gap-2">
      <input bind:value={nick} maxlength="16" placeholder="Nick do jogador..." class="field-input !w-52" onkeydown={(e) => { if (e.key === "Enter") addFriend(); }} />
      <button type="button" class="btn-play px-3.5 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5" onclick={addFriend}><UserPlus class="w-3.5 h-3.5" /> Adicionar</button>
    </div>
  </Head>
  {#if error}<p class="notice notice-error">{error}</p>{/if}

  <div class="space-y-2.5">
    {#each $friends as name (name)}
      <div class="glass-card rounded-2xl p-3.5 flex items-center justify-between gap-3">
        <div class="flex items-center gap-3 min-w-0">
          <div class="w-10 h-10 rounded-xl bg-slate-800 border border-white/15 flex items-center justify-center shrink-0 font-bold text-xs text-white">{name.slice(0, 2).toUpperCase()}</div>
          <div class="text-sm font-bold text-white truncate">{name}</div>
        </div>
        <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-[11px] font-semibold text-white flex items-center gap-1.5" onclick={() => friends.update((l) => l.filter((f) => f !== name))}><Trash2 class="w-3 h-3" /> Remover</button>
      </div>
    {:else}
      <p class="notice notice-info">Nenhum amigo anotado ainda. O status online chega quando o Yin tiver servidor de presença.</p>
    {/each}
  </div>

  <div class="flex items-center justify-between gap-3 pt-2">
    <h3 class="text-sm font-bold text-white">Servidores salvos</h3>
    <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-[11px] font-semibold text-white flex items-center gap-1.5" onclick={() => (adding = !adding)}><Plus class="w-3.5 h-3.5" /> Adicionar servidor</button>
  </div>
  {#if adding}
    <div class="glass-card rounded-2xl p-3.5 flex flex-wrap gap-2">
      <input bind:value={serverName} placeholder="Nome do servidor" class="field-input !w-52" />
      <input bind:value={serverAddress} placeholder="jogar.servidor.com" class="field-input !w-64 font-mono-num" />
      <button type="button" class="btn-play px-4 py-2 rounded-xl text-xs font-bold" onclick={() => void addServer()}>Salvar</button>
    </div>
  {/if}
  <div class="space-y-2.5">
    {#each servers as s (s.id)}
      {@const st = statuses[s.id]}
      <div class="glass-card rounded-2xl p-3.5 flex items-center justify-between gap-3">
        <div class="flex items-center gap-3 min-w-0">
          {#if st?.favicon}<img src={st.favicon} alt="" class="w-10 h-10 rounded-xl shrink-0" style="image-rendering: pixelated" />
          {:else}<div class="w-10 h-10 rounded-xl bg-slate-800 border border-white/15 flex items-center justify-center shrink-0 font-extrabold text-xs accent-text">{s.name.slice(0, 2).toUpperCase()}</div>{/if}
          <div class="min-w-0">
            <div class="text-sm font-bold text-white truncate">{s.name} <span class="text-[10px] font-mono-num text-slate-400">{s.host}{s.port === 25565 ? "" : `:${s.port}`}</span></div>
            <div class="text-xs truncate {st?.reachable ? 'text-emerald-400' : 'text-slate-400'}">{st ? (st.reachable ? `${st.online}/${st.max} jogando` : "Sem resposta") : "Consultando..."}</div>
          </div>
        </div>
        <div class="flex items-center gap-2 shrink-0">
          <button type="button" class="btn-ghost p-1.5 rounded-lg text-slate-400" aria-label="Remover {s.name}" onclick={() => void removeServer(s.id)}><Trash2 class="w-3.5 h-3.5" /></button>
          <button type="button" class="btn-play px-3 py-1.5 rounded-lg text-[11px] font-bold flex items-center gap-1.5" disabled={joining !== null || $running.has($chosenInstance)} onclick={() => void join(s)}><LogIn class="w-3.5 h-3.5" /> Entrar</button>
        </div>
      </div>
    {/each}
  </div>
</section>
