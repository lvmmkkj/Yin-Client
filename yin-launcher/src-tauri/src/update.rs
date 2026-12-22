//! Atualização do próprio launcher pela última release do GitHub.

use crate::config::{data_dir, read_json, write_json};
use crate::downloader::{self, Job, Options};
use serde_json::{json, Value};
use std::path::PathBuf;
use std::time::Duration;

const LATEST: &str = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases/latest";
const DOWNLOADS: &str = "https://github.com/lvmmkkj/Yin-Client/releases/download/";
const INSTALLER_NAME: &str = "YinLauncher-Instalador.exe";

#[derive(Debug, PartialEq)]
struct Update {
    version: String,
    url: String,
    sha256: String,
}

/// "1.2.3" em números; qualquer outra forma é recusada.
fn numbers(version: &str) -> Option<[u32; 3]> {
    let parts: Vec<u32> = version.split('.').map(str::parse).collect::<Result<_, _>>().ok()?;
    parts.try_into().ok()
}

/// O instalador vem com o rótulo "Yin Launcher x.y.z" e a soma sha256 que o GitHub calcula; sem os
/// dois, ou com endereço fora do repositório, não há atualização.
fn from_release(release: &Value, current: &str) -> Option<Update> {
    let asset = release["assets"].as_array()?.iter().find(|a| a["name"] == INSTALLER_NAME)?;
    let version = asset["label"].as_str()?.strip_prefix("Yin Launcher ")?;
    let sha256 = asset["digest"].as_str()?.strip_prefix("sha256:")?;
    let url = asset["browser_download_url"].as_str()?;
    let valid = sha256.len() == 64 && sha256.bytes().all(|b| b.is_ascii_hexdigit()) && url.starts_with(DOWNLOADS);
    (valid && numbers(version)? > numbers(current)?)
        .then(|| Update { version: version.into(), url: url.into(), sha256: sha256.into() })
}

async fn find() -> Result<Option<Update>, String> {
    let client = crate::downloader::client();
    let res = client
        .get(LATEST).timeout(Duration::from_secs(10))
        .header("Accept", "application/vnd.github+json")
        .header("User-Agent", "YinLauncher")
        .send()
        .await
        .map_err(|_| "Sem conexão com o GitHub.".to_string())?;
    if !res.status().is_success() {
        return Ok(None);
    }
    let release: Value = res.json().await.map_err(|e| e.to_string())?;
    Ok(from_release(&release, env!("CARGO_PKG_VERSION")))
}

fn attempt_file() -> PathBuf {
    data_dir().join("updates").join("tentativa.json")
}

/// `{ version, auto }`; `auto` é falso se esta versão já foi tentada e não ficou.
pub async fn check() -> Value {
    // shortcut: a atualização automática só troca o instalador do Windows; no Mac e no Linux baixa-se à mão.
    if !cfg!(windows) {
        return Value::Null;
    }
    let Ok(Some(update)) = find().await else {
        return Value::Null;
    };
    let tried = read_json(&attempt_file()).ok().flatten().unwrap_or(Value::Null);
    json!({ "version": update.version, "auto": tried["version"].as_str() != Some(update.version.as_str()) })
}

/// Baixa o instalador novo, confere a soma e devolve o caminho.
pub async fn download() -> Result<PathBuf, String> {
    let update = find().await?.ok_or("Não há versão nova do launcher.")?;
    let dest = data_dir().join("updates").join(INSTALLER_NAME);
    let job = Job { url: update.url, dest: dest.clone(), sha1: None, sha256: Some(update.sha256), sha512: None, size: None };
    let opts = Options { concurrency: 1, retries: 3, timeout: Duration::from_secs(60) };
    downloader::run("Atualização do launcher", vec![job], opts, |_| {}).await?;
    write_json(&attempt_file(), &json!({ "version": update.version }))?;
    Ok(dest)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn release(label: &str, url: &str) -> Value {
        json!({ "assets": [{ "name": INSTALLER_NAME, "label": label, "digest": format!("sha256:{}", "a".repeat(64)), "browser_download_url": url }] })
    }

    /// O rótulo do instalador sai do package.json e a comparação usa o Cargo.toml.
    #[test]
    fn a_versao_e_a_mesma_nos_tres_arquivos() {
        for text in [include_str!("../../package.json"), include_str!("../tauri.conf.json")] {
            let json: Value = serde_json::from_str(text).unwrap();
            assert_eq!(json["version"], env!("CARGO_PKG_VERSION"));
        }
    }

    #[test]
    fn so_aceita_versao_nova_do_proprio_repositorio() {
        let url = format!("{DOWNLOADS}v1/{INSTALLER_NAME}");
        assert_eq!(from_release(&release("Yin Launcher 0.10.0", &url), "0.9.1").map(|u| u.version), Some("0.10.0".into()));
        assert_eq!(from_release(&release("Yin Launcher 0.2.0", &url), "0.2.0"), None);
        assert_eq!(from_release(&release("Instalador", &url), "0.1.0"), None);
        assert_eq!(from_release(&release("Yin Launcher 9.0.0", "https://exemplo.com/x.exe"), "0.1.0"), None);
    }
}
