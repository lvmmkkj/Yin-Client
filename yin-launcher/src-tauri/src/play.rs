//! "Jogar": conta, versão (vanilla ou com loader), arquivos, Yin-Client, Java e o processo do jogo.

use crate::accounts;
use crate::config::{self, Settings};
use crate::downloader::Options;
use crate::fabric;
use crate::forge;
use crate::loaders::{self, Log};
use crate::servers;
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
use std::sync::Arc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use tauri::{AppHandle, Emitter, Runtime};

pub const LOADERS: [(&str, &str); 4] = [
    ("fabric", "fabricLoaderVersion"),
    ("forge", "forgeVersionId"),
    ("neoforge", "neoforgeVersionId"),
    ("quilt", "quiltLoaderVersion"),
];

fn now_ms() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_millis() as i64).unwrap_or(0)
}

fn emit<R: Runtime>(app: &AppHandle<R>, event: &str, data: Value) {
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

fn emit_log<R: Runtime>(app: &AppHandle<R>, source: &str, text: &str) {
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

/// Conta pelo uuid: Microsoft primeiro depois offline.
/// Na Microsoft, o token é renovado e gravado antes de qualquer decisão: o refresh token gira a cada uso.
pub(crate) async fn resolve_player(uuid: &str) -> Result<Option<Player>, String> {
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

/// Loader que o próprio perfil instalou.
fn own_loader(instance: &Instance) -> &'static str {
    LOADERS
        .iter()
        .find(|(_, field)| instance.extra.get(*field).is_some_and(|v| v.as_str().is_some_and(|s| !s.is_empty())))
        .map_or("vanilla", |(loader, _)| loader)
}

fn loader_value<'a>(instance: &'a Instance, field: &str) -> &'a str {
    instance.extra.get(field).and_then(Value::as_str).unwrap_or("")
}

/// Responde ao `play`.
pub async fn play<R: Runtime>(app: &AppHandle<R>, params: &Value) -> Result<Value, String> {
    let text = |key: &str| params.get(key).and_then(Value::as_str).map(str::trim).unwrap_or("").to_string();
    let instance_id = text("instanceId");
    let account_uuid = text("accountUuid");
    if instance_id.is_empty() {
        return Err("Campo obrigatório ausente: instanceId".into());
    }
    if account_uuid.is_empty() {
        return Err("Campo obrigatório ausente: accountUuid".into());
    }
    runs::global().begin_start(&instance_id)?;
    let outcome = async {
        let instance = instances::read_all(&instances_file())?
            .into_iter()
            .find(|i| i.id == instance_id)
            .ok_or("Instância não encontrada.")?;
        let server_id = text("serverId");
        let server = if server_id.is_empty() { None } else { Some(servers::enter(&server_id, now_ms())?) };
        let player = resolve_player(&account_uuid).await?.ok_or("Conta não encontrada. Se for Microsoft, entre com ela de novo.")?;
        let repair = params.get("repair").and_then(Value::as_bool) == Some(true);
        start(app, &instance, &config::read_settings()?, &player, server, repair).await
    }
    .await;
    runs::global().end_start(&instance_id);
    outcome.map(|notes| json!({ "notes": notes }))
}

/// Forge 1.8.9 do Yin, instalado na primeira vez.
async fn yin_forge(data_dir: &Path, mc: &str, opts: Options, log: Log) -> Result<VersionJson, String> {
    if let Some(json) = forge::read_installed(data_dir, yin::YIN_FORGE_ID) {
        return Ok(json);
    }
    log("Preparando o Forge que carrega o Yin-Client…");
    let java = java::find_or_install(mc, 8, data_dir, opts, &|t| log(t)).await?;
    let id = forge::install(data_dir, &java, mc, yin::YIN_FORGE_VERSION, opts, log).await?;
    forge::read_installed(data_dir, &id).ok_or_else(|| "A versão do Forge não ficou instalada.".to_string())
}

/// Carrega a versão que vai ser jogada, já com o pai (`inheritsFrom`) resolvido.
async fn load_version(
    data_dir: &Path,
    manifest: &versions::Manifest,
    instance: &Instance,
    underneath: Option<&yin::Edition>,
    opts: Options,
    log: Log,
) -> Result<VersionJson, String> {
    let mc = instance.minecraft_version.as_str();
    let entry = versions::find_version(manifest, mc)
        .cloned()
        .ok_or_else(|| format!("A versão {mc} não existe no manifesto oficial."))?;
    let installed = |id: &str| {
        forge::read_installed(data_dir, id).ok_or_else(|| format!("A versão {id} não está instalada. Instale o loader de novo."))
    };
    let base = match (underneath, own_loader(instance)) {
        // O client entra num perfil Vanilla: o launcher põe o loader por baixo.
        (Some(edition), _) if edition.loader == "fabric" => fabric::load_profile(data_dir, mc, yin::YIN_FABRIC_LOADER).await?,
        (Some(_), _) => yin_forge(data_dir, mc, opts, log).await?,
        (None, "fabric") => fabric::load_profile(data_dir, mc, loader_value(instance, "fabricLoaderVersion")).await?,
        (None, "quilt") => loaders::quilt_profile(data_dir, mc, loader_value(instance, "quiltLoaderVersion")).await?,
        (None, "neoforge") => installed(loader_value(instance, "neoforgeVersionId"))?,
        (None, "forge") => installed(loader_value(instance, "forgeVersionId"))?,
        (None, _) => versions::fetch_version_json(&entry, data_dir, opts).await?,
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

async fn start<R: Runtime>(
    app: &AppHandle<R>,
    instance: &Instance,
    settings: &Settings,
    player: &Player,
    server: Option<(String, i64)>,
    repair: bool,
) -> Result<Vec<String>, String> {
    let data_dir = config::data_dir();
    let opts = Options {
        concurrency: settings.download_concurrency.clamp(1, 64) as usize,
        retries: settings.retries.clamp(0, 10) as u32,
        timeout: Duration::from_secs(settings.network_timeout_sec.clamp(5, 300) as u64),
    };
    let mc = instance.minecraft_version.as_str();
    let log: Log = {
        let app = app.clone();
        Arc::new(move |text: &str| emit_log(&app, "launcher", text))
    };

    let manifest = versions::fetch_manifest().await?;
    let install_yin = instance.use_yin.unwrap_or(settings.install_yin);
    let remove_yin = instance.use_yin == Some(false);
    let edition = yin::edition(mc);
    // O client só entra onde ele roda: sem loader (o launcher põe um por baixo) ou com o loader certo.
    let own = own_loader(instance);
    let with_yin = install_yin && edition.as_ref().is_some_and(|e| own == "vanilla" || own == e.loader);
    let underneath = edition.as_ref().filter(|_| with_yin && own == "vanilla");

    let json = load_version(&data_dir, &manifest, instance, underneath, opts, log.clone()).await?;

    // O Java escolhido na instância vale mais que o do Modo Avançado.
    let java_path: PathBuf = if let Some(path) = instance.java_path.as_deref().filter(|p| !p.is_empty()) {
        PathBuf::from(path)
    } else if settings.advanced_mode && !settings.java_path.is_empty() {
        if !Path::new(&settings.java_path).is_file() {
            return Err("O Java definido no Modo Avançado não existe. Corrija o caminho ou restaure os padrões.".into());
        }
        PathBuf::from(&settings.java_path)
    } else {
        let major = json.java_version.as_ref().map(|j| j.major_version).unwrap_or_else(|| java::required_major(mc));
        java::find_or_install(mc, major, &data_dir, opts, &|t| log(t)).await?
    };

    let ctx = rules::current_context();
    let plan = game_files::plan(&json, &data_dir, &ctx)?;
    let legacy = game_files::download(&plan, opts, repair, |p| {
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

    let mut notes = Vec::new();
    let (folder, now) = (game_dir.clone(), now_ms());
    match tauri::async_runtime::spawn_blocking(move || backup_saves(&folder, now)).await {
        Ok(Ok(true)) => notes.push("Cópia de segurança dos mundos feita.".to_string()),
        Ok(Ok(false)) => {}
        Ok(Err(reason)) => notes.push(format!("Os mundos não foram copiados: {reason}")),
        Err(e) => notes.push(format!("Os mundos não foram copiados: {e}")),
    }

    // Yin-Client: instala, ou tira o jar antigo quando não deve haver client.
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
        notes.push(match &edition {
            Some(e) => format!(
                "O Yin-Client na {mc} precisa de Vanilla ou {}. O jogo abriu sem o client.",
                if e.loader == "forge" { "Forge" } else { "Fabric" }
            ),
            None => format!("O Yin-Client não existe para a {mc}. O jogo abriu sem o client."),
        });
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

    // Linux: a tela de carregamento do Forge 1.8.9 desenha em outra thread e às vezes derruba o X11.
    // Só cria o arquivo; quem já escolheu fica como está.
    let splash = game_dir.join("config").join("splash.properties");
    if cfg!(target_os = "linux") && mc == "1.8.9" && !splash.exists() {
        let _ = std::fs::create_dir_all(game_dir.join("config")).and_then(|_| std::fs::write(&splash, "enabled=false\n"));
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
    Ok(notes)
}

const KEEP_BACKUPS: usize = 3;

/// Copia saves/ para backups-yin/<milissegundos> quando algum mundo mudou desde a última cópia,
/// guardando só as mais novas. Devolve se copiou.
fn backup_saves(game_dir: &Path, now: i64) -> Result<bool, String> {
    let saves = game_dir.join("saves");
    let Ok(worlds) = std::fs::read_dir(&saves) else { return Ok(false) };
    let changed = worlds
        .flatten()
        .filter_map(|w| std::fs::metadata(w.path().join("level.dat")).and_then(|m| m.modified()).ok())
        .filter_map(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
        .map(|d| d.as_millis() as i64)
        .max();
    let Some(changed) = changed else { return Ok(false) };
    let root = game_dir.join("backups-yin");
    let mut kept: Vec<i64> = std::fs::read_dir(&root)
        .map(|rd| rd.flatten().filter_map(|e| e.file_name().to_string_lossy().parse().ok()).collect())
        .unwrap_or_default();
    kept.sort_unstable();
    if kept.last().is_some_and(|last| changed <= *last) {
        return Ok(false);
    }
    // Só ganha o nome numérico quando completa: uma cópia pela metade nunca conta.
    let partial = root.join("parcial");
    let _ = std::fs::remove_dir_all(&partial);
    copy_missing(&saves, &partial)?;
    std::fs::rename(&partial, root.join(now.to_string())).map_err(|e| e.to_string())?;
    kept.push(now);
    for old in kept.iter().take(kept.len().saturating_sub(KEEP_BACKUPS)) {
        std::fs::remove_dir_all(root.join(old.to_string())).map_err(|e| e.to_string())?;
    }
    Ok(true)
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

    #[test]
    fn loader_vem_do_campo_instalado() {
        let instance = |extra: &str| -> Instance {
            serde_json::from_str(&format!(r#"{{"id":"i","name":"n","minecraftVersion":"1.21.4","gameDir":"g"{extra}}}"#)).unwrap()
        };
        assert_eq!(own_loader(&instance("")), "vanilla");
        assert_eq!(own_loader(&instance(r#","fabricLoaderVersion":"0.16""#)), "fabric");
        assert_eq!(own_loader(&instance(r#","neoforgeVersionId":"neoforge-21.4.1""#)), "neoforge");
        assert_eq!(own_loader(&instance(r#","forgeVersionId":null"#)), "vanilla");
    }

    #[test]
    fn backup_so_quando_muda_e_guarda_tres() {
        let dir = std::env::temp_dir().join(format!("yin-bkp-{}", rand::random::<u64>()));
        assert!(!backup_saves(&dir, 1).unwrap(), "sem mundos não há o que copiar");
        std::fs::create_dir_all(dir.join("saves").join("m")).unwrap();
        std::fs::write(dir.join("saves").join("m").join("level.dat"), "x").unwrap();
        let later = now_ms() + 60_000;
        assert!(backup_saves(&dir, later).unwrap());
        assert!(!backup_saves(&dir, later + 1).unwrap(), "nada mudou");
        // Cópias antigas fazem o mundo parecer novo outra vez.
        std::fs::remove_dir_all(dir.join("backups-yin")).unwrap();
        for stamp in [1, 2, 3] {
            std::fs::create_dir_all(dir.join("backups-yin").join(stamp.to_string())).unwrap();
        }
        assert!(backup_saves(&dir, later).unwrap());
        let root = dir.join("backups-yin");
        assert!(!root.join("1").exists() && root.join("2").exists());
        assert!(root.join(later.to_string()).join("m").join("level.dat").is_file());
        std::fs::remove_dir_all(&dir).ok();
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

/// Abre o 1.8.9 com o Yin-Client de verdade, pelo mesmo caminho do botão Jogar. Baixa tudo, por isso
/// só roda a pedido (é o teste do Mac e do Linux no CI):
/// `cargo test abre_o_jogo_de_verdade -- --ignored --nocapture`.
#[cfg(test)]
mod de_verdade {
    use super::*;
    use std::sync::mpsc;
    use tauri::Listener;

    #[test]
    #[ignore]
    fn abre_o_jogo_de_verdade() {
        let dir = std::env::temp_dir().join(format!("yin-de-verdade-{}", now_ms()));
        std::env::set_var("YIN_DATA_DIR", &dir);
        let app = tauri::test::mock_app();
        let handle = app.handle().clone();
        let (send, lines) = mpsc::channel::<String>();
        handle.listen_any("launcher-event", move |event| {
            let _ = send.send(event.payload().to_string());
        });

        let account = accounts::add_offline("Testador").unwrap();
        let instance = instances::create(&instances_file(), &dir.join("instances"), "teste", "1.8.9", 1536).unwrap();
        let params = json!({ "instanceId": instance.id, "accountUuid": account.uuid });
        let notes = tauri::async_runtime::block_on(play(&handle, &params)).unwrap();
        println!("{notes}");

        let limit = std::time::Instant::now() + Duration::from_secs(600);
        loop {
            let line = lines.recv_timeout(limit.saturating_duration_since(std::time::Instant::now())).expect("o jogo não abriu a tempo");
            if !line.contains("\"progress\"") {
                println!("{line}");
            }
            assert!(!line.contains("\"exited\""), "o jogo fechou antes de abrir");
            if line.contains("Yin Client iniciado") {
                break;
            }
        }
        std::thread::sleep(Duration::from_secs(30));
        assert!(lines.try_iter().all(|line| !line.contains("\"exited\"")), "o jogo fechou depois de abrir");
        if let Ok(shot) = std::env::var("YIN_TEST_SHOT") {
            let (tool, args): (&str, &[&str]) = if cfg!(target_os = "macos") { ("screencapture", &["-x"]) } else { ("import", &["-window", "root"]) };
            let _ = std::process::Command::new(tool).args(args).arg(shot).status();
        }
    }
}
