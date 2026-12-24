//! Métodos do `rpc` chamados pela interface.

use crate::accounts;
use crate::config;
use crate::loaders;
use crate::manage;
use crate::servers;
use crate::update;
use crate::instances;
use crate::mods;
use crate::skins;
use crate::yin;
use crate::cosmetics;
use crate::news;
use crate::runs;
use crate::msauth::{self, DeviceCodePrompt};
use serde_json::{json, to_value, Value};
use std::path::Path;
use std::sync::OnceLock;
use tauri::{AppHandle, Emitter};
use tokio::sync::Mutex;

/// Login pelo código de dispositivo em andamento (só um por vez).
fn device_pending() -> &'static Mutex<Option<DeviceCodePrompt>> {
    static SLOT: OnceLock<Mutex<Option<DeviceCodePrompt>>> = OnceLock::new();
    SLOT.get_or_init(|| Mutex::new(None))
}

/// Login pela página em andamento: o `AbortHandle` serve para cancelar quando começa outro.
fn browser_pending() -> &'static Mutex<Option<tokio::task::AbortHandle>> {
    static SLOT: OnceLock<Mutex<Option<tokio::task::AbortHandle>>> = OnceLock::new();
    SLOT.get_or_init(|| Mutex::new(None))
}

/// Avisa a interface sobre o login pelo evento `ms-login`.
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
            // Cancelado por outro login: a interface não recebe nada.
            Err(join) if join.is_cancelled() => {}
            Err(_) => emit_ms_login(&app, json!({ "status": "error", "message": "Erro desconhecido durante o login Microsoft." })),
        }
    });
    Ok(json!({ "url": url }))
}

pub fn instances_file() -> std::path::PathBuf {
    config::data_dir().join("instances.json")
}

/// Cria uma instância vanilla.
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

fn required(params: &Value, key: &str) -> Result<String, String> {
    match params.get(key).and_then(Value::as_str).map(str::trim) {
        Some(v) if !v.is_empty() => Ok(v.to_string()),
        _ => Err(format!("Campo obrigatório ausente: {key}")),
    }
}

fn optional(params: &Value, key: &str) -> Option<String> {
    params.get(key).and_then(Value::as_str).map(str::trim).filter(|v| !v.is_empty()).map(String::from)
}

/// Instância pelo id, sem exigir loader.
fn find_instance(params: &Value) -> Result<instances::Instance, String> {
    let id = required(params, "instanceId")?;
    instances::read_all(&instances_file())?
        .into_iter()
        .find(|i| i.id == id)
        .ok_or_else(|| "Instância não encontrada.".to_string())
}

/// Instância com loader de mods. Sem loader, pede para instalar um antes.
fn modded_instance(params: &Value) -> Result<(instances::Instance, &'static str), String> {
    let instance = find_instance(params)?;
    // Sem loader próprio, um perfil com o Yin Client ligado roda no loader do client.
    let use_yin = instance.use_yin.unwrap_or(config::read_settings()?.install_yin);
    let client_loader = use_yin.then(|| yin::edition(&instance.minecraft_version)).flatten().map(|e| e.loader);
    let loader = mods::instance_loader(&instance.extra).or(client_loader).ok_or_else(|| {
        "Instale um loader (Fabric, Forge, NeoForge ou Quilt) nesta instância antes de adicionar mods.".to_string()
    })?;
    Ok((instance, loader))
}

async fn mods_search(params: &Value) -> Result<Value, String> {
    let (instance, loader) = modded_instance(params)?;
    let query: String = params.get("query").and_then(Value::as_str).unwrap_or("").trim().chars().take(100).collect();
    let game_version = match params.get("gameVersion") {
        None => Some(instance.minecraft_version.clone()),
        Some(_) => optional(params, "gameVersion"),
    };
    let mod_loader = match params.get("loader") {
        None => Some(loader.to_string()),
        Some(_) => optional(params, "loader"),
    };
    let category = optional(params, "category");
    let sort = params.get("sort").and_then(Value::as_str).filter(|s| mods::SORTS.contains(s)).unwrap_or("relevance");
    let page = params.get("page").and_then(Value::as_f64).map(|p| p.floor().max(1.0) as u32).unwrap_or(1);
    const PAGE_SIZE: u32 = 20;
    let options = mods::SearchOptions {
        game_version: game_version.as_deref(),
        loader: mod_loader.as_deref(),
        category: category.as_deref(),
        sort,
        offset: (page - 1) * PAGE_SIZE,
        limit: PAGE_SIZE,
    };
    let mut out = mods::search(&query, &options).await?;
    out["page"] = json!(page);
    out["pageSize"] = json!(PAGE_SIZE);
    Ok(out)
}

async fn mods_versions(params: &Value) -> Result<Value, String> {
    let (instance, loader) = modded_instance(params)?;
    let project = required(params, "projectId")?;
    let list = mods::list_versions(&project, &instance.minecraft_version, loader).await?;
    Ok(Value::Array(list))
}

async fn mods_install(params: &Value) -> Result<Value, String> {
    let (instance, loader) = modded_instance(params)?;
    let project = required(params, "projectId")?;
    let chosen = optional(params, "versionId");
    let installed = mods::install(
        Path::new(&instance.game_dir),
        &instance.minecraft_version,
        loader,
        &project,
        chosen.as_deref(),
        mods::net_options(),
    )
    .await?;
    to_json(installed)
}

async fn mods_update(params: &Value) -> Result<Value, String> {
    let (instance, loader) = modded_instance(params)?;
    if runs::global().is_busy(&instance.id) {
        return Err("Feche o Minecraft desta instância antes de fazer isso.".into());
    }
    let dir = Path::new(&instance.game_dir);
    to_json(mods::update_all(dir, &instance.minecraft_version, loader, mods::net_options()).await?)
}

async fn mods_installed(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    let _guard = mods::mods_lock().lock().await;
    to_json(mods::read_installed(Path::new(&instance.game_dir))?)
}

async fn mods_set_enabled(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    let project = required(params, "projectId")?;
    let enabled = params.get("enabled").and_then(Value::as_bool) == Some(true);
    let _guard = mods::mods_lock().lock().await;
    let dir = Path::new(&instance.game_dir);
    let mut installed = mods::read_installed(dir)?;
    let index = installed
        .iter()
        .position(|m| m.project_id == project)
        .ok_or_else(|| "Mod não encontrado nesta instância.".to_string())?;
    mods::set_file_enabled(dir, &installed[index], enabled)?;
    installed[index].enabled = Some(enabled);
    mods::write_installed(dir, &installed)?;
    to_json(installed)
}

async fn mods_remove(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    let project = required(params, "projectId")?;
    let _guard = mods::mods_lock().lock().await;
    let dir = Path::new(&instance.game_dir);
    let installed = mods::read_installed(dir)?;
    let Some(target) = installed.iter().find(|m| m.project_id == project).cloned() else {
        return to_json(installed);
    };
    mods::remove_file(dir, &target.file_name)?;
    let rest: Vec<_> = installed.into_iter().filter(|m| m.project_id != project).collect();
    mods::write_installed(dir, &rest)?;
    to_json(rest)
}

async fn account_skin(params: &Value) -> Result<Value, String> {
    let uuid = required(params, "uuid")?;
    let is_microsoft = accounts::list_microsoft_meta()?
        .iter()
        .any(|a| a.get("uuid").and_then(Value::as_str) == Some(uuid.as_str()));
    let data_dir = config::data_dir();
    if is_microsoft {
        if let Some(skin) = skins::fetch_mojang(&uuid).await {
            return Ok(skin);
        }
        return Ok(skins::default_skin(&uuid).await.unwrap_or(Value::Null));
    }
    match skins::read_skin(&data_dir, &uuid)? {
        Some(png) => Ok(json!({ "dataUrl": skins::data_url(&png) })),
        None => Ok(skins::default_skin(&uuid).await.unwrap_or(Value::Null)),
    }
}

async fn set_offline_skin(params: &Value) -> Result<Value, String> {
    let uuid = required(params, "uuid")?;
    let encoded = required(params, "dataBase64")?;
    let data = base64::Engine::decode(&base64::engine::general_purpose::STANDARD, encoded.as_bytes()).unwrap_or_default();
    if let Some(error) = skins::validate_png(&data) {
        return Err(error.to_string());
    }
    let exists = accounts::read_offline()?.iter().any(|a| a.uuid == uuid);
    if !exists {
        return Err("Conta offline não encontrada.".into());
    }
    skins::write_skin(&config::data_dir(), &uuid, &data)?;
    Ok(json!({ "dataUrl": skins::data_url(&data), "maxBytes": skins::MAX_SKIN_BYTES }))
}

fn get_offline_skin(params: &Value) -> Result<Value, String> {
    let uuid = required(params, "uuid")?;
    Ok(match skins::read_skin(&config::data_dir(), &uuid)? {
        Some(png) => json!({ "dataUrl": skins::data_url(&png), "maxBytes": skins::MAX_SKIN_BYTES }),
        None => Value::Null,
    })
}

fn remove_offline_skin(params: &Value) -> Result<Value, String> {
    let uuid = required(params, "uuid")?;
    skins::remove_skin(&config::data_dir(), &uuid)?;
    Ok(Value::Null)
}

fn get_cosmetics(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    cosmetics::read(Path::new(&instance.game_dir), &instance.minecraft_version)
}

fn save_cosmetics(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    if runs::global().is_busy(&instance.id) {
        return Err("Feche o Minecraft desta instância antes de fazer isso.".into());
    }
    let enabled = params.get("enabled").and_then(Value::as_bool) == Some(true);
    let settings = params.get("settings").and_then(Value::as_object).cloned().unwrap_or_default();
    cosmetics::write(Path::new(&instance.game_dir), &instance.minecraft_version, enabled, &settings)?;
    Ok(Value::Null)
}

fn cape_images(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    cosmetics::images(Path::new(&instance.game_dir), &instance.minecraft_version)
}

fn accept_cape_rules(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    cosmetics::accept_rules(Path::new(&instance.game_dir), &instance.minecraft_version)?;
    Ok(Value::Null)
}

fn add_cape_image(params: &Value) -> Result<Value, String> {
    let instance = find_instance(params)?;
    let data = required(params, "data")?;
    let data = data.strip_prefix("data:image/png;base64,").ok_or("Imagem inválida.")?;
    let png = base64::Engine::decode(&base64::engine::general_purpose::STANDARD, data).map_err(|_| "Imagem inválida.")?;
    let name = cosmetics::add_image(Path::new(&instance.game_dir), &instance.minecraft_version, &required(params, "name")?, &png)?;
    Ok(Value::String(name))
}

/// Token renovado de uma conta Microsoft; as capas da Mojang só existem nela.
async fn mojang_token(params: &Value) -> Result<String, String> {
    match crate::play::resolve_player(&required(params, "uuid")?).await? {
        Some(player) if player.microsoft => Ok(player.token),
        _ => Err("Capas da Mojang só existem em contas Microsoft.".into()),
    }
}

async fn mojang_capes(params: &Value) -> Result<Value, String> {
    let capes = crate::msauth::list_capes(&mojang_token(params).await?).await.map_err(|e| e.message)?;
    Ok(Value::Array(capes))
}

async fn set_mojang_cape(params: &Value) -> Result<Value, String> {
    let token = mojang_token(params).await?;
    let cape = optional(params, "capeId");
    crate::msauth::set_cape(&token, cape.as_deref()).await.map_err(|e| e.message)?;
    Ok(Value::Null)
}

async fn install_loader(app: &AppHandle, loader: &'static str, params: &Value) -> Result<Value, String> {
    manage::install_loader(app, loader, find_instance(params)?, optional(params, "version")).await
}

async fn list_loader_versions(params: &Value) -> Result<Value, String> {
    loaders::list_versions(&required(params, "loader")?, &required(params, "minecraftVersion")?).await
}

/// Resposta a um pedido da interface.
pub async fn handle(app: &AppHandle, method: &str, params: &Value) -> Result<Value, String> {
    match method {
        "play" => crate::play::play(app, params).await,
        "launcher_update" => Ok(update::check().await),
        "yin_status" => Ok(manage::yin_status().await),
        "available_versions" => Ok(manage::available_versions().await),
        "version_catalog" => Ok(manage::version_catalog().await),
        "yin_online" => Ok(manage::yin_online().await),
        "open_support" => manage::open_support(),
        "open_data_folder" => manage::open_data_folder(),
        "storage_usage" => tauri::async_runtime::spawn_blocking(manage::storage_usage).await.map_err(|e| e.to_string()),
        "remove_account" => manage::remove_account(&required(params, "uuid")?),
        "rename_offline_account" => manage::rename_offline_account(&required(params, "uuid")?, &required(params, "username")?),
        "list_servers" => servers::list().map(Value::from),
        "add_server" => servers::add(&required(params, "name")?, &required(params, "address")?),
        "remove_server" => servers::remove(&required(params, "id")?).map(|_| Value::Null),
        "server_status" => servers::status(&required(params, "id")?).await,
        "list_loader_versions" => list_loader_versions(params).await,
        "install_fabric" => install_loader(app, "fabric", params).await,
        "install_forge" => install_loader(app, "forge", params).await,
        "install_neoforge" => install_loader(app, "neoforge", params).await,
        "install_quilt" => install_loader(app, "quilt", params).await,
        "update_instance" => manage::update_instance(&required(params, "instanceId")?, params),
        "open_instance_folder" => {
            manage::open_instance_folder(&find_instance(params)?, &optional(params, "sub").unwrap_or_default())
        }
        "clone_instance" => {
            let (source, name) = (required(params, "sourceId")?, required(params, "name")?);
            tauri::async_runtime::spawn_blocking(move || manage::clone_instance(&source, &name))
                .await
                .map_err(|e| e.to_string())?
        }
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
        "news" => Ok(news::news().await),
        "releases" => Ok(news::releases().await),
        "account_skin" => account_skin(params).await,
        "set_offline_skin" => set_offline_skin(params).await,
        "get_offline_skin" => get_offline_skin(params),
        "remove_offline_skin" => remove_offline_skin(params),
        "get_cosmetics" => get_cosmetics(params),
        "save_cosmetics" => save_cosmetics(params),
        "cape_images" => cape_images(params),
        "accept_cape_rules" => accept_cape_rules(params),
        "add_cape_image" => add_cape_image(params),
        "mojang_capes" => mojang_capes(params).await,
        "set_mojang_cape" => set_mojang_cape(params).await,
        "mods_search" => mods_search(params).await,
        "mods_versions" => mods_versions(params).await,
        "mods_installed" => mods_installed(params).await,
        "mods_install" => mods_install(params).await,
        "mods_set_enabled" => mods_set_enabled(params).await,
        "mods_remove" => mods_remove(params).await,
        "mods_update" => mods_update(params).await,
        "ms_login_start" => ms_login_start(app).await,
        "ms_browser_start" => ms_browser_start(app).await,
        _ => Err(format!("Método desconhecido: {method}")),
    }
}
