export const PALETTE = [
  "#FFFFFF", "#B9BFCC", "#23252E", "#E5484D", "#8B2C4A", "#F29A4B", "#F5C84C", "#FFE27A",
  "#6FD28A", "#2F6B4A", "#4CD3F0", "#3B82F6", "#2D4A7A", "#8B7BFF", "#F272B6", "#7A5C3A",
];

/** Do mais escuro ao mais claro, a partir da cor escolhida. */
export function shades(hex: string): string[] {
  const rgb = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
  return [-0.55, -0.3, 0.25, 0.55].map((amount) => "#" + rgb
    .map((p) => Math.round(amount < 0 ? p * (1 + amount) : p + (255 - p) * amount).toString(16).padStart(2, "0"))
    .join("").toUpperCase());
}
