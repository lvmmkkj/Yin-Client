/** Texto legível para qualquer erro lançado pelo núcleo ou pela ponte. */
export function errorText(error: unknown): string {
  if (error instanceof Error) {
    return error.message;
  }
  if (typeof error === "string") {
    return error;
  }
  return "Erro inesperado.";
}

/** Formata minutos como "3 h 12 min" ou "45 min". */
export function formatPlaytime(minutes: number): string {
  if (minutes < 60) {
    return `${minutes} min`;
  }
  return `${Math.floor(minutes / 60)} h ${minutes % 60} min`;
}

/** Data relativa curta em português. */
export function formatLastPlayed(at: number | null): string {
  if (at === null) {
    return "Nunca jogada";
  }
  const diff = Date.now() - at;
  const hours = Math.floor(diff / 3_600_000);
  if (hours < 1) {
    return "Há pouco";
  }
  if (hours < 24) {
    return `Há ${hours} h`;
  }
  return `Há ${Math.floor(hours / 24)} dia(s)`;
}
