# Yin Launcher

Launcher de Minecraft Java Edition com o **Yin-Client** como integração principal.
Esta pasta contém o **núcleo** (TypeScript puro, sem UI). A interface em Tauri + Svelte
e o projeto `src-tauri/` virão em seguida, chamando estas funções pelo IPC.

## Arquitetura

```
UI (Tauri + Svelte)  ──IPC──▶  núcleo (src/core)
                               ├─ offline.ts       UUID offline (MD5 v3) e validação do nick
                               ├─ microsoftAuth.ts Device Code → Xbox → XSTS → Minecraft → posse do jogo
                               ├─ yinClient.ts     manifesto do Yin-Client com timeout e fallback
                               ├─ versions.ts      manifesto oficial, inheritsFrom, bibliotecas, assets
                               ├─ downloader.ts    pool concorrente, retry, sha1/sha256, .part atômico
                               ├─ zip.ts           leitura de ZIP/JAR, extração de natives sem path traversal
                               ├─ rules.ts         regras os/arch/features
                               ├─ java.ts          detecção de Java e versão exigida
                               ├─ yinBuild.ts      instala o jar do Yin (e extras) em mods/
                               ├─ launch.ts        argumentos JVM/jogo, redação de tokens, runner
                               └─ session.ts       fluxo "Jogar" de ponta a ponta
```

## Fluxo "Jogar"

1. Renova a conta Microsoft se o token estiver perto de expirar (`refreshMicrosoftAccount`).
2. Busca `version_manifest_v2.json`, resolve a versão e baixa o JSON dela.
3. Mescla `inheritsFrom` (Fabric/Forge) e baixa cliente, bibliotecas e assets com hash.
4. Extrai os natives para a pasta da versão, pulando `META-INF/`.
5. Instala o Yin-Client em `mods/` (se houver build para a versão). Se o site não responder, o jogo abre sem ele e o motivo aparece nas notas.
6. Escolhe o Java pelo `javaVersion` oficial (fallback por faixa de versão) e inicia o processo. Tokens saem redigidos dos logs.

## Estrutura de dados

```
<dataDir>/
  instances/<id>/      gameDir isolado por instância (mods/, config/, resourcepacks/, shaderpacks/)
  versions/<versão>/   <versão>.json, <versão>.jar, natives/
  libraries/           caminho Maven
  assets/indexes/      índices de assets
  assets/objects/      objetos por hash (2 primeiros caracteres como pasta)
  runtimes/            Java baixado pelo launcher (quando implementado)
  accounts/            contas (tokens cifrados na UI — a fazer)
  cache/               manifestos e downloads temporários
```

## Yin-Client: contrato com o site

O conector busca `launcher/manifest.json` na base `https://lvmmkkj.github.io/Yin-Client/`.
**Esse arquivo ainda não existe no site.** Enquanto não existir, o launcher usa o
manifesto local (se configurado) ou informa que o Yin-Client está indisponível.

```json
{
  "version": "0.18.0",
  "minecraft": {
    "1.8.9": { "jar": "launcher/builds/1.8.9/yinclient-0.18.0.jar", "sha256": "<64 hex>", "loader": "forge" }
  },
  "notes": "Texto curto para a tela inicial"
}
```

`extras` (lista de `{ path, sha256 }`) permite publicar mods adicionais junto com o jar.

## Desenvolvimento

```powershell
cd yin-launcher
npm install
npm test
```

Os testes (`src/test/core.test.ts`) cobrem UUID offline, regras, extração segura, Java,
coordenadas Maven, natives, argumentos, redação de tokens, o conector do Yin e o
mapeamento de erros do XSTS. Eles não baixam nada da rede.

## Pendências conhecidas

- A janela Tauri foi compilada (`cargo check`), mas ainda não foi aberta e testada de ponta a ponta.
- Tokens Microsoft ficam cifrados com DPAPI (Windows, usuário atual). Fora do Windows ainda são guardados sem cifra (prefixo `plain:`).
- Java automático só no Windows (zip do Temurin). Em macOS e Linux, instale o Java e aponte na instância.
- `client_id` da Microsoft é o público do PrismLauncher; registrar um app próprio no Azure antes de publicar.
- Não foi testado um login real nem um lançamento real do jogo nesta etapa.

## Casca Tauri (`src-tauri/`)

O Rust inicia `dist/host/main.js` com `node` e repassa as chamadas da interface por JSON
(uma linha por mensagem, `src/host/main.ts`). Os eventos do núcleo (log, progresso,
jogo encerrado) chegam à interface pelo evento `launcher-event`.

O instalador leva o próprio Node.js (`scripts/preparar-node.mjs`), então quem usa não precisa
instalar nada. Ao abrir, ele instala sozinho uma versão nova se houver: para publicar uma, suba o número em `package.json`,
`src-tauri/tauri.conf.json` e `src-tauri/Cargo.toml` antes de criar a etiqueta da versão.
Para compilar: Node.js 20+, Rust e as dependências do Tauri para Windows (WebView2).

```powershell
cd yin-launcher
npm install
npm --prefix ui install
npm run tauri -- dev      # abre a janela com o hot reload da interface
npm run tauri -- build    # gera o instalador NSIS em src-tauri/target/release/bundle
```

Java: se a versão exigida não estiver instalada, o launcher baixa o Temurin (Adoptium) para `runtimes<versão>` e confere o sha256 antes de extrair. Versões modernas (Java 17+) também aceitam uma versão mais nova instalada.

Ajustes (downloads simultâneos, tentativas, tempo limite, argumentos JVM padrão e acento) ficam em `settings.json` na pasta de dados e são aplicados no próximo Jogar.

Dados ficam em `%APPDATA%\YinLauncher` (ou em `YIN_DATA_DIR`, se definida).
