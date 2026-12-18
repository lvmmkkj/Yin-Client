//! Forge pelo instalador, no caminho sem processadores (Forge 1.8.9). Porta de `forge.ts`.
//! O Forge moderno roda processadores e continua no Node: aqui isso vira erro claro.

use crate::downloader::{self, Job, Options};
use crate::versions::{self, VersionJson};
use crate::zip;
use serde_json::Value;
use std::path::Path;

const UA: &str = "YinLauncher/0.1.0";

fn installer_urls(minecraft_version: &str, forge_version: &str) -> Vec<String> {
    let names = [format!("{minecraft_version}-{forge_version}"), format!("{minecraft_version}-{forge_version}-{minecraft_version}")];
    names
        .iter()
        .map(|full| format!("https://maven.minecraftforge.net/net/minecraftforge/forge/{full}/forge-{full}-installer.jar"))
        .collect()
}

/// Lê a versão já instalada (`versions/<id>/<id>.json`), se existir.
fn read_installed(data_dir: &Path, id: &str) -> Option<VersionJson> {
    let raw = std::fs::read(data_dir.join("versions").join(id).join(format!("{id}.json"))).ok()?;
    serde_json::from_slice(&raw).ok()
}

/// Garante a versão Forge `expected_id` na pasta de dados. Instala se faltar.
pub async fn ensure_legacy(data_dir: &Path, minecraft_version: &str, forge_version: &str, expected_id: &str, opts: Options) -> Result<VersionJson, String> {
    if let Some(json) = read_installed(data_dir, expected_id) {
        return Ok(json);
    }
    let client = reqwest::Client::builder().timeout(std::time::Duration::from_secs(20)).build().map_err(|e| e.to_string())?;
    let mut url = None;
    for candidate in installer_urls(minecraft_version, forge_version) {
        if client.head(&candidate).header("User-Agent", UA).send().await.is_ok_and(|r| r.status().is_success()) {
            url = Some(candidate);
            break;
        }
    }
    let url = url.ok_or_else(|| format!("Não encontrei o instalador do Forge {forge_version} para o Minecraft {minecraft_version}."))?;

    let forge_dir = data_dir.join("forge");
    std::fs::create_dir_all(&forge_dir).map_err(|e| e.to_string())?;
    let installer = forge_dir.join(format!("forge-{minecraft_version}-{forge_version}-installer.jar"));
    let job = Job { url, dest: installer.clone(), sha1: None, sha256: None, sha512: None, size: None };
    downloader::run("Forge", vec![job], opts, |_| {}).await?;

    // O instalador exige launcher_profiles.json na pasta de destino.
    let profiles = data_dir.join("launcher_profiles.json");
    if !profiles.exists() {
        std::fs::write(&profiles, r#"{"profiles":{}}"#).map_err(|e| e.to_string())?;
    }

    let extracted = forge_dir.join(format!("extract-{minecraft_version}-{forge_version}"));
    let _ = std::fs::remove_dir_all(&extracted);
    zip::extract_natives(&installer, &extracted, &[])?;
    let raw = std::fs::read(extracted.join("install_profile.json")).map_err(|_| "O instalador do Forge não traz install_profile.json.".to_string())?;
    let profile: Value = serde_json::from_slice(&raw).map_err(|e| format!("install_profile.json inválido: {e}"))?;
    if profile.get("processors").is_some_and(|p| !p.is_null()) {
        return Err("Esta versão do Forge usa processadores, que ainda são instalados pelo núcleo antigo.".into());
    }

    let install = profile.get("install").ok_or("install_profile.json sem o bloco install.")?;
    let target = install.get("target").and_then(Value::as_str).ok_or("install_profile.json sem target.")?.to_string();
    let lib_path = install.get("path").and_then(Value::as_str).ok_or("install_profile.json sem path.")?.to_string();
    let file_path = install.get("filePath").and_then(Value::as_str).ok_or("install_profile.json sem filePath.")?.to_string();
    let version_info = profile.get("versionInfo").ok_or("install_profile.json sem versionInfo.")?;

    let version_dir = data_dir.join("versions").join(&target);
    std::fs::create_dir_all(&version_dir).map_err(|e| e.to_string())?;
    let text = serde_json::to_string_pretty(version_info).map_err(|e| e.to_string())?;
    std::fs::write(version_dir.join(format!("{target}.json")), text).map_err(|e| e.to_string())?;

    let universal = extracted.join(file_path);
    let dest = data_dir.join("libraries").join(versions::maven_path(&lib_path));
    if let Some(parent) = dest.parent() {
        std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    }
    std::fs::copy(&universal, &dest).map_err(|e| format!("Falha ao copiar o jar universal do Forge: {e}"))?;

    read_installed(data_dir, &target).ok_or_else(|| "A versão do Forge não ficou instalada.".to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn urls_do_instalador_cobrem_as_duas_formas() {
        let urls = installer_urls("1.8.9", "11.15.1.2318");
        assert!(urls[0].ends_with("1.8.9-11.15.1.2318/forge-1.8.9-11.15.1.2318-installer.jar"));
        assert!(urls[1].ends_with("1.8.9-11.15.1.2318-1.8.9/forge-1.8.9-11.15.1.2318-1.8.9-installer.jar"));
    }
}
