//! Métodos do `rpc` que já rodam no Rust. Os demais continuam no núcleo TypeScript.
//!
//! Para portar um método: implemente aqui, adicione o nome em `handle` e apague a versão
//! do `src/host/main.ts` quando não houver mais chamadas a ela.

use crate::accounts;
use crate::config;
use crate::instances;
use crate::runs;
use crate::msauth::{self, DeviceCodePrompt};
use serde_json::{json, to_value, Value};
use std::sync::OnceLock;
use tauri::{AppHandle, Emitter};
use tokio::sync::Mutex;

/// Login pelo código de dispositivo em andamento (só um por vez, como no núcleo Node).
fn device_pending() -> &'static Mutex<Option<DeviceCodePrompt>> {
    static SLOT: OnceLock<Mutex<Option<DeviceCodePrompt>>> = OnceLock::new();
    SLOT.get_or_init(|| Mutex::new(None))
}

/// Login pela página em andamento: o `AbortHandle` serve para cancelar quando começa outro.
fn browser_pending() -> &'static Mutex<Option<tokio::task::AbortHandle>> {
    static SLOT: OnceLock<Mutex<Option<tokio::task::AbortHandle>>> = OnceLock::new();
    SLOT.get_or_init(|| Mutex::new(None))
}

/// Avisa a interface sobre o login pelo mesmo evento `ms-login` que o núcleo Node usa.
fn emit_ms_login(app: &AppHandle, data: Value) {
    let _ = app.emit("launcher-event", json!({ "event": "ms-login", "data": data }));
}

/// Com as tokens em mãos, entra no Minecraft, guarda a conta e avisa a interface.
async fn finish_login(app: AppHandle, tokens: Result<msauth::MsTokens, msauth::AuthError>) {
    let result = match tokens {
        Ok(t) => msauth::complete_minecraft_login(&t.access_token, &t.refresh_token).await,
        Err(e) => Err(e),
    };
    match result {
        Ok(account) => {
            let username = account.username.clone();
            let owns_game = account.owns_game;
            match accounts::upsert_microsoft(account) {
                Ok(()) => emit_ms_login(&app, json!({ "status": "ok", "username": username, "ownsGame": owns_game })),
                Err(message) => emit_ms_login(&app, json!({ "status": "error", "message": message })),
            }
        }
        Err(e) => emit_ms_login(&app, json!({ "status": "error", "message": e.message })),
    }
}

fn to_json<T: serde::Serialize>(value: T) -> Result<Value, String> {
    to_value(value).map_err(|e| e.to_string())
}

/// Login pelo código de dispositivo: devolve o código para o usuário digitar.
async fn ms_login_start(app: &AppHandle) -> Result<Value, String> {
    let mut slot = device_pending().lock().await;
    let prompt = match slot.clone() {
        Some(p) => p,
        None => {
            let p = msauth::start_device_code().await.map_err(|e| e.message)?;
            *slot = Some(p.clone());
            let app = app.clone();
            let flow = p.clone();
            tokio::spawn(async move {
                let tokens = msauth::poll_device_token(&flow).await;
                device_pending().lock().await.take();
                finish_login(app, tokens).await;
            });
            p
        }
    };
    let expires_in = ((prompt.expires_at_ms - now()) / 1000).max(0);
    Ok(json!({
        "userCode": prompt.user_code,
        "verificationUri": prompt.verification_uri,
        "expiresInSec": expires_in,
    }))
}

fn now() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

/// Login pela página da Microsoft: devolve o endereço para abrir na janela.
async fn ms_browser_start(app: &AppHandle) -> Result<Value, String> {
    let login = msauth::start_browser_login().await.map_err(|e| e.message)?;
    {
        let mut slot = browser_pending().lock().await;
        if let Some(old) = slot.take() {
            old.abort();
        }
        *slot = Some(login.task.abort_handle());
    }
    let app = app.clone();
    let url = login.url.clone();
    tokio::spawn(async move {
        match login.task.await {
            Ok(tokens) => finish_login(app, tokens).await,
            // Cancelado por outro login: a interface não recebe nada, como no núcleo Node.
            Err(join) if join.is_cancelled() => {}
            Err(_) => emit_ms_login(&app, json!({ "status": "error", "message": "Erro desconhecido durante o login Microsoft." })),
        }
    });
    Ok(json!({ "url": url }))
}

pub fn instances_file() -> std::path::PathBuf {
    config::data_dir().join("instances.json")
}

/// Cria uma instância vanilla (mesmos campos e validações do núcleo antigo).
fn create_instance(params: &Value) -> Result<Value, String> {
    let text = |key: &str| params.get(key).and_then(Value::as_str).unwrap_or("").trim().to_string();
    let name = text("name");
    if name.is_empty() {
        return Err("Campo obrigatório ausente: name".to_string());
    }
    let version = text("minecraftVersion");
    if version.is_empty() {
        return Err("Campo obrigatório ausente: minecraftVersion".to_string());
    }
    let memory = config::read_settings()?.default_memory_mb.clamp(1, i64::from(u32::MAX)) as u32;
    let use_yin = params.get("useYin").and_then(Value::as_bool);
    let root = config::data_dir();
    instances::create_with_options(&instances_file(), &root, &name, &version, memory, use_yin).and_then(to_json)
}

/// Remove uma instância, mas recusa se ela estiver aberta ou abrindo.
fn delete_instance(params: &Value) -> Result<Value, String> {
    let id = params.get("instanceId").and_then(Value::as_str).unwrap_or("").trim().to_string();
    if id.is_empty() {
        return Err("Campo obrigatório ausente: instanceId".to_string());
    }
    if runs::global().is_busy(&id) {
        return Err("Feche o Minecraft desta instância antes de fazer isso.".to_string());
    }
    instances::remove(&instances_file(), &config::data_dir(), &id).map(|_| Value::Null)
}

/// Responde ao método se ele já foi portado; `None` manda o pedido para o núcleo Node.
pub async fn handle(app: &AppHandle, method: &str, params: &Value) -> Option<Result<Value, String>> {
    if method == "play" {
        return crate::play::try_play(app, params).await;
    }
    let result = match method {
        "get_settings" => config::read_settings().and_then(to_json),
        "save_settings" => {
            let raw = params.get("settings").cloned().unwrap_or(Value::Object(Default::default()));
            config::save_settings(&raw).and_then(to_json)
        }
        "reset_settings" => config::reset_settings().and_then(to_json),
        "list_accounts" => accounts::list_all().map(Value::from),
        "add_offline_account" => {
            let name = params.get("username").and_then(Value::as_str).unwrap_or("").trim().to_string();
            if name.is_empty() {
                Err("Campo obrigatório ausente: username".to_string())
            } else {
                accounts::add_offline(&name).and_then(to_json)
            }
        }
        "list_instances" => instances::read_all(&instances_file()).and_then(to_json),
        "create_instance" => create_instance(params),
        "running_instances" => Ok(json!(runs::global().active())),
        "delete_instance" => delete_instance(params),
        "ms_login_start" => ms_login_start(app).await,
        "ms_browser_start" => ms_browser_start(app).await,
        _ => return None,
    };
    Some(result)
}
