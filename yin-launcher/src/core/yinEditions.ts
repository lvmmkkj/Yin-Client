/**
 * Versões do Minecraft que o Yin Client suporta, com o loader de cada uma.
 * O Yin Client é um mod: mesmo numa instância "Vanilla" ele roda sobre o Forge
 * (1.8.9) ou o Fabric, que o launcher coloca por baixo só na hora de jogar.
 */
export interface YinEdition {
  loader: "forge" | "fabric";
<<<<<<< HEAD
  /** Fabric API exigida pelo client nesta versão, com a soma do arquivo. */
  fabricApi?: { version: string; sha256: string };
=======
  /** Fabric API exigida pelo client nesta versão, com a soma opcional do arquivo. */
  fabricApi?: { version: string; sha256?: string };
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
}

export const YIN_FABRIC_LOADER = "0.20.1";
export const YIN_FORGE_VERSION = "11.15.1.2318";
export const YIN_FORGE_ID = "1.8.9-forge1.8.9-11.15.1.2318-1.8.9";

<<<<<<< HEAD
const fabric = (version: string, sha256: string): YinEdition => ({ loader: "fabric", fabricApi: { version, sha256 } });
=======
const fabric = (version: string, sha256?: string): YinEdition => ({
  loader: "fabric",
  fabricApi: sha256 ? { version, sha256 } : { version },
});
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)

export const YIN_EDITIONS: Record<string, YinEdition> = {
  "1.8.9": { loader: "forge" },
  "1.20.1": fabric("0.92.13+1.20.1", "a3800ddf4f17e659702a3dd3df7cf8422d7362be257bbe56770b530487f682ca"),
  "1.20.4": fabric("0.97.3+1.20.4", "5c11c93b21e0fbcd83dd11c6059479143f3d422bceac4153c3e55806ba9371f1"),
<<<<<<< HEAD
  "1.21.1": fabric("0.116.19+1.21.1", "45eaea339da225d036151f1781566fd57359679f565e4677e040e448617db86d"),
  "1.21.4": fabric("0.119.4+1.21.4", "d183bacb845167f09264c2f90322b7ecffe8826debda6f60e597889264bef4af"),
  "1.21.8": fabric("0.136.1+1.21.8", "24c2c9c7fa1f969982ddf142a5f17b356b88a5eb1cb1ece9c287a588f3451233"),
=======
  "1.21": fabric("0.102.0+1.21"),
  "1.21.1": fabric("0.116.19+1.21.1", "45eaea339da225d036151f1781566fd57359679f565e4677e040e448617db86d"),
  "1.21.4": fabric("0.119.4+1.21.4", "d183bacb845167f09264c2f90322b7ecffe8826debda6f60e597889264bef4af"),
  "1.21.6": fabric("0.128.1+1.21.6"),
  "1.21.7": fabric("0.129.0+1.21.7"),
  "1.21.8": fabric("0.136.1+1.21.8", "24c2c9c7fa1f969982ddf142a5f17b356b88a5eb1cb1ece9c287a588f3451233"),
  "1.21.9": fabric("0.133.14+1.21.9"),
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
  "1.21.10": fabric("0.138.4+1.21.10", "4dd5d07067d5cf3e874d2780806c3da223819d39b28d6296c1005a36f2d0a5e4"),
  "1.21.11": fabric("0.141.7+1.21.11", "63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be"),
  "26.1": fabric("0.155.4+26.1.2", "f040cd5cc5c0f8f904eb0129157006f7fc260c5b64a44965bcd2c72ae7b624a6"),
};

export function fabricApiUrl(version: string): string {
  const name = encodeURIComponent(version);
  return `https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/${name}/fabric-api-${name}.jar`;
}
