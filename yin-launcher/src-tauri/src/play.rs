//! "Jogar" no Rust. Cobre instâncias vanilla, com ou sem Yin-Client (Forge 1.8.9 ou Fabric com
//! mods de desempenho), com conta offline ou Microsoft. O resto continua no núcleo Node: loaders
//! que exigem processadores, NeoForge, Quilt, servidor favorito e prioridade de processo.
//! `try_play` devolve `None` quando o pedido não se encaixa, ou quando não há Java instalado
//! (aí o Node baixa o Temurin). Nada é alterado antes dessa decisão.

use crate::accounts;
use crate::config::{self, Settings};
use crate::downloader::Options;
use crate::fabric;
use crate::forge;
use crate::game_files;
use crate::instances::{self, Instance};
use crate::java;
use crate::launch::{self, LaunchInput, Window};
use crate::msauth;
use crate::perf_mods;
use crate::native::instances_file;
use crate::rules;
use crate::runs;
use crate::versions::{self, VersionJson};
use crate::yin;
use crate::zip;
use serde_json::{json, Value};
use std::path::{Path, PathBuf};
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use tauri::{AppHandle, Emitter};

const LOADER_FIELDS: [&str; 4] = ["fabricLoaderVersion", "forgeVersionId", "neoforgeVersionId", "quiltLoaderVersion"];

fn now_ms() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_millis() as i64).unwrap_or(0)
}

fn emit(app: &AppHandle, event: &str, data: Value) {
    match event {
        "log" => {
            let source = data.get("source").and_then(Value::as_str).unwrap_or("jogo");
            let text = data.get("text").and_then(Value::as_str).unwrap_or("");
            crate::log::append(source, text);
        }
        "started" | "exited" => crate::log::append("launcher", &format!("{event} {data}")),
        _ => {}
    }
    let _ = app.emit("launcher-event", json!({ "event": event, "data": data }));
}

fn emit_log(app: &AppHandle, source: &str, text: &str) {
    emit(app, "log", json!({ "source": source, "text": text, "at": now_ms() }));
}

/// Quem joga: conta Microsoft (já renovada) ou offline.
pub struct Player {
    pub username: String,
    pub uuid: String,
    /// Token real na Microsoft; vazio no offline (o jogo recebe "0").
    pub token: String,
    pub microsoft: bool,
}

/// Conta pelo uuid: Microsoft primeiro (como o núcleo antigo), depois offline.
/// Na Microsoft, o token é renovado e gravado antes de qualquer decisão: o refresh token gira a cada uso.
async fn resolve_player(uuid: &str) -> Result<Option<Player>, String> {
    // Arquivo de contas Microsoft ilegível não pode travar uma conta offline: só falha se a escolhida for Microsoft.
    let microsoft = match accounts::read_microsoft() {
        Ok(list) => list,
        Err(error) => {
            return match accounts::read_offline()?.into_iter().find(|a| a.uuid == uuid) {
                Some(a) => Ok(Some(Player { username: a.username, uuid: a.uuid, token: String::new(), microsoft: false })),
                None => Err(error),
            };
        }
    };
    if let Some(account) = microsoft.into_iter().find(|a| a.uuid == uuid) {
        let renewed = msauth::refresh_if_needed(account).await.map_err(|e| e.message)?;
        if !renewed.owns_game {
            return Err("Esta conta Microsoft não possui o Minecraft Java Edition.".into());
        }
        accounts::upsert_microsoft(renewed.clone())?;
        return Ok(Some(Player { username: renewed.username, uuid: renewed.uuid, token: renewed.access_token, microsoft: true }));
    }
    Ok(accounts::read_offline()?
        .into_iter()
        .find(|a| a.uuid == uuid)
        .map(|a| Player { username: a.username, uuid: a.uuid, token: String::new(), microsoft: false }))
}

/// Só entra aqui o que este caminho sabe fazer igual ao núcleo antigo.
fn eligible(instance: &Instance, _settings: &Settings, _params: &Value) -> bool {
    let loader_set = LOADER_FIELDS.iter().any(|k| instance.extra.get(*k).is_some_and(|v| !v.is_null()));
    instance.loader == "vanilla" && !loader_set
}

/// Servidor salvo pelo id: devolve host e porta e conta a entrada (playCount, lastPlayedAt).
fn resolve_server(params: &Value) -> Result<Option<(String, i64)>, String> {
    let Some(id) = params.get("serverId").and_then(Value::as_str).filter(|s| !s.is_empty()) else {
        return Ok(None);
    };
    let file = config::data_dir().join("servers.json");
    let mut list: Vec<Value> = match config::read_json(&file)? {
        Some(Value::Array(items)) => items,
        _ => Vec::new(),
    };
    let entry = list
        .iter_mut()
        .find(|s| s.get("id").and_then(Value::as_str) == Some(id))
        .ok_or_else(|| "Servidor não encontrado.".to_string())?;
    let host = entry.get("host").and_then(Value::as_str).unwrap_or("").to_string();
    let port = entry.get("port").and_then(Value::as_i64).unwrap_or(25565);
    let count = entry.get("playCount").and_then(Value::as_i64).unwrap_or(0) + 1;
    entry["playCount"] = json!(count);
    entry["lastPlayedAt"] = json!(now_ms());
    config::write_json(&file, &list)?;
    Ok(Some((host, port)))
}

/// Responde ao `play` se der para fazer aqui; `None` manda o pedido para o Node.
pub async fn try_play(app: &AppHandle, params: &Value) -> Option<Result<Value, String>> {
    let instance_id = params.get("instanceId").and_then(Value::as_str)?.trim().to_string();
    let account_uuid = params.get("accountUuid").and_then(Value::as_str)?.trim().to_string();
    let settings = config::read_settings().ok()?;
    let instance = instances::read_all(&instances_file()).ok()?.into_iter().find(|i| i.id == instance_id)?;
    if !eligible(&instance, &settings, params) {
        return None;
    }
    // Servidor favorito: a contagem de entradas sobe antes de tudo, como no núcleo antigo.
    let server = match resolve_server(params) {
        Ok(server) => server,
        Err(message) => return Some(Err(message)),
    };
    if let Err(message) = runs::global().begin_start(&instance_id) {
        return Some(Err(message));
    }
    let outcome = match resolve_player(&account_uuid).await {
        Ok(Some(player)) => play_native(app, &instance, &settings, &player, server).await,
        Ok(None) => Ok(None),
        Err(message) => Err(message),
    };
    runs::global().end_start(&instance_id);
    match outcome {
        Ok(Some(notes)) => Some(Ok(json!({ "notes": notes }))),
        Ok(None) => None,
        Err(message) => Some(Err(message)),
    }
}

/// Carrega a versão que vai ser jogada: o Forge do Yin (1.8.9) ou o JSON vanilla, já com o pai resolvido.
async fn load_version(data_dir: &Path, manifest: &versions::Manifest, instance: &Instance, with_yin: bool, opts: Options) -> Result<VersionJson, String> {
    let entry = versions::find_version(manifest, &instance.minecraft_version)
        .cloned()
        .ok_or_else(|| format!("A versão {} não existe no manifesto oficial.", instance.minecraft_version))?;
    let base = match yin::edition(&instance.minecraft_version) {
        Some(ed) if with_yin && ed.loader == "fabric" => {
            fabric::load_profile(data_dir, &instance.minecraft_version, yin::YIN_FABRIC_LOADER).await?
        }
        _ if with_yin => forge::ensure_legacy(data_dir, &instance.minecraft_version, yin::YIN_FORGE_VERSION, yin::YIN_FORGE_ID, opts).await?,
        _ => versions::fetch_version_json(&entry, data_dir, opts).await?,
    };
    match base.inherits_from.clone() {
        Some(parent_id) => {
            let parent_entry = versions::find_version(manifest, &parent_id)
                .cloned()
                .ok_or_else(|| format!("Versão pai {parent_id} não encontrada no manifesto oficial."))?;
            let parent = versions::fetch_version_json(&parent_entry, data_dir, opts).await?;
            versions::resolve(base, &|id| if id == parent_id { Ok(parent.clone()) } else { Err(format!("Versão pai {id} não encontrada.")) })
        }
        None => Ok(base),
    }
}

/// Ok(None): sem Java instalado para esta versão. Ok(Some(notas)): jogo iniciado.
async fn play_native(
    app: &AppHandle,
    instance: &Instance,
    settings: &Settings,
    player: &Player,
    server: Option<(String, i64)>,
) -> Result<Option<Vec<String>>, String> {
    let data_dir = config::data_dir();
    let opts = Options {
        concurrency: settings.download_concurrency.clamp(1, 64) as usize,
        retries: settings.retries.clamp(0, 10) as u32,
        timeout: Duration::from_secs(settings.network_timeout_sec.clamp(5, 300) as u64),
    };
    let mc = instance.minecraft_version.as_str();

    let manifest = versions::fetch_manifest().await?;
    let install_yin = instance.use_yin.unwrap_or(settings.install_yin);
    let remove_yin = instance.use_yin == Some(false);
    let edition = yin::edition(mc);
    let with_yin = install_yin && edition.is_some();

    let json = load_version(&data_dir, &manifest, instance, with_yin, opts).await?;

    // Java antes de baixar o restante: se não houver, o Node cuida (baixa o Temurin).
    let java_path: PathBuf = if let Some(path) = instance.java_path.as_deref().filter(|p| !p.is_empty()) {
        PathBuf::from(path)
    } else if settings.advanced_mode && !settings.java_path.is_empty() {
        if !Path::new(&settings.java_path).is_file() {
            return Err("O Java definido no Modo Avançado não existe. Corrija o caminho ou restaure os padrões.".into());
        }
        PathBuf::from(&settings.java_path)
    } else {
        let major = json.java_version.as_ref().map(|j| j.major_version).unwrap_or_else(|| java::required_major(mc));
        let runtimes = tauri::async_runtime::spawn_blocking(java::detect).await.map_err(|e| e.to_string())?;
        match java::pick(&runtimes, major) {
            Some(runtime) => runtime.path,
            None => return Ok(None),
        }
    };

    let ctx = rules::current_context();
    let plan = game_files::plan(&json, &data_dir, &ctx)?;
    let legacy = game_files::download(&plan, opts, |p| {
        emit(app, "progress", json!({ "stage": p.stage, "done": p.done, "total": p.total }));
    })
    .await?;

    // Natives: pasta limpa, depois extrai cada JAR de natives respeitando as exclusões.
    let natives = launch::natives_dir(&data_dir, &json.id);
    let _ = std::fs::remove_dir_all(&natives);
    std::fs::create_dir_all(&natives).map_err(|e| e.to_string())?;
    for lib in plan.libraries.iter().filter(|l| l.native) {
        let exclude: Vec<&str> = lib.exclude.iter().map(String::as_str).collect();
        zip::extract_natives(&data_dir.join("libraries").join(&lib.path), &natives, &exclude)?;
    }

    let game_dir = PathBuf::from(&instance.game_dir);
    std::fs::create_dir_all(&game_dir).map_err(|e| e.to_string())?;

    // Yin-Client: instala, ou tira o jar antigo quando não deve haver client.
    let mut notes = Vec::new();
    if with_yin {
        match yin::fetch_manifest().await {
            Err(reason) => notes.push(format!("Yin-Client não foi atualizado: {reason}")),
            Ok(yin_manifest) => match yin_manifest.minecraft.get(mc) {
                None => notes.push(format!("A última versão do Yin-Client não traz o {mc}.")),
                Some(build) => {
                    yin::install_build(&game_dir, build, opts).await?;
                    notes.push(format!("Yin-Client {} instalado.", yin_manifest.version));
                }
            },
        }
    } else if install_yin {
        yin::remove_build(&game_dir, "")?;
        notes.push(format!("O Yin-Client não existe para a {mc}. O jogo abriu sem o client."));
    } else if remove_yin {
        yin::remove_build(&game_dir, "")?;
    }
    // Fabric com Yin: os mods de desempenho entram junto (ou saem de cena, sem apagar, se desligados).
    if with_yin && edition.as_ref().is_some_and(|e| e.loader == "fabric") {
        match perf_mods::sync(&game_dir, mc, settings.performance_mods, opts).await {
            Ok(added) if !added.is_empty() => notes.push(format!("Mods de desempenho instalados: {}.", added.join(", "))),
            Ok(_) => {}
            Err(reason) => notes.push(format!("Os mods de desempenho não foram baixados: {reason}")),
        }
    }

    if let Some(legacy) = legacy.as_ref().filter(|l| l.map_to_resources) {
        copy_missing(&legacy.dir, &game_dir.join("resources"))?;
    }

    // JVM: padrão do launcher (modo avançado) e suavização, sem repetir o que a instância já tem.
    let advanced = settings.advanced_mode;
    let defaults: Vec<String> = if advanced { settings.default_jvm_args.split_whitespace().map(String::from).collect() } else { Vec::new() };
    let mut combined = launch::with_smooth_flags(&[defaults, instance.jvm_args.clone()].concat(), settings.smooth_java);
    combined.retain(|a| !instance.jvm_args.contains(a));
    let jvm: Vec<String> = [combined, instance.jvm_args.clone()].concat();

    let minimum = if advanced { settings.min_memory_mb } else { 0 };
    let min_memory = if minimum > 0 { minimum.min(i64::from(instance.max_memory_mb)) } else { i64::from(instance.min_memory_mb) };
    let extra_game: Vec<String> = if advanced { settings.game_args.split_whitespace().map(String::from).collect() } else { Vec::new() };
    let window = Window { width: settings.game_width, height: settings.game_height, fullscreen: settings.fullscreen };

    let input = LaunchInput {
        json: &json,
        game_dir: &game_dir,
        client_jar: &plan.client_jar,
        libraries: &plan.libraries,
        lib_root: &data_dir.join("libraries"),
        assets_dir: &plan.assets_dir,
        game_assets_dir: legacy.as_ref().map(|l| l.dir.as_path()),
        natives_dir: &natives,
        username: &player.username,
        uuid: &player.uuid,
        access_token: &player.token,
        user_type: if player.microsoft { "msa" } else { "legacy" },
        min_memory_mb: min_memory,
        max_memory_mb: i64::from(instance.max_memory_mb),
        jvm_args: &jvm,
        server: server.as_ref().map(|(host, port)| (host.as_str(), *port)),
        window: Some(&window),
        extra_game_args: &extra_game,
        ctx: &ctx,
    };
    let args = launch::build_args(&input);

    let started_at = now_ms();
    let file = instances_file();
    instances::update_stored(&file, &instance.id, |i| i.last_played = Some(started_at as u64))?;

    let secrets: Vec<String> = if player.microsoft { vec![player.token.clone()] } else { Vec::new() };
    let mut child = launch::spawn(&java_path, &args, &game_dir)?;
    let priority = if advanced { settings.process_priority.as_str() } else { "normal" };
    if priority != "normal" && !launch::set_priority(&child, priority) {
        notes.push("O sistema não deixou mudar a prioridade do jogo.".to_string());
    }
    if let Some(out) = child.stdout.take() {
        let app = app.clone();
        launch::pipe(out, secrets.clone(), move |line| emit_log(&app, "game-out", &line));
    }
    if let Some(err) = child.stderr.take() {
        let app = app.clone();
        launch::pipe(err, secrets, move |line| emit_log(&app, "game-err", &line));
    }
    runs::global().apply_event("started", &json!({ "instanceId": instance.id }));
    emit(app, "started", json!({ "instanceId": instance.id }));

    let app = app.clone();
    let id = instance.id.clone();
    std::thread::spawn(move || {
        let code = child.wait().ok().and_then(|s| s.code()).unwrap_or(-1);
        runs::global().apply_event("exited", &json!({ "instanceId": id, "code": code }));
        let minutes = ((now_ms() - started_at).max(0) as f64 / 60_000.0).round() as u64;
        let _ = instances::update_stored(&file, &id, |i| i.playtime_minutes += minutes);
        emit_log(&app, "launcher", &format!("Jogo encerrado (código {code})."));
        emit(&app, "exited", json!({ "instanceId": id, "code": code }));
    });
    Ok(Some(notes))
}

/// Copia `src` para `dst` sem sobrescrever o que já existe (como `fs.cp` com `force: false`).
fn copy_missing(src: &Path, dst: &Path) -> Result<(), String> {
    std::fs::create_dir_all(dst).map_err(|e| e.to_string())?;
    for entry in std::fs::read_dir(src).map_err(|e| e.to_string())?.flatten() {
        let from = entry.path();
        let to = dst.join(entry.file_name());
        if from.is_dir() {
            copy_missing(&from, &to)?;
        } else if !to.exists() {
            if let Some(parent) = to.parent() {
                std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
            }
            std::fs::copy(&from, &to).map_err(|e| e.to_string())?;
        }
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn instance(extra: &str, mc: &str) -> Instance {
        let value: Value = serde_json::from_str(&format!(
            r#"{{"id":"i","name":"n","minecraftVersion":"{mc}","gameDir":"g","loader":"vanilla"{extra}}}"#
        ))
        .unwrap();
        serde_json::from_value(value).unwrap()
    }

    fn settings(install_yin: bool) -> Settings {
        Settings { install_yin, ..Settings::default() }
    }

    #[test]
    fn vanilla_sem_yin_e_sem_servidor_vai_para_o_rust() {
        let params = json!({"instanceId": "i", "accountUuid": "u"});
        assert!(eligible(&instance("", "1.21.4"), &settings(false), &params));
    }

    #[test]
    fn yin_com_forge_ou_fabric_vai_para_o_rust() {
        let params = json!({"instanceId": "i", "accountUuid": "u"});
        assert!(eligible(&instance("", "1.8.9"), &settings(true), &params));
        assert!(eligible(&instance("", "1.21.4"), &settings(true), &params));
    }

    #[test]
    fn loader_vai_pelo_node_servidor_e_prioridade_nao() {
        let params = json!({"instanceId": "i", "accountUuid": "u"});
        assert!(!eligible(&instance(r#","fabricLoaderVersion":"0.15""#, "1.21.4"), &settings(false), &params));
        assert!(!eligible(&instance(r#","loader":"fabric""#, "1.21.4"), &settings(false), &params));
        let with_server = json!({"instanceId": "i", "accountUuid": "u", "serverId": "s1"});
        assert!(eligible(&instance("", "1.21.4"), &settings(false), &with_server));
        let mut s = settings(false);
        s.advanced_mode = true;
        s.process_priority = "high".into();
        assert!(eligible(&instance("", "1.21.4"), &s, &params));
    }

    #[test]
    fn useyin_da_instancia_tem_prioridade_sobre_o_padrao() {
        let params = json!({"instanceId": "i", "accountUuid": "u"});
        // Instância com Yin desligado: não precisa do Node mesmo que o padrão seja ligar.
        assert!(eligible(&instance(r#","useYin":false"#, "1.8.9"), &settings(true), &params));
    }

    #[test]
    fn copia_sem_sobrescrever() {
        let root = std::env::temp_dir().join(format!("yin-copy-{}", rand::random::<u64>()));
        let src = root.join("src");
        let dst = root.join("dst");
        std::fs::create_dir_all(src.join("sub")).unwrap();
        std::fs::write(src.join("a.txt"), "novo").unwrap();
        std::fs::write(src.join("sub").join("b.txt"), "b").unwrap();
        std::fs::create_dir_all(&dst).unwrap();
        std::fs::write(dst.join("a.txt"), "antigo").unwrap();
        copy_missing(&src, &dst).unwrap();
        assert_eq!(std::fs::read_to_string(dst.join("a.txt")).unwrap(), "antigo");
        assert_eq!(std::fs::read_to_string(dst.join("sub").join("b.txt")).unwrap(), "b");
        std::fs::remove_dir_all(&root).ok();
    }
}
