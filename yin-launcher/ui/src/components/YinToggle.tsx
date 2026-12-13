import { LOADER_LABEL } from "../util";

/** Versões que o Yin Client suporta e o loader que cada uma usa (igual ao núcleo do launcher). */
export const YIN_VERSIONS: Record<string, "forge" | "fabric"> = {
  "1.8.9": "forge",
  "1.20.1": "fabric",
  "1.20.4": "fabric",
<<<<<<< HEAD
  "1.21.1": "fabric",
  "1.21.4": "fabric",
  "1.21.8": "fabric",
=======
  "1.21": "fabric",
  "1.21.1": "fabric",
  "1.21.4": "fabric",
  "1.21.6": "fabric",
  "1.21.7": "fabric",
  "1.21.8": "fabric",
  "1.21.9": "fabric",
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
  "1.21.10": "fabric",
  "1.21.11": "fabric",
  "26.1": "fabric",
};

/** Chave do Yin Client numa instância. `loader` é o da instância; "vanilla" quando não tem. */
export function YinToggle({ version, loader, checked, disabled, onChange }: {
  version: string;
  loader: string;
  checked: boolean;
  disabled?: boolean;
  onChange: (on: boolean) => void;
}) {
  const needed = YIN_VERSIONS[version];
  const possible = needed !== undefined && (loader === "vanilla" || loader === needed);
  const base = needed === "forge" ? "Forge" : "Fabric";
  const hint = !needed
    ? `O Yin Client ainda não existe para a ${version}.`
    : !possible
      ? `Na ${version} ele roda em Vanilla ou ${base}, não em ${LOADER_LABEL[loader as keyof typeof LOADER_LABEL] ?? loader}.`
      : loader === "vanilla"
        ? `HUD, cosméticos e otimizações sem instalar outros mods. Por baixo, o launcher usa o ${base} para carregar o client.`
        : `HUD, cosméticos e otimizações junto com os seus mods ${base}.`;
  return (
    <label className={`yin-switch${possible ? "" : " off"}`}>
      <input type="checkbox" role="switch" checked={possible && checked} disabled={disabled || !possible} onChange={(e) => onChange(e.target.checked)} />
      <span className="knob" aria-hidden="true" />
      <span><strong>Yin Client</strong><small>{hint}</small></span>
    </label>
  );
}
