//! Loaders de mods: versões disponíveis para um Minecraft, perfil do Quilt, instalação do
//! NeoForge e execução dos instaladores oficiais.

use crate::downloader::{self, Job, Options};
use crate::forge;
use crate::launch;
use crate::versions::VersionJson;
use crate::yin::encode_uri_component;
use serde_json::{json, Value};
use std::path::Path;
use std::sync::Arc;
use std::time::{Duration, Instant};

const FABRIC_META: &str = "https://meta.fabricmc.net/v2";
const QUILT_META: &str = "https://meta.quiltmc.org/v3";
const NEOFORGE_MAVEN: &str = "https://maven.neoforged.net/releases/net/neoforged/neoforge";
const FORGE_MAVEN: &str = "https://maven.minecraftforge.net/net/minecraftforge/forge";

pub type Log = Arc<dyn Fn(&str) + Send + Sync>;

/// GET com o nome do launcher; o chamador confere o status.
async fn request(url: &str) -> Result<reqwest::Response, String> {
    let client = crate::downloader::client();
    client.get(url).timeout(Duration::from_secs(30)).header("User-Agent", "YinLauncher/0.1.0").send().await.map_err(|e| format!("Sem conexão com o servidor de loaders: {e}"))
}

/// GET que só devolve respostas de sucesso.
pub async fn get(url: &str) -> Result<reqwest::Response, String> {
    let res = request(url).await?;
    if !res.status().is_success() {
        return Err(format!("Servidor de loaders respondeu {}.", res.status()));
    }
    Ok(res)
}

/// Lista das APIs de metadados; 400/404 quer dizer que o loader não tem esse Minecraft.
async fn meta_list(base: &str, minecraft_version: &str) -> Result<Vec<Value>, String> {
    let res = request(&format!("{base}/versions/loader/{}", encode_uri_component(minecraft_version))).await?;
    match res.status().as_u16() {
        400 | 404 => Ok(Vec::new()),
        _ if res.status().is_success() => res.json().await.map_err(|e| e.to_string()),
        status => Err(format!("Servidor de loaders respondeu {status}.")),
    }
}

/// Versões de um maven-metadata.xml, na ordem publicada (antiga primeiro).
fn maven_versions(xml: &str) -> Vec<String> {
    xml.split("<version>").skip(1).filter_map(|part| part.split_once("</version>")).map(|(v, _)| v.trim().to_string()).collect()
}

/// Prefixo do NeoForge para um Minecraft: 1.21.1 → "21.1.". `None` antes do 1.20.2.
fn neoforge_prefix(minecraft_version: &str) -> Option<String> {
    let mut parts = minecraft_version.split('.').skip(1).map(|p| p.parse::<u32>().unwrap_or(0));
    let major = parts.next().unwrap_or(0);
    let minor = parts.next().unwrap_or(0);
    (major > 20 || (major == 20 && minor >= 2)).then(|| format!("{major}.{minor}."))
}

/// A mais nova sem beta, pre ou rc; se só houver essas, a primeira.
fn pick_stable(versions: &[String]) -> Option<String> {
    let unstable = |v: &String| ["beta", "alpha", "pre", "rc", "snapshot"].iter().any(|tag| v.to_lowercase().contains(tag));
    versions.iter().find(|v| !unstable(v)).or_else(|| versions.first()).cloned()
}

/// Números e, depois, a fase: a final vale mais que o beta da mesma versão.
fn version_key(version: &str) -> (Vec<u32>, bool, u32) {
    let (base, tag) = version.split_once('-').unwrap_or((version, ""));
    let numbers = base.split('.').map(|p| p.parse().unwrap_or(0)).collect();
    let step = tag.rsplit('.').next().and_then(|n| n.parse().ok()).unwrap_or(0);
    (numbers, tag.is_empty(), step)
}

fn result(versions: Vec<String>, recommended: Option<String>) -> Value {
    json!({ "versions": versions, "recommended": recommended })
}

fn loader_versions(list: &[Value]) -> Vec<String> {
    list.iter().filter_map(|e| e["loader"]["version"].as_str().map(String::from)).collect()
}

/// `{ versions, recommended }` para a escolha na interface, da mais nova para a mais antiga.
pub async fn list_versions(loader: &str, minecraft_version: &str) -> Result<Value, String> {
    match loader {
        "fabric" => {
            let list = meta_list(FABRIC_META, minecraft_version).await?;
            let versions = loader_versions(&list);
            let stable = list.iter().find(|e| e["loader"]["stable"] == true).and_then(|e| e["loader"]["version"].as_str().map(String::from));
            let recommended = stable.or_else(|| versions.first().cloned());
            Ok(result(versions, recommended))
        }
        "quilt" => {
            // O meta do Quilt não vem em ordem de versão.
            let mut versions = loader_versions(&meta_list(QUILT_META, minecraft_version).await?);
            versions.sort_by_key(|v| std::cmp::Reverse(version_key(v)));
            let recommended = pick_stable(&versions);
            Ok(result(versions, recommended))
        }
        "forge" => {
            let xml = get(&format!("{FORGE_MAVEN}/maven-metadata.xml")).await?.text().await.map_err(|e| e.to_string())?;
            let prefix = format!("{minecraft_version}-");
            let versions: Vec<String> = maven_versions(&xml).iter().rev().filter_map(|v| v.strip_prefix(&prefix).map(String::from)).collect();
            let recommended = forge::recommended(minecraft_version).await.ok().flatten().or_else(|| versions.first().cloned());
            Ok(result(versions, recommended))
        }
        "neoforge" => {
            let Some(prefix) = neoforge_prefix(minecraft_version) else {
                return Ok(result(Vec::new(), None));
            };
            let xml = get(&format!("{NEOFORGE_MAVEN}/maven-metadata.xml")).await?.text().await.map_err(|e| e.to_string())?;
            let versions: Vec<String> = maven_versions(&xml).into_iter().rev().filter(|v| v.starts_with(&prefix)).collect();
            let recommended = pick_stable(&versions);
            Ok(result(versions, recommended))
        }
        _ => Err("Loader desconhecido.".into()),
    }
}

/// Perfil do Quilt, em cache na pasta de versões como o do Fabric.
pub async fn quilt_profile(data_dir: &Path, minecraft_version: &str, loader_version: &str) -> Result<VersionJson, String> {
    let id = format!("quilt-loader-{loader_version}-{minecraft_version}");
    if let Some(json) = forge::read_installed(data_dir, &id) {
        return Ok(json);
    }
    let url = format!(
        "{QUILT_META}/versions/loader/{}/{}/profile/json",
        encode_uri_component(minecraft_version),
        encode_uri_component(loader_version)
    );
    let text = get(&url).await?.text().await.map_err(|e| e.to_string())?;
    let json: VersionJson = serde_json::from_str(&text).map_err(|e| format!("Perfil do Quilt inválido: {e}"))?;
    let dir = data_dir.join("versions").join(&id);
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    std::fs::write(dir.join(format!("{id}.json")), text).map_err(|e| e.to_string())?;
    Ok(json)
}

/// A soma que o repositório Maven publica ao lado do arquivo.
pub async fn published_sha1(url: &str) -> Option<String> {
    let res = get(&format!("{url}.sha1")).await.ok().filter(|r| r.status().is_success())?;
    res.text().await.ok().map(|t| t.trim().to_string()).filter(|t| t.len() == 40)
}

/// Os instaladores do Forge e do NeoForge exigem este arquivo na pasta de destino.
pub fn ensure_profiles_file(data_dir: &Path) -> Result<(), String> {
    let file = data_dir.join("launcher_profiles.json");
    if file.exists() {
        return Ok(());
    }
    std::fs::write(&file, r#"{"profiles":{}}"#).map_err(|e| e.to_string())
}

/// Instala o NeoForge (1.20.2 em diante). Devolve o id da versão criada.
pub async fn install_neoforge(data_dir: &Path, java: &Path, version: &str, opts: Options, log: Log) -> Result<String, String> {
    let installer = data_dir.join("neoforge").join(format!("neoforge-{version}-installer.jar"));
    let url = format!("{NEOFORGE_MAVEN}/{version}/neoforge-{version}-installer.jar");
    // O instalador é executado: confere com o .sha1 publicado.
    let sha1 = published_sha1(&url).await;
    let job = Job { url, dest: installer.clone(), sha1, sha256: None, sha512: None, size: None };
    downloader::run("NeoForge", vec![job], opts, |_| {}).await?;
    ensure_profiles_file(data_dir)?;
    run_installer(java, &installer, data_dir, log).await?;
    let id = format!("neoforge-{version}");
    forge::read_installed(data_dir, &id).ok_or_else(|| format!("O instalador do NeoForge {version} não criou a versão."))?;
    Ok(id)
}

/// Roda `java -jar <instalador> --installClient <pasta>`, com limite de 15 minutos.
pub async fn run_installer(java: &Path, installer: &Path, data_dir: &Path, log: Log) -> Result<(), String> {
    let args = vec![
        "-jar".to_string(),
        installer.to_string_lossy().into_owned(),
        "--installClient".to_string(),
        data_dir.to_string_lossy().into_owned(),
    ];
    let mut child = launch::spawn(java, &args, data_dir)?;
    for stream in [child.stdout.take().map(|s| Box::new(s) as Box<dyn std::io::Read + Send>), child.stderr.take().map(|s| Box::new(s) as _)]
        .into_iter()
        .flatten()
    {
        let log = log.clone();
        launch::pipe(stream, Vec::new(), move |line| {
            if !line.trim().is_empty() {
                log(line.trim());
            }
        });
    }
    tauri::async_runtime::spawn_blocking(move || {
        let started = Instant::now();
        loop {
            if let Some(status) = child.try_wait().map_err(|e| e.to_string())? {
                return if status.success() {
                    Ok(())
                } else {
                    Err(format!("O instalador terminou com código {}.", status.code().unwrap_or(-1)))
                };
            }
            if started.elapsed() > Duration::from_secs(15 * 60) {
                let _ = child.kill();
                return Err("O instalador demorou demais e foi encerrado.".into());
            }
            std::thread::sleep(Duration::from_millis(200));
        }
    })
    .await
    .map_err(|e| e.to_string())?
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn le_o_maven_metadata() {
        let xml = "<metadata><versioning><versions>\n <version>20.4.1</version>\n <version>21.1.2-beta</version></versions></versioning></metadata>";
        assert_eq!(maven_versions(xml), ["20.4.1", "21.1.2-beta"]);
    }

    #[test]
    fn neoforge_so_do_1_20_2_em_diante() {
        assert_eq!(neoforge_prefix("1.21.1").as_deref(), Some("21.1."));
        assert_eq!(neoforge_prefix("1.21").as_deref(), Some("21.0."));
        assert_eq!(neoforge_prefix("1.20.2").as_deref(), Some("20.2."));
        assert_eq!(neoforge_prefix("1.20.1"), None);
    }

    #[test]
    fn ordena_versoes_por_numero() {
        let mut list = vec!["0.20.1", "0.29.2-beta.5", "0.9.0", "0.29.2", "0.29.2-beta.10"];
        list.sort_by_key(|v| std::cmp::Reverse(version_key(v)));
        assert_eq!(list, ["0.29.2", "0.29.2-beta.10", "0.29.2-beta.5", "0.20.1", "0.9.0"]);
    }

    #[test]
    fn prefere_a_estavel() {
        let list = vec!["2.0.0-beta.1".to_string(), "1.9.0".to_string()];
        assert_eq!(pick_stable(&list).as_deref(), Some("1.9.0"));
        assert_eq!(pick_stable(&list[..1]).as_deref(), Some("2.0.0-beta.1"));
    }
}
