//! Telas de gestão: versões, pastas, armazenamento, contas, loaders e perfis.

use crate::config::{self, data_dir};
use crate::downloader::Options;
use crate::instances::{self, Instance};
use crate::loaders::{self, Log};
use crate::native::instances_file;
use crate::{accounts, fabric, forge, java, runs, skins, versions, yin};
use serde_json::{json, Value};
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::time::Duration;
use tauri::{AppHandle, Emitter};

/// Página de apoio ao desenvolvedor; endereço fixo, a interface não escolhe outro.
const SUPPORT_URL: &str = "https://livepix.gg/lvmmkkj";
/// Jogadores do Yin online agora, contados pelo servidor do client.
const ONLINE_URL: &str = "https://yinclient.discloud.dev/status";
/// Ao duplicar, mundos e registros ficam para trás.
const CLONE_SKIP: [&str; 5] = ["saves", "logs", "crash-reports", "screenshots", "backups-yin"];

pub async fn yin_status() -> Value {
    match yin::fetch_manifest().await {
        Ok(m) => json!({ "kind": "ok", "version": m.version, "notes": m.notes }),
        Err(reason) => json!({ "kind": "unavailable", "reason": reason }),
    }
}

fn catalog_json(entries: Vec<versions::CatalogEntry>, latest: &versions::Latest, source: &str) -> Value {
    let list: Vec<Value> = entries
        .into_iter()
        .map(|e| json!({ "id": e.id, "type": e.kind, "releaseTime": e.release_time, "popular": e.popular }))
        .collect();
    json!({ "versions": list, "latest": { "release": latest.release, "snapshot": latest.snapshot }, "source": source })
}

/// Catálogo da Mojang; sem rede, o último salvo; sem os dois, as versões populares.
pub async fn version_catalog() -> Value {
    let cache = data_dir().join("cache").join("version_manifest_v2.json");
    let parse = |text: &str| serde_json::from_str::<versions::Manifest>(text).ok().filter(|m| !m.versions.is_empty());
    if let Ok(res) = loaders::get(versions::MOJANG_MANIFEST_URL).await {
        if let Ok(text) = res.text().await {
            if let Some(manifest) = parse(&text) {
                if let Some(dir) = cache.parent() {
                    let _ = std::fs::create_dir_all(dir).and_then(|_| std::fs::write(&cache, &text));
                }
                return catalog_json(versions::catalog_from_manifest(&manifest), &manifest.latest, "remote");
            }
        }
    }
    if let Some(manifest) = std::fs::read_to_string(&cache).ok().and_then(|t| parse(&t)) {
        return catalog_json(versions::catalog_from_manifest(&manifest), &manifest.latest, "cache");
    }
    let latest = versions::Latest { release: versions::POPULAR_VERSIONS[versions::POPULAR_VERSIONS.len() - 1].into(), snapshot: String::new() };
    catalog_json(versions::fallback_catalog(), &latest, "fallback")
}

pub async fn available_versions() -> Value {
    let catalog = version_catalog().await;
    let releases = catalog["versions"].as_array().into_iter().flatten().filter(|v| v["type"] == "release").map(|v| v["id"].clone());
    Value::Array(releases.collect())
}

pub async fn yin_online() -> Value {
    let fetch = async {
        let client = crate::downloader::client();
        let res = client.get(ONLINE_URL).timeout(Duration::from_secs(6)).header("User-Agent", "YinLauncher").send().await.ok()?;
        res.status().is_success().then_some(())?;
        res.json::<Value>().await.ok()
    };
    match fetch.await {
        Some(data) => json!({ "online": data["online"].as_u64().unwrap_or(0), "recorde": data["recorde"].as_u64().unwrap_or(0) }),
        None => Value::Null,
    }
}

/// Abre uma pasta ou endereço com o programa padrão do sistema.
fn open(target: &str) -> Result<(), String> {
    let opener = if cfg!(windows) { "explorer.exe" } else if cfg!(target_os = "macos") { "open" } else { "xdg-open" };
    std::process::Command::new(opener).arg(target).spawn().map(|_| ()).map_err(|e| e.to_string())
}

fn open_folder(folder: &Path) -> Result<(), String> {
    std::fs::create_dir_all(folder).map_err(|e| e.to_string())?;
    open(&folder.to_string_lossy())
}

pub fn open_support() -> Result<Value, String> {
    open(SUPPORT_URL).map(|_| Value::Null)
}

pub fn open_data_folder() -> Result<Value, String> {
    open_folder(&data_dir()).map(|_| Value::Null)
}

pub fn open_instance_folder(instance: &Instance, sub: &str) -> Result<Value, String> {
    if !["", "mods", "saves", "screenshots", "resourcepacks", "backups-yin"].contains(&sub) {
        return Err("Pasta desconhecida.".into());
    }
    open_folder(&Path::new(&instance.game_dir).join(sub)).map(|_| Value::Null)
}

/// Soma o tamanho dos arquivos de uma pasta. Erros de leitura são ignorados.
fn size_of(path: &Path) -> u64 {
    let Ok(meta) = std::fs::symlink_metadata(path) else { return 0 };
    if !meta.is_dir() {
        return meta.len();
    }
    std::fs::read_dir(path).map(|rd| rd.flatten().map(|e| size_of(&e.path())).sum()).unwrap_or(0)
}

/// Uso de disco por item da pasta de dados. Bloqueia: chame fora da thread da interface.
pub fn storage_usage() -> Value {
    let dir = data_dir();
    let mut items: Vec<(String, u64)> = std::fs::read_dir(&dir)
        .map(|rd| rd.flatten().map(|e| (e.file_name().to_string_lossy().into_owned(), size_of(&e.path()))).collect())
        .unwrap_or_default();
    items.sort_by_key(|item| std::cmp::Reverse(item.1));
    let total: u64 = items.iter().map(|i| i.1).sum();
    let label = |name: &str| match name {
        "instances" => "Instâncias (mundos, configs e mods)",
        "versions" => "Versões do Minecraft",
        "libraries" => "Bibliotecas",
        "assets" => "Ativos do Minecraft (sons e texturas)",
        "forge" => "Instaladores do Forge",
        "skins" => "Skins das contas piratas",
        "runtimes" => "Java baixado pelo launcher",
        _ => "",
    };
    let items: Vec<Value> = items
        .iter()
        .map(|(name, bytes)| json!({ "name": name, "label": Some(label(name)).filter(|l| !l.is_empty()).unwrap_or(name), "bytes": bytes }))
        .collect();
    json!({ "dataDir": dir.to_string_lossy(), "totalBytes": total, "items": items })
}

pub fn remove_account(uuid: &str) -> Result<Value, String> {
    accounts::remove(uuid)?;
    // Um uuid fora do formato não tem arquivo de skin.
    let _ = skins::remove_skin(&data_dir(), uuid);
    Ok(Value::Null)
}

pub fn rename_offline_account(uuid: &str, username: &str) -> Result<Value, String> {
    let renamed = accounts::rename_offline(uuid, username)?;
    // A skin acompanha o nick. Mesmo uuid: nada a mover.
    if !renamed.uuid.eq_ignore_ascii_case(uuid) {
        let dir = data_dir();
        if let Ok(Some(png)) = skins::read_skin(&dir, uuid) {
            skins::write_skin(&dir, &renamed.uuid, &png)?;
            skins::remove_skin(&dir, uuid)?;
        }
    }
    Ok(json!({ "kind": "offline", "username": renamed.username, "uuid": renamed.uuid, "ownsGame": true }))
}

fn saved(id: &str) -> Result<Value, String> {
    let instance = instances::read_all(&instances_file())?.into_iter().find(|i| i.id == id).ok_or("Instância não encontrada.")?;
    serde_json::to_value(instance).map_err(|e| e.to_string())
}

/// Instala um loader no perfil. Sem versão escolhida, usa a recomendada.
pub async fn install_loader(app: &AppHandle, loader: &'static str, instance: Instance, chosen: Option<String>) -> Result<Value, String> {
    if runs::global().is_busy(&instance.id) {
        return Err("Feche o Minecraft desta instância antes de fazer isso.".into());
    }
    let mc = instance.minecraft_version.as_str();
    let version = match chosen {
        Some(v) => v,
        None => loaders::list_versions(loader, mc).await?["recommended"]
            .as_str()
            .map(String::from)
            .ok_or_else(|| format!("Este loader não tem versão para o Minecraft {mc}."))?,
    };
    let data = data_dir();
    let settings = config::read_settings()?;
    let opts = Options {
        concurrency: 2,
        retries: settings.retries.clamp(0, 10) as u32,
        timeout: Duration::from_secs(settings.network_timeout_sec.clamp(5, 300) as u64),
    };
    let log: Log = {
        let app = app.clone();
        Arc::new(move |text: &str| {
            crate::log::append("launcher", text);
            let at = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_or(0, |d| d.as_millis() as u64);
            let _ = app.emit("launcher-event", json!({ "event": "log", "data": { "source": "launcher", "text": text, "at": at } }));
        })
    };
    let installer_log = |t: &str| log(t);
    let major = java::required_major(mc);
    let (field, value) = match loader {
        "fabric" => {
            fabric::load_profile(&data, mc, &version).await?;
            ("fabricLoaderVersion", version)
        }
        "quilt" => {
            loaders::quilt_profile(&data, mc, &version).await?;
            ("quiltLoaderVersion", version)
        }
        "forge" => {
            let java = java::find_or_install(mc, major, &data, opts, &installer_log).await?;
            ("forgeVersionId", forge::install(&data, &java, mc, &version, opts, log.clone()).await?)
        }
        _ => {
            let java = java::find_or_install(mc, major, &data, opts, &installer_log).await?;
            ("neoforgeVersionId", loaders::install_neoforge(&data, &java, &version, opts, log.clone()).await?)
        }
    };
    instances::update_stored(&instances_file(), &instance.id, |stored| {
        for (_, other) in crate::play::LOADERS {
            stored.extra.remove(other);
        }
        stored.extra.insert(field.to_string(), Value::String(value));
        stored.loader = loader.to_string();
    })?;
    saved(&instance.id)
}

/// Nome, memória, argumentos e o client de um perfil.
pub fn update_instance(id: &str, params: &Value) -> Result<Value, String> {
    let text = |key: &str| params.get(key).and_then(Value::as_str);
    instances::update_stored(&instances_file(), id, |i| {
        if let Some(name) = text("name").map(str::trim).filter(|n| !n.is_empty()) {
            i.name = name.chars().take(40).collect();
        }
        if let Some(use_yin) = params.get("useYin").and_then(Value::as_bool) {
            i.use_yin = Some(use_yin);
        }
        if let Some(memory) = params.get("maxMemoryMb").and_then(Value::as_f64) {
            i.max_memory_mb = memory.round().clamp(512.0, 32768.0) as u32;
            i.min_memory_mb = i.min_memory_mb.min(i.max_memory_mb);
        }
        if let Some(args) = text("jvmArgs") {
            i.jvm_args = args.chars().take(500).collect::<String>().split_whitespace().map(String::from).collect();
        }
    })?;
    saved(id)
}

fn copy_tree(from: &Path, to: &Path, skip: &[&str]) -> std::io::Result<()> {
    std::fs::create_dir_all(to)?;
    for entry in std::fs::read_dir(from)? {
        let entry = entry?;
        let name = entry.file_name();
        if skip.iter().any(|s| name == *s) {
            continue;
        }
        let kind = entry.file_type()?;
        if kind.is_dir() {
            copy_tree(&entry.path(), &to.join(&name), &[])?;
        } else if kind.is_file() {
            std::fs::copy(entry.path(), to.join(&name))?;
        }
    }
    Ok(())
}

/// Duplica um perfil: configs, opções e mods (sem mundos). Loader e versão vêm junto.
pub fn clone_instance(source_id: &str, name: &str) -> Result<Value, String> {
    let source = instances::read_all(&instances_file())?
        .into_iter()
        .find(|i| i.id == source_id)
        .ok_or("Instância de origem não encontrada.")?;
    let id = instances::new_id(&source.minecraft_version);
    let dir: PathBuf = data_dir().join("instances").join(&id);
    let from = Path::new(&source.game_dir).to_path_buf();
    if from.is_dir() {
        copy_tree(&from, &dir, &CLONE_SKIP).map_err(|e| format!("Não foi possível copiar a pasta do perfil: {e}"))?;
    } else {
        std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    }
    let copy = Instance {
        id: id.clone(),
        name: name.to_string(),
        game_dir: dir.to_string_lossy().into_owned(),
        playtime_minutes: 0,
        last_played: None,
        ..source
    };
    instances::push(&instances_file(), copy)?;
    saved(&id)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn duplicar_deixa_os_mundos_para_tras() {
        let root = std::env::temp_dir().join(format!("yin-clone-{}", rand::random::<u64>()));
        for dir in ["a/saves", "a/mods", "a/config/saves"] {
            std::fs::create_dir_all(root.join(dir)).unwrap();
        }
        std::fs::write(root.join("a/mods/x.jar"), "x").unwrap();
        copy_tree(&root.join("a"), &root.join("b"), &CLONE_SKIP).unwrap();
        assert!(root.join("b/mods/x.jar").is_file());
        assert!(!root.join("b/saves").exists());
        assert!(root.join("b/config/saves").is_dir());
        std::fs::remove_dir_all(&root).ok();
    }
}
