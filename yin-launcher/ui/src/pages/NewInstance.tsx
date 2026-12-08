import { useEffect, useState } from "react";
import { api } from "../bridge";
import { errorText } from "../util";
import { Banner } from "../components/Art";
import { IconBack, IconPlus } from "../components/Icons";
import { YinToggle } from "../components/YinToggle";
import { installLoader, LoaderPicker, LOADER_NAME, type LoaderChoice } from "../components/LoaderPicker";

export function NewInstancePage({ onCreated, onBack }: { onCreated: () => void; onBack: () => void }) {
  const [versions, setVersions] = useState<string[]>([]);
  const [name, setName] = useState("");
  const [version, setVersion] = useState("1.8.9");
  const [choice, setChoice] = useState<LoaderChoice>({ loader: null, version: "" });
  const [useYin, setUseYin] = useState(true);
  const [progress, setProgress] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const busy = progress !== null;

  useEffect(() => {
    api.availableVersions().then((list) => {
      setVersions(list);
      setVersion((current) => (list.includes(current) ? current : list[0] ?? ""));
    }).catch((e: unknown) => setError(errorText(e)));
  }, []);

  useEffect(() => {
    api.getSettings().then((s) => setUseYin(s.installYin)).catch(() => undefined);
  }, []);

  async function create(): Promise<void> {
    if (!name.trim()) {
      setError("Dê um nome para a instância.");
      return;
    }
    setError(null);
    let created = false;
    try {
      setProgress("Criando a instância…");
      const instance = await api.createInstance(name.trim(), version, useYin);
      created = true;
      if (choice.loader) {
        setProgress(`Instalando ${LOADER_NAME[choice.loader]} ${choice.version}. Pode levar alguns minutos.`);
        await installLoader(instance.id, choice.loader, choice.version);
      }
      onCreated();
    } catch (e) {
      setError(created ? `${errorText(e)} A instância foi criada; instale o loader em Configurar → Mods.` : errorText(e));
    } finally {
      setProgress(null);
    }
  }

  return (
    <section className="page">
      <button className="link back" onClick={onBack} disabled={busy}><IconBack /> Instâncias</button>
      <Banner title="Nova instância" hue={150} seed={21} />

      <div className="card new-form">
        <div className="form-row">
          <label className="field">
            Nome
            <input value={name} maxLength={40} onChange={(e) => setName(e.target.value)} placeholder="Ex.: PvP 1.8.9" autoFocus disabled={busy} />
          </label>
          <label className="field">
            Versão do Minecraft
            <select value={version} onChange={(e) => setVersion(e.target.value)} disabled={busy}>
              {versions.map((v) => <option key={v} value={v}>{v}</option>)}
            </select>
          </label>
        </div>

        <h2>Como você quer jogar?</h2>
        <LoaderPicker minecraftVersion={version} vanilla disabled={busy} value={choice} onChange={setChoice} />
        <YinToggle version={version} loader={choice.loader ?? "vanilla"} checked={useYin} disabled={busy} onChange={setUseYin} />

        {error && <p className="alert error">{error}</p>}
        {progress && <p className="alert info">{progress}</p>}
        <div className="form-foot">
          <button className="btn btn-primary btn-lg" onClick={() => void create()} disabled={busy}>
            <IconPlus /> {busy ? "Criando…" : "Criar instância"}
          </button>
        </div>
      </div>
    </section>
  );
}
