/**
 * Ajustes do coletor de lixo para o jogo travar menos: os mesmos do launcher oficial, aceitos do
 * Java 8 em diante. Quem já escolheu um coletor próprio não recebe nada.
 */
const SMOOTH_FLAGS = [
  "-XX:+UnlockExperimentalVMOptions",
  "-XX:+UseG1GC",
  "-XX:G1NewSizePercent=20",
  "-XX:G1ReservePercent=20",
  "-XX:MaxGCPauseMillis=50",
  "-XX:G1HeapRegionSize=32M",
];

export function withSmoothFlags(userArgs: string[], enabled: boolean): string[] {
  const chosen = userArgs.some((a) => /^-XX:\+Use\w*GC$/.test(a));
  return enabled && !chosen ? [...SMOOTH_FLAGS, ...userArgs] : userArgs;
}
