//! Forge pelo instalador oficial. Os antigos (1.8.9) só precisam gravar a versão e copiar o jar
//! universal; do 1.13 em diante o próprio instalador roda os processadores.

use crate::downloader::{self, Job, Options};
use crate::loaders::{self, Log};
use crate::versions::{self, VersionJson};
use crate::zip;
use serde_json::Value;
use std::path::Path;

const UA: &str = "YinLauncher/0.1.0";
const PROMOS_URL: &str = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";

fn installer_urls(minecraft_version: &str, forge_version: &str) -> Vec<String> {
    let names = [format!("{minecraft_version}-{forge_version}"), format!("{minecraft_version}-{forge_version}-{minecraft_version}")];
    names
        .iter()
        .map(|full| format!("https://maven.minecraftforge.net/net/minecraftforge/forge/{full}/forge-{full}-installer.jar"))
        .collect()
}

/// Lê a versão já instalada (`versions/<id>/<id>.json`), se existir.
pub fn read_installed(data_dir: &Path, id: &str) -> Option<VersionJson> {
    let raw = std::fs::read(data_dir.join("versions").join(id).join(format!("{id}.json"))).ok()?;
    serde_json::from_slice(&raw).ok()
}

/// Versão recomendada (ou a mais recente, se não houver recomendada) para um Minecraft.
pub async fn recommended(minecraft_version: &str) -> Result<Option<String>, String> {
    let promos: Value = loaders::get(PROMOS_URL).await?.json().await.map_err(|e| e.to_string())?;
    Ok(["recommended", "latest"]
        .iter()
        .find_map(|kind| promos["promos"][format!("{minecraft_version}-{kind}")].as_str().map(String::from)))
}

/// Id da versão que o instalador criou. Ex.: 1.20.1-forge-47.4.28.
fn find_installed_id(data_dir: &Path, minecraft_version: &str, forge_version: &str) -> Result<String, String> {
    std::fs::read_dir(data_dir.join("versions"))
        .map_err(|e| e.to_string())?
        .flatten()
        .map(|e| e.file_name().to_string_lossy().into_owned())
        .find(|n| n.contains("forge") && n.contains(forge_version) && n.starts_with(minecraft_version) && read_installed(data_dir, n).is_some())
        .ok_or_else(|| format!("O instalador do Forge {forge_version} não criou a versão para o Minecraft {minecraft_version}."))
}

/// Baixa o instalador e instala. Devolve o id da versão criada.
pub async fn install(data_dir: &Path, java: &Path, minecraft_version: &str, forge_version: &str, opts: Options, log: Log) -> Result<String, String> {
    let client = crate::downloader::client();
    let mut url = None;
    for candidate in installer_urls(minecraft_version, forge_version) {
        if client.head(&candidate).timeout(std::time::Duration::from_secs(20)).header("User-Agent", UA).send().await.is_ok_and(|r| r.status().is_success()) {
            url = Some(candidate);
            break;
        }
    }
    let url = url.ok_or_else(|| format!("Não encontrei o instalador do Forge {forge_version} para o Minecraft {minecraft_version}."))?;

    let forge_dir = data_dir.join("forge");
    std::fs::create_dir_all(&forge_dir).map_err(|e| e.to_string())?;
    let installer = forge_dir.join(format!("forge-{minecraft_version}-{forge_version}-installer.jar"));
    // O instalador é executado: confere com o .sha1 que o repositório publica ao lado.
    // shortcut: versão sem .sha1 publicado segue sem conferir; exigir se todas passarem a ter.
    let sha1 = match client.get(format!("{url}.sha1")).header("User-Agent", UA).send().await {
        Ok(r) if r.status().is_success() => r.text().await.ok().map(|t| t.trim().to_string()).filter(|t| t.len() == 40),
        _ => None,
    };
    let job = Job { url, dest: installer.clone(), sha1, sha256: None, sha512: None, size: None };
    downloader::run("Forge", vec![job], opts, |_| {}).await?;
    loaders::ensure_profiles_file(data_dir)?;

    let extracted = forge_dir.join(format!("extract-{minecraft_version}-{forge_version}"));
    let _ = std::fs::remove_dir_all(&extracted);
    zip::extract_natives(&installer, &extracted, &[])?;
    let raw = std::fs::read(extracted.join("install_profile.json")).map_err(|_| "O instalador do Forge não traz install_profile.json.".to_string())?;
    let profile: Value = serde_json::from_slice(&raw).map_err(|e| format!("install_profile.json inválido: {e}"))?;
    if profile.get("processors").is_some_and(|p| !p.is_null()) {
        loaders::run_installer(java, &installer, data_dir, log).await?;
        return find_installed_id(data_dir, minecraft_version, forge_version);
    }

    let install = profile.get("install").ok_or("install_profile.json sem o bloco install.")?;
    let text_of = |key: &str| install.get(key).and_then(Value::as_str).map(String::from).ok_or_else(|| format!("install_profile.json sem {key}."));
    let target = text_of("target")?;
    let lib_path = text_of("path")?;
    let file_path = text_of("filePath")?;
    let version_info = profile.get("versionInfo").ok_or("install_profile.json sem versionInfo.")?;

    let version_dir = data_dir.join("versions").join(&target);
    std::fs::create_dir_all(&version_dir).map_err(|e| e.to_string())?;
    let text = serde_json::to_string_pretty(version_info).map_err(|e| e.to_string())?;
    std::fs::write(version_dir.join(format!("{target}.json")), text).map_err(|e| e.to_string())?;

    let dest = data_dir.join("libraries").join(versions::maven_path(&lib_path));
    if let Some(parent) = dest.parent() {
        std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    }
    std::fs::copy(extracted.join(file_path), &dest).map_err(|e| format!("Falha ao copiar o jar universal do Forge: {e}"))?;
    log(&format!("Forge {target} instalado (versão e jar universal)."));
    Ok(target)
}
