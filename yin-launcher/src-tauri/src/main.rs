#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

//! Yin Launcher: janela Tauri e os pedidos da interface (`rpc`), atendidos em `native`.

mod accounts;
mod auth;
mod config;
mod cosmetics;
mod downloader;
mod fabric;
mod forge;
mod game_files;
mod instances;
mod java;
mod launch;
mod loaders;
mod log;
mod manage;
mod mods;
mod msauth;
mod native;
mod news;
mod perf_mods;
mod play;
mod rules;
mod runs;
mod servers;
mod skins;
mod store_lock;
mod update;
mod versions;
mod yin;
mod zip;

use serde_json::Value;
use std::process::Command;
use tauri::{AppHandle, Manager, WebviewUrl, WebviewWindowBuilder};

/// Ponto único de chamada: a interface envia `method` e `params`, recebe `result` ou erro em português.
/// Erros ficam no log do dia.
#[tauri::command]
async fn rpc(app: AppHandle, method: String, params: Value) -> Result<Value, String> {
    let result = native::handle(&app, &method, &params).await;
    if let Err(message) = &result {
        log::append("erro", &format!("{method}: {message}"));
    }
    result
}

/// Página oficial onde a conta Microsoft é autorizada com o código do launcher.
const MS_CODE_URL: &str = "https://www.microsoft.com/link";
const MS_AUTHORIZE_PREFIX: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?";

/// Abre o login da Microsoft em uma janela própria. A janela não tem acesso a nenhum comando do
/// launcher e não guarda a sessão: cada login começa limpo. É `async` porque criar janelas em um
/// comando síncrono trava no Windows.
#[tauri::command]
async fn open_ms_login(app: AppHandle, url: Option<String>) -> Result<(), String> {
    // Sem endereço é o login por código. Fora isso, só a página de login da Microsoft.
    let address = url.unwrap_or_else(|| MS_CODE_URL.to_string());
    if address != MS_CODE_URL && !address.starts_with(MS_AUTHORIZE_PREFIX) {
        return Err("Endereço de login inválido.".to_string());
    }
    let url: tauri::Url = address.parse().map_err(|_| "Endereço de login inválido.".to_string())?;
    if let Some(window) = app.get_webview_window("ms-login") {
        window.navigate(url).map_err(|e| e.to_string())?;
        return window.set_focus().map_err(|e| e.to_string());
    }
    WebviewWindowBuilder::new(&app, "ms-login", WebviewUrl::External(url))
        .title("Entrar com a Microsoft")
        .inner_size(480.0, 660.0)
        .center()
        .incognito(true)
        .build()
        .map(|_| ())
        .map_err(|e| e.to_string())
}

#[tauri::command]
async fn close_ms_login(app: AppHandle) {
    if let Some(window) = app.get_webview_window("ms-login") {
        let _ = window.close();
    }
}

/// Minimiza o launcher ao abrir o jogo e o traz de volta depois.
#[tauri::command]
async fn set_minimized(app: AppHandle, minimized: bool) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = if minimized {
            window.minimize()
        } else {
            window.unminimize().and_then(|_| window.set_focus())
        };
    }
}

/// Baixa o instalador novo, roda em modo passivo (ele reabre o launcher no fim) e fecha este.
#[tauri::command]
async fn apply_update(app: AppHandle) -> Result<(), String> {
    if !runs::global().active().is_empty() {
        return Err("Feche o jogo antes de atualizar o launcher.".into());
    }
    let installer = update::download().await?;
    Command::new(installer)
        .args(["/P", "/R", "/UPDATE"])
        .spawn()
        .map_err(|e| format!("Não foi possível abrir o instalador: {e}"))?;
    app.exit(0);
    Ok(())
}

fn main() {
    // WebKitGTK: sem isto a janela fica preta em várias placas de vídeo (NVIDIA) e máquinas virtuais.
    #[cfg(target_os = "linux")]
    std::env::set_var("WEBKIT_DISABLE_DMABUF_RENDERER", "1");
    tauri::Builder::default()
        .setup(|_| {
            log::prune();
            log::append("launcher", &format!("versão {} iniciada", env!("CARGO_PKG_VERSION")));
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![rpc, open_ms_login, close_ms_login, set_minimized, apply_update])
        .run(tauri::generate_context!())
        .expect("erro ao iniciar o Yin Launcher");
}
