# Yin Launcher

Launcher de Minecraft Java Edition com o **Yin Client** integrado. Janela em Tauri 2,
interface em Svelte 5 e todo o resto em Rust.

## Pastas

```
ui/                 interface (Svelte + Vite + Tailwind)
src-tauri/src/
  native.rs         pedidos da interface (`rpc`)
  play.rs           fluxo "Jogar": conta, versão, arquivos, Yin Client, Java, processo
  manage.rs         versões, pastas, armazenamento, contas, loaders e perfis
  versions.rs       manifesto da Mojang, herança e bibliotecas
  forge.rs, fabric.rs, loaders.rs   Forge, Fabric, Quilt e NeoForge
  java.rs           detecção do Java e download do Temurin
  yin.rs            jars do Yin Client pela última release
  update.rs         atualização do próprio launcher
```

Dados em `%APPDATA%\YinLauncher` (ou na pasta da variável `YIN_DATA_DIR`).

## Rodar e compilar

Precisa de Rust e, só para montar a interface, Node 22 ou mais novo.

```powershell
npm install
npm --prefix ui install
npm run tauri -- dev      # janela com recarga automática
npm run tauri -- build    # instalador em src-tauri/target/release/bundle/nsis/
```

Testes: `cargo test` em `src-tauri/`. A versão precisa ser a mesma em `package.json`,
`src-tauri/Cargo.toml` e `src-tauri/tauri.conf.json` (há um teste que confere).

No navegador (`npm --prefix ui run dev`) a interface usa dados de exemplo, sem gravar nada.
