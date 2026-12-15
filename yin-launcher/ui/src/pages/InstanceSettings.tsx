import { useRunning } from "../running";
import { useEffect, useState } from "react";
import { api, type InstanceView } from "../bridge";
import { errorText, LOADER_LABEL, playWithDefaultAccount, versionHue } from "../util";
import type { Page } from "../App";
import { Banner } from "../components/Art";
import { Modal } from "../components/Modal";
import { IconBack, IconBolt, IconBox, IconCopy, IconFolder, IconPlay, IconSave, IconShirt, IconSliders, IconTrash } from "../components/Icons";
import { ModsPanel } from "./Mods";
import { YinToggle } from "../components/YinToggle";

/** Mods de desempenho oferecidos nas instâncias Fabric (identificadores do Modrinth). */
const BOOSTERS = [
  { id: "AANobbMI", name: "Sodium" },
  { id: "gvQqBUqZ", name: "Lithium" },
  { id: "uXXizFIs", name: "FerriteCore" },
  { id: "5ZwdcRci", name: "ImmediatelyFast" },
];

const MEMORY = [1024, 2048, 3072, 4096, 6144, 8192, 12288, 16384];

const FOLDERS = [
  { sub: "", label: "Pasta do jogo" },
  { sub: "mods", label: "Mods" },
  { sub: "saves", label: "Mundos" },
  { sub: "screenshots", label: "Capturas" },
  { sub: "resourcepacks", label: "Texturas" },
];

export function InstancePage({ instanceId, onNavigate, onCosmetics, onOpen }: {
  instanceId: string;
  onNavigate: (p: Page) => void;
  onCosmetics: (instanceId: string) => void;
  onOpen: (instanceId: string) => void;
}) {
  const [instance, setInstance] = useState<InstanceView | null>(null);
  const [tab, setTab] = useState<"general" | "mods">("general");
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [memory, setMemory] = useState(2048);
  const [jvm, setJvm] = useState("");
  const [busy, setBusy] = useState<string | null>(null);
  const running = useRunning();
  const [dialog, setDialog] = useState<"clone" | "delete" | null>(null);
  const [text, setText] = useState("");
  const [yinDefault, setYinDefault] = useState(true);

  useEffect(() => {
    api.getSettings().then((s) => setYinDefault(s.installYin)).catch(() => undefined);
  }, []);

  function show(found: InstanceView): void {
    setInstance(found);
    setName(found.name);
    setMemory(found.maxMemoryMb ?? 2048);
    setJvm((found.jvmArgs ?? []).join(" "));
  }

  useEffect(() => {
    setTab("general");
    setNotice(null);
    api.listInstances()
      .then((list) => {
        const found = list.find((i) => i.id === instanceId);
        if (found) show(found);
        else setError("Instância não encontrada.");
      })
      .catch((e: unknown) => setError(errorText(e)));
  }, [instanceId]);

  async function run(label: string, action: () => Promise<void>): Promise<void> {
    setBusy(label);
    setError(null);
    setNotice(null);
    try {
      await action();
    } catch (e) {
      setError(errorText(e));
      setDialog(null);
    } finally {
      setBusy(null);
    }
  }

  const back = <button className="link back" onClick={() => onNavigate("instances")}><IconBack /> Instâncias</button>;
  if (!instance) {
    return <section className="page">{back}{error ? <p className="alert error">{error}</p> : <p className="muted">Carregando…</p>}</section>;
  }

  const memories = [...new Set([...MEMORY, memory])].sort((a, b) => a - b);

  const save = () => run("save", async () => {
    show(await api.updateInstance(instance.id, { name: name.trim() || instance.name, maxMemoryMb: memory, jvmArgs: jvm }));
    setNotice("Alterações salvas.");
  });

  const boost = () => run("boost", async () => {
    const missing: string[] = [];
    const have = new Set((await api.installedMods(instance.id)).map((m) => m.projectId));
    for (const mod of BOOSTERS) {
      if (have.has(mod.id)) continue;
      try {
        (await api.installMod(instance.id, mod.id)).forEach((m) => have.add(m.projectId));
      } catch {
        missing.push(mod.name);
      }
    }
    setNotice(missing.length ? `Sem versão agora para: ${missing.join(", ")}. O resto está instalado.` : "Mods de desempenho instalados.");
  });

  return (
    <section className="page">
      {back}
      <Banner title={instance.name} text={`Minecraft ${instance.minecraftVersion} · ${LOADER_LABEL[instance.loader]}`} hue={versionHue(instance.minecraftVersion)} seed={versionHue(instance.minecraftVersion) + 3}>
        <button className="btn btn-primary btn-lg" disabled={busy !== null || running.has(instance.id)} onClick={() => void run("play", async () => {
          const message = await playWithDefaultAccount(instance);
          if (message === null) onNavigate("accounts");
          else setNotice(message);
        })}>
          <IconPlay /> {busy === "play" ? "Abrindo…" : running.has(instance.id) ? "Em jogo" : "Jogar"}
        </button>
      </Banner>

      <div className="segmented" role="tablist">
        <button role="tab" aria-selected={tab === "general"} className={tab === "general" ? "active" : ""} onClick={() => setTab("general")}><IconSliders /> Geral</button>
        <button role="tab" aria-selected={tab === "mods"} className={tab === "mods" ? "active" : ""} onClick={() => setTab("mods")}><IconBox /> Mods</button>
      </div>

      {error && <p className="alert error">{error}</p>}
      {notice && <p className="alert info">{notice}</p>}

      {tab === "mods" ? (
        <ModsPanel instance={instance} onInstance={show} onError={setError} />
      ) : (
        <div className="split">
          <div className="card stack">
            <h2>Ajustes</h2>
            <YinToggle
              version={instance.minecraftVersion}
              loader={instance.loader}
              checked={instance.useYin ?? yinDefault}
              disabled={busy !== null}
              onChange={(on) => void run("yin", async () => {
                const saved = await api.updateInstance(instance.id, { useYin: on });
                setInstance(saved);
                setNotice(on ? "Yin Client ligado. Ele entra no próximo Jogar." : "Yin Client desligado. Ele sai no próximo Jogar.");
              })}
            />
            <label>Nome<input value={name} maxLength={40} onChange={(e) => setName(e.target.value)} /></label>
            <label>
              Memória máxima
              <select value={memory} onChange={(e) => setMemory(Number(e.target.value))}>
                {memories.map((m) => <option key={m} value={m}>{m % 1024 === 0 ? `${m / 1024} GB` : `${m} MB`}</option>)}
              </select>
            </label>
            <label>Argumentos do Java só desta instância<input value={jvm} maxLength={500} onChange={(e) => setJvm(e.target.value)} placeholder="Opcional" /></label>
            <div><button className="btn btn-primary" onClick={() => void save()} disabled={busy !== null}><IconSave /> Salvar</button></div>
          </div>

          <div className="stack">
            <div className="card stack">
              <h2>Ações</h2>
              <button className="action" onClick={() => onCosmetics(instance.id)}><IconShirt /><span><strong>Cosméticos</strong><small>Capas, asas e acessórios</small></span></button>
              {instance.loader === "fabric" && (
                <button className="action" onClick={() => void boost()} disabled={busy !== null}><IconBolt /><span><strong>{busy === "boost" ? "Instalando…" : "Mais FPS"}</strong><small>Deixa o jogo mais leve</small></span></button>
              )}
              <button className="action" onClick={() => { setText(`${instance.name} (cópia)`); setDialog("clone"); }}><IconCopy /><span><strong>Duplicar</strong><small>Sem os mundos</small></span></button>
              <button className="action danger" onClick={() => { setText(""); setDialog("delete"); }}><IconTrash /><span><strong>Excluir</strong><small>Apaga a instância e os mundos dela</small></span></button>
            </div>
            <div className="card">
              <h2>Pastas</h2>
              <div className="inline">
                {FOLDERS.map((f) => (
                  <button key={f.sub} className="btn small-btn" onClick={() => void run("folder", () => api.openInstanceFolder(instance.id, f.sub))}><IconFolder /> {f.label}</button>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}

      {dialog === "clone" && (
        <Modal title={`Duplicar ${instance.name}`} onClose={() => { if (!busy) setDialog(null); }}>
          <p className="small muted">Mundos, logs e capturas não são copiados.</p>
          <label className="field">Nome da cópia<input value={text} maxLength={40} onChange={(e) => setText(e.target.value)} autoFocus /></label>
          <button className="btn btn-primary" disabled={busy !== null || !text.trim()} onClick={() => void run("clone", async () => {
            const copy = await api.cloneInstance(instance.id, text.trim());
            setDialog(null);
            onOpen(copy.id);
          })}>
            <IconCopy /> {busy === "clone" ? "Duplicando…" : "Duplicar instância"}
          </button>
        </Modal>
      )}

      {dialog === "delete" && (
        <Modal title={`Excluir ${instance.name}?`} onClose={() => { if (!busy) setDialog(null); }}>
          <p className="alert error">Isto apaga a pasta da instância, com mundos, mods, configurações e capturas. Não dá para desfazer.</p>
          <label className="field">Para confirmar, digite o nome da instância<input value={text} onChange={(e) => setText(e.target.value)} placeholder={instance.name} autoFocus /></label>
          <button className="btn btn-danger-solid" disabled={busy !== null || text.trim() !== instance.name.trim()} onClick={() => void run("delete", async () => {
            await api.deleteInstance(instance.id);
            onNavigate("instances");
          })}>
            <IconTrash /> {busy === "delete" ? "Excluindo…" : "Excluir para sempre"}
          </button>
        </Modal>
      )}
    </section>
  );
}
