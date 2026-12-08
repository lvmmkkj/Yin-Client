import { useEffect, useState } from "react";
import { api, closeLoginWindow, openLoginWindow, subscribeLauncherEvents, type AccountView, type MsLoginStart } from "../bridge";
import { errorText } from "../util";
import type { Page } from "../App";
import { Banner } from "../components/Art";
import { IconCheck, IconKey, IconPlus, IconShirt, IconTrash, IconUpload } from "../components/Icons";
import { SkinViewer, useSkin } from "../skin/SkinViewer";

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

/** Rosto da skin (e a camada do chapéu) em um quadrado pequeno. */
function Face({ uuid, revision, name }: { uuid: string; revision: number; name: string }) {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    let cancelled = false;
    void api.accountSkin(uuid).catch(() => null).then((skin) => { if (!cancelled) setUrl(skin?.dataUrl ?? null); });
    return () => { cancelled = true; };
  }, [uuid, revision]);
  return url
    ? <span className="face" style={{ backgroundImage: `url(${url}), url(${url})` }} aria-hidden />
    : <span className="face letter" aria-hidden>{name.slice(0, 1).toUpperCase()}</span>;
}

export function AccountsPage({ onNavigate }: { onNavigate: (p: Page) => void }) {
  const [accounts, setAccounts] = useState<AccountView[]>([]);
  const [selectedUuid, setSelectedUuid] = useState("");
  const [revision, setRevision] = useState(0);
  const [error, setError] = useState<string | null>(null);
  // "page" é o login direto na janela; com código, o login alternativo.
  const [login, setLogin] = useState<MsLoginStart | { url: string } | null>(null);
  const [status, setStatus] = useState<string | null>(null);
  const [starting, setStarting] = useState(false);
  const [copied, setCopied] = useState(false);
  const [nick, setNick] = useState("");
  const [rename, setRename] = useState("");
  const [busy, setBusy] = useState(false);
  const [removing, setRemoving] = useState(false);

  const selected = accounts.find((a) => a.uuid === selectedUuid) ?? accounts[0];
  const skin = useSkin(selected?.uuid ?? "", revision);
  const hasMicrosoft = accounts.some((a) => a.kind === "microsoft");

  useEffect(() => {
    api.listAccounts().then(setAccounts).catch((e: unknown) => setError(errorText(e)));
  }, []);

  // Resultado do login Microsoft chega como evento, quando o usuário confirma no navegador.
  useEffect(() => {
    let stop: (() => void) | undefined;
    let cancelled = false;
    void subscribeLauncherEvents((event, data) => {
      if (event !== "ms-login") return;
      const result = data as { status: "ok" | "error"; username?: string; ownsGame?: boolean; message?: string };
      setLogin(null);
      void closeLoginWindow();
      if (result.status === "ok") {
        setStatus(result.ownsGame === false
          ? `Entrou como ${result.username}, mas esta conta não possui o Minecraft Java.`
          : `Conta Microsoft ${result.username} adicionada.`);
        void api.listAccounts().then(setAccounts);
      } else {
        setStatus(result.message ?? "O login Microsoft falhou.");
      }
    }).then((fn) => {
      if (cancelled) fn();
      else stop = fn;
    });
    return () => { cancelled = true; stop?.(); };
  }, []);

  async function run(action: () => Promise<void>): Promise<void> {
    setBusy(true);
    setError(null);
    try {
      await action();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  const refresh = async (select?: string) => {
    setAccounts(await api.listAccounts());
    if (select) setSelectedUuid(select);
    setRevision((r) => r + 1);
  };

  // O código vai para a área de transferência: na janela da Microsoft é só colar.
  async function openMicrosoft(code: string): Promise<void> {
    await navigator.clipboard.writeText(code).then(() => setCopied(true), () => setCopied(false));
    await openLoginWindow().catch((e: unknown) => setError(errorText(e)));
  }

  async function signIn(withCode = false): Promise<void> {
    setStarting(true);
    setStatus(null);
    setError(null);
    setCopied(false);
    try {
      if (withCode) {
        const started = await api.startMicrosoftLogin();
        setLogin(started);
        await openMicrosoft(started.userCode);
      } else {
        const started = await api.startMicrosoftPageLogin();
        setLogin(started);
        await openLoginWindow(started.url);
      }
    } catch (e) {
      setError(errorText(e));
    } finally {
      setStarting(false);
    }
  }

  const add = () => run(async () => {
    if (!USERNAME_RE.test(nick)) throw new Error("O nome deve ter de 3 a 16 caracteres: letras, números ou _.");
    const account = await api.addOfflineAccount(nick);
    setNick("");
    await refresh(account.uuid);
  });

  const changeNick = () => run(async () => {
    if (!selected || !USERNAME_RE.test(rename)) throw new Error("O novo nick deve ter de 3 a 16 caracteres: letras, números ou _.");
    const account = await api.renameOfflineAccount(selected.uuid, rename);
    setRename("");
    await refresh(account.uuid);
  });

  const upload = (file: File | undefined) => run(async () => {
    if (!file || !selected) return;
    if (file.size > MAX_SKIN) throw new Error("A skin deve ter no máximo 64 KB.");
    await api.setOfflineSkin(selected.uuid, await readBase64(file));
    setRevision((r) => r + 1);
  });

  const remove = () => run(async () => {
    if (!selected) return;
    await api.removeAccount(selected.uuid);
    setRemoving(false);
    await refresh();
  });

  return (
    <section className="page">
      <Banner title="Contas" hue={190} seed={14} />
      {error && <p className="alert error">{error}</p>}
      {status && <p className="alert info">{status}</p>}

      <div className="accounts">
        <aside className="stack">
          <div className="card account-list">
            <h2>Suas contas</h2>
            {accounts.length === 0 && <p className="muted small">Nenhuma conta ainda. Entre com a Microsoft ou crie uma pirata abaixo.</p>}
            {accounts.map((a) => (
              <button key={a.uuid} className={`account-item${a.uuid === selected?.uuid ? " selected" : ""}`} onClick={() => { setSelectedUuid(a.uuid); setRemoving(false); }}>
                <Face uuid={a.uuid} revision={revision} name={a.username} />
                <span><strong>{a.username}</strong><small>{a.kind === "offline" ? "Pirata" : "Microsoft"}</small></span>
                {a.uuid === selected?.uuid && <IconCheck />}
              </button>
            ))}
          </div>

          <div className="card stack">
            <h2>Adicionar</h2>
            {!hasMicrosoft && (login && "url" in login ? (
              <div className="login-code">
                <p className="small">Entre na janela da Microsoft.</p>
                <button className="btn small-btn" onClick={() => void openLoginWindow(login.url).catch((e: unknown) => setError(errorText(e)))}>
                  <IconKey /> Abrir a janela de novo
                </button>
                <button className="btn btn-ghost small-btn" disabled={starting} onClick={() => void signIn(true)}>Entrar com código</button>
              </div>
            ) : login ? (
              <div className="login-code">
                <p className="small">{copied ? "Cole o código na janela da Microsoft (Ctrl+V):" : "Digite o código na janela da Microsoft:"}</p>
                <p className="code mono">{login.userCode}</p>
                <button className="btn small-btn" onClick={() => void openMicrosoft(login.userCode)}>
                  <IconKey /> Abrir a janela de novo
                </button>
                <p className="muted small">Aguardando o login…</p>
              </div>
            ) : (
              <button className="btn btn-primary" disabled={starting} onClick={() => void signIn()}>
                <IconKey /> {starting ? "Abrindo…" : "Entrar com a Microsoft"}
              </button>
            ))}
            <div className="joined">
              <input value={nick} maxLength={16} onChange={(e) => setNick(e.target.value)} onKeyDown={(e) => { if (e.key === "Enter") void add(); }} placeholder="Nick de conta pirata" aria-label="Nick offline" />
              <button className="btn" onClick={() => void add()} disabled={busy || !nick} aria-label="Adicionar conta pirata"><IconPlus /></button>
            </div>
          </div>
        </aside>

        <div className="card account-stage">
          <SkinViewer skin={skin} label={selected ? `Skin de ${selected.username}` : "Personagem padrão"} />
          <div className="stack account-detail">
            <div>
              <h2 className="account-name">{selected?.username ?? "Sem conta"}</h2>
              {selected && <span className={`badge ${selected.kind === "microsoft" ? "ok" : "fallback"}`}>{selected.kind === "microsoft" ? "Original" : "Offline"}</span>}
            </div>

            <button className="btn" onClick={() => onNavigate("cosmetics")}><IconShirt /> Ver e editar cosméticos</button>

            {selected?.kind === "offline" && (
              <>
                <label className="btn btn-primary file-btn">
                  <IconUpload /> {busy ? "Aguarde…" : "Enviar skin (PNG)"}
                  <input type="file" accept="image/png" disabled={busy} onChange={(e) => { void upload(e.target.files?.[0]); e.target.value = ""; }} />
                </label>
                <button className="btn" disabled={busy} onClick={() => void run(async () => { await api.removeOfflineSkin(selected.uuid); setRevision((r) => r + 1); })}>Voltar à skin padrão</button>
                <p className="small muted">PNG 64x64 ou 64x32</p>
                <div className="joined">
                  <input value={rename} maxLength={16} onChange={(e) => setRename(e.target.value)} placeholder="Novo nick" aria-label="Novo nick" />
                  <button className="btn" onClick={() => void changeNick()} disabled={busy || !rename}>Trocar</button>
                </div>
              </>
            )}

            {selected && (removing ? (
              <div className="inline">
                <button className="btn btn-danger-solid" onClick={() => void remove()} disabled={busy}><IconTrash /> Confirmar</button>
                <button className="btn btn-ghost" onClick={() => setRemoving(false)}>Cancelar</button>
              </div>
            ) : (
              <button className="btn btn-danger" onClick={() => setRemoving(true)}><IconTrash /> {selected.kind === "microsoft" ? "Desconectar" : "Remover conta"}</button>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
