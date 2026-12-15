/** Tipos centrais compartilhados pelo núcleo do Yin Launcher. */

export type AccountKind = "microsoft" | "offline";

export interface MicrosoftAccount {
  kind: "microsoft";
  uuid: string;
  username: string;
  accessToken: string;
  refreshToken: string;
  /** Epoch em ms em que o accessToken do Minecraft expira. */
  expiresAt: number;
  /** Se o perfil possui o jogo; false impede o lançamento. */
  ownsGame: boolean;
}

export interface OfflineAccount {
  kind: "offline";
  uuid: string;
  username: string;
}

export type Account = MicrosoftAccount | OfflineAccount;

/** Resultado de um lançamento que falhou por motivo conhecido. */
export type AuthErrorCode =
  | "NO_XBOX_ACCOUNT"
  | "REGION_BLOCKED"
  | "ADULT_VERIFICATION"
  | "CHILD_ACCOUNT"
  | "NOT_OWNED"
  | "TOKEN_EXPIRED"
  | "NETWORK"
  | "UNKNOWN";

export interface VersionManifestEntry {
  id: string;
  type: "release" | "snapshot" | "old_alpha" | "old_beta";
  url: string;
  sha1: string;
  releaseTime: string;
}

export interface VersionManifest {
  latest: { release: string; snapshot: string };
  versions: VersionManifestEntry[];
}

export interface Rule {
  action: "allow" | "disallow";
  os?: { name?: string; arch?: string; version?: string };
  features?: Record<string, boolean>;
}

export interface Library {
  name: string;
  downloads?: {
    artifact?: { path: string; url: string; sha1: string; size: number };
    classifiers?: Record<string, { path: string; url: string; sha1: string; size: number }>;
  };
  natives?: Record<string, string>;
  extract?: { exclude?: string[] };
  rules?: Rule[];
  url?: string;
}

export type ArgumentValue = string | { rules?: Rule[]; value: string | string[] };

export interface VersionJson {
  id: string;
  type: string;
  mainClass: string;
  assetIndex: { id: string; url: string; sha1: string; size: number; totalSize: number };
  assets: string;
  downloads: { client: { url: string; sha1: string; size: number } };
  libraries: Library[];
  javaVersion?: { component: string; majorVersion: number };
  arguments?: { game: ArgumentValue[]; jvm: ArgumentValue[] };
  /** Formato antigo (1.12 e anteriores), usado pela 1.8.9. */
  minecraftArguments?: string;
  inheritsFrom?: string;
}

export interface AssetIndex {
  objects: Record<string, { hash: string; size: number }>;
  /** Versões até a 1.7.2 leem os arquivos pelo nome, numa pasta "virtual". */
  virtual?: boolean;
  /** Versões anteriores à 1.6 leem os arquivos da pasta resources/ da instância. */
  map_to_resources?: boolean;
}

export interface YinManifest {
  /** Versão do Yin-Client disponível. */
  version: string;
  /** Versões do Minecraft suportadas, por id. */
  minecraft: Record<string, YinBuild>;
  /** Changelog curto para a tela inicial. */
  notes?: string;
}

export interface YinBuild {
  /** Caminho relativo à base do site, ex.: "builds/1.8.9/yinclient.jar". */
  jar: string;
  sha256: string;
  /** Arquivos extras (mods, configs) copiados para a pasta mods/ da instância. */
  extras?: { path: string; sha256: string }[];
  loader: "vanilla" | "forge" | "fabric";
}

export interface JavaRuntime {
  path: string;
  majorVersion: number;
  vendor: string;
}

export interface InstanceConfig {
  id: string;
  name: string;
  minecraftVersion: string;
  gameDir: string;
  jvmArgs: string[];
  minMemoryMb: number;
  maxMemoryMb: number;
  javaPath?: string;
  yinBuild?: string;
  /** Liga ou desliga o Yin-Client nesta instância. Sem valor, vale o ajuste do launcher. */
  useYin?: boolean;
  /** Versão do Fabric Loader instalada nesta instância. Ausente quando é vanilla. */
  fabricLoaderVersion?: string;
  /** Id da versão Forge instalada (ex.: 1.20.1-forge-47.4.28). Ausente quando não é Forge. */
  forgeVersionId?: string;
  /** Versão instalada do NeoForge (id da versão, ex.: neoforge-21.1.268). */
  neoforgeVersionId?: string;
  /** Versão do Quilt Loader instalada na instância. */
  quiltLoaderVersion?: string;
}

export type LogSource = "launcher" | "game-out" | "game-err";

export interface LogLine {
  source: LogSource;
  text: string;
  at: number;
}

export interface ProgressEvent {
  stage: string;
  done: number;
  total: number;
}

export interface VersionCatalogEntry {
  id: string;
  type: VersionManifestEntry["type"];
  releaseTime: string;
  popular: boolean;
}

export interface VersionCatalog {
  versions: VersionCatalogEntry[];
  latest: { release: string; snapshot: string };
  source: "remote" | "cache" | "fallback";
}
