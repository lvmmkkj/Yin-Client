import { useEffect, useState } from "react";
import { EFFECTS, SLOTS, type Look } from "../skin/catalog";

export const PALETTE = [
  "#FFFFFF", "#B9BFCC", "#23252E", "#E5484D", "#8B2C4A", "#F29A4B", "#F5C84C", "#FFE27A",
  "#6FD28A", "#2F6B4A", "#4CD3F0", "#3B82F6", "#2D4A7A", "#8B7BFF", "#F272B6", "#7A5C3A",
];

/** Do mais escuro ao mais claro, a partir da cor escolhida. */
function shades(hex: string): string[] {
  const rgb = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
  return [-0.55, -0.3, 0.25, 0.55].map((amount) => "#" + rgb
    .map((p) => Math.round(amount < 0 ? p * (1 + amount) : p + (255 - p) * amount).toString(16).padStart(2, "0"))
    .join("").toUpperCase());
}

function ColorRow({ label, value, onPick }: { label: string; value: string; onPick: (color: string) => void }) {
  const [text, setText] = useState(value);
  useEffect(() => setText(value), [value]);
  return (
    <div className="color-row">
      <span className="small muted">{label}</span>
      <div className="color-choices">
        {PALETTE.map((color) => (
          <button key={color} type="button" className={`swatch${value === color ? " selected" : ""}`} style={{ background: color }} onClick={() => onPick(color)} aria-label={`${label} ${color}`} title={color} />
        ))}
        <input type="color" className="swatch-custom" value={value.toLowerCase()} onChange={(e) => onPick(e.target.value.toUpperCase())} aria-label={`${label}: outra cor`} title="Outra cor" />
        <input className="hex mono" value={text} maxLength={7} spellCheck={false} aria-label={`${label}: código`}
          onChange={(e) => {
            const typed = e.target.value.trim();
            setText(typed);
            const match = /^#?([0-9a-f]{6})$/i.exec(typed);
            if (match) onPick(`#${match[1]!.toUpperCase()}`);
          }}
          onBlur={() => setText(value)} />
      </div>
    </div>
  );
}

/** Cor, tons, efeito e segunda cor do lugar escolhido. */
export function ColorPanel({ look, slot, onChange }: { look: Look; slot: number; onChange: (change: Partial<Look>) => void }) {
  const at = <T,>(list: T[], value: T) => list.map((old, i) => (i === slot ? value : old));
  const color = look.colors[slot]!;
  const effect = look.effects[slot]!;
  const pick = (value: string) => onChange({ colors: at(look.colors, value) });

  return (
    <div className="color-panel">
      <div className="color-row">
        <span className="small muted">Efeito</span>
        <div className="color-choices">
          <div className="segmented">
            {EFFECTS.map((name) => (
              <button key={name} type="button" aria-pressed={effect === name} className={effect === name ? "active" : ""} onClick={() => onChange({ effects: at(look.effects, name) })}>{name}</button>
            ))}
          </div>
        </div>
      </div>

      {effect !== "Arco-íris" && (
        <>
          <ColorRow label="Cor" value={color} onPick={pick} />
          <div className="color-row">
            <span className="small muted">Tons</span>
            <div className="color-choices">
              {shades(color).map((tone, i) => (
                <button key={i} type="button" className="swatch" style={{ background: tone }} onClick={() => pick(tone)} aria-label={`Tom ${tone}`} title={tone} />
              ))}
            </div>
          </div>
        </>
      )}
      {effect === "Duas cores" && <ColorRow label="2ª cor" value={look.seconds[slot]!} onPick={(value) => onChange({ seconds: at(look.seconds, value) })} />}
      {slot === 0 && <ColorRow label="Desenho" value={look.detail} onPick={(detail) => onChange({ detail })} />}

      <div className="color-actions">
        <button type="button" className="pill" onClick={() => onChange({
          colors: SLOTS.map(() => color),
          effects: SLOTS.map(() => effect),
          seconds: SLOTS.map(() => look.seconds[slot]!),
        })}>Usar esta cor em tudo</button>
        <button type="button" className="pill" onClick={() => onChange({
          colors: at(look.colors, SLOTS[slot]!.initialColor),
          effects: at(look.effects, "Fixa"),
        })}>Cor original</button>
      </div>
    </div>
  );
}
