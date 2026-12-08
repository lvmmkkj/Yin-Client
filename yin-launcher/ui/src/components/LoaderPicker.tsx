import { useEffect, useState } from "react";
import { api, type LoaderId, type LoaderVersionsView } from "../bridge";

export const LOADER_NAME: Record<LoaderId, string> = { fabric: "Fabric", forge: "Forge", neoforge: "NeoForge", quilt: "Quilt" };

const HINTS: Record<LoaderId, string> = {
  fabric: "Leve e rápido, com muitos mods.",
  forge: "O clássico, com a maior biblioteca.",
  neoforge: "Sucessor do Forge nas versões novas.",
  quilt: "Parecido com o Fabric.",
};

const IDS = Object.keys(LOADER_NAME) as LoaderId[];

export interface LoaderChoice {
  loader: LoaderId | null;
  version: string;
}

/**
 * Uma única lista com o que existe para a versão do jogo: só aparecem os loaders que têm
 * versão publicada para ela. Com `vanilla`, entra também a opção sem mods.
 */
export function LoaderPicker({ minecraftVersion, vanilla = false, disabled = false, value, onChange }: {
  minecraftVersion: string;
  vanilla?: boolean;
  disabled?: boolean;
  value: LoaderChoice;
  onChange: (choice: LoaderChoice) => void;
}) {
  const [found, setFound] = useState<Partial<Record<LoaderId, LoaderVersionsView>> | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (!minecraftVersion) return;
    let cancelled = false;
    setFound(null);
    setFailed(false);
    onChange({ loader: null, version: "" });
    void Promise.allSettled(IDS.map((id) => api.listLoaderVersions(id, minecraftVersion))).then((results) => {
      if (cancelled) return;
      const next: Partial<Record<LoaderId, LoaderVersionsView>> = {};
      results.forEach((r, i) => {
        if (r.status === "fulfilled" && r.value.versions.length > 0) next[IDS[i]!] = r.value;
      });
      setFailed(results.some((r) => r.status === "rejected"));
      setFound(next);
    });
    return () => { cancelled = true; };
    // onChange só avisa quem usa; a busca depende apenas da versão.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [minecraftVersion]);

  const versions = value.loader ? found?.[value.loader]?.versions ?? [] : [];

  return (
    <div className="loader-area">
      <div className="loader-grid" role="radiogroup" aria-label="Como jogar">
        {vanilla && (
          <button type="button" role="radio" aria-checked={value.loader === null} className={`choice${value.loader === null ? " selected" : ""}`} disabled={disabled} onClick={() => onChange({ loader: null, version: "" })}>
            <span className="choice-badge">☯</span>
            <strong>Vanilla</strong>
            <span className="small muted">Só o Yin Client, sem outros mods.</span>
          </button>
        )}
        {found && IDS.filter((id) => found[id]).map((id) => (
          <button
            type="button"
            role="radio"
            aria-checked={value.loader === id}
            key={id}
            className={`choice${value.loader === id ? " selected" : ""}`}
            disabled={disabled}
            onClick={() => onChange({ loader: id, version: found[id]!.recommended ?? found[id]!.versions[0]! })}
          >
            <span className={`choice-badge badge-${id}`}>{LOADER_NAME[id].slice(0, 2)}</span>
            <strong>{LOADER_NAME[id]}</strong>
            <span className="small muted">{HINTS[id]}</span>
          </button>
        ))}
        {!found && <div className="choice skeleton">Procurando loaders para {minecraftVersion}…</div>}
      </div>
      {found && Object.keys(found).length === 0 && !failed && <p className="muted small">Nenhum loader de mods tem versão para o Minecraft {minecraftVersion}.</p>}
      {failed && <p className="muted small">Algum loader não respondeu; confira a internet para ver a lista completa.</p>}
      {value.loader && (
        <label className="field loader-version">
          Versão do {LOADER_NAME[value.loader]}
          <select value={value.version} disabled={disabled} onChange={(e) => onChange({ loader: value.loader, version: e.target.value })}>
            {versions.map((v) => <option key={v} value={v}>{v}{v === versions[0] ? " (mais nova)" : ""}</option>)}
          </select>
        </label>
      )}
    </div>
  );
}

export function installLoader(instanceId: string, loader: LoaderId, version: string) {
  const install = {
    fabric: () => api.installFabric(instanceId, version),
    forge: () => api.installForge(instanceId, version),
    neoforge: () => api.installNeoForge(instanceId, version),
    quilt: () => api.installQuilt(instanceId, version),
  }[loader];
  return install();
}
