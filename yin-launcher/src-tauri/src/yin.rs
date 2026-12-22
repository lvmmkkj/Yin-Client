//! Yin-Client: manifesto da última release no GitHub, instalação do jar na pasta mods/ e
//! remoção do client. Porta de `yinClient.ts`, `yinBuild.ts` e `yinEditions.ts`.

use crate::downloader::{self, Job, Options};
use serde_json::Value;
use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

pub const YIN_RELEASE_URL: &str = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases/latest";
const DOWNLOAD_BASE: &str = "https://github.com/lvmmkkj/Yin-Client/releases/download/";
pub const YIN_FABRIC_LOADER: &str = "0.20.1";
pub const YIN_FORGE_VERSION: &str = "11.15.1.2318";
pub const YIN_FORGE_ID: &str = "1.8.9-forge1.8.9-11.15.1.2318-1.8.9";

/// Versão do Minecraft suportada pelo Yin, com o loader que ela usa e a Fabric API (se houver).
#[derive(Debug, Clone, PartialEq)]
pub struct Edition {
    pub loader: &'static str,
    pub fabric_api: Option<(&'static str, &'static str)>,
}

const FABRIC_EDITIONS: [(&str, &str, &str); 13] = [
    ("1.20.1", "0.92.13+1.20.1", "a3800ddf4f17e659702a3dd3df7cf8422d7362be257bbe56770b530487f682ca"),
    ("1.20.4", "0.97.3+1.20.4", "5c11c93b21e0fbcd83dd11c6059479143f3d422bceac4153c3e55806ba9371f1"),
    ("1.21", "0.102.0+1.21", "7ec0e5a11e77957fe1ed0328487921a8211bb7eace14298cd74635bec61a3f26"),
    ("1.21.1", "0.116.19+1.21.1", "45eaea339da225d036151f1781566fd57359679f565e4677e040e448617db86d"),
    ("1.21.4", "0.119.4+1.21.4", "d183bacb845167f09264c2f90322b7ecffe8826debda6f60e597889264bef4af"),
    ("1.21.6", "0.128.1+1.21.6", "6611f591b1f5eabc7246404ae2b73eb9370acf12a5c1c95ae02e93543071cbe3"),
    ("1.21.7", "0.129.0+1.21.7", "db5f16fe1aa577f46d363bf8d7a97054249f0962d82d0ef18d19ca4d5e162768"),
    ("1.21.8", "0.136.1+1.21.8", "24c2c9c7fa1f969982ddf142a5f17b356b88a5eb1cb1ece9c287a588f3451233"),
    ("1.21.9", "0.133.14+1.21.9", "cb76e917c48e82e2d63255104629399622334ff3a34878dc53bc91ae8c608abd"),
    ("1.21.10", "0.138.4+1.21.10", "4dd5d07067d5cf3e874d2780806c3da223819d39b28d6296c1005a36f2d0a5e4"),
    ("1.21.11", "0.141.7+1.21.11", "63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be"),
    ("26.4", "0.169.4+26.4", "789eaeb483dc47eb26946550e3df675c44051d92f7c5d1658a585e9c5fcc29a7"),
    ("26.1", "0.155.4+26.1.2", "f040cd5cc5c0f8f904eb0129157006f7fc260c5b64a44965bcd2c72ae7b624a6"),
];

pub fn edition(minecraft_version: &str) -> Option<Edition> {
    if minecraft_version == "1.8.9" {
        return Some(Edition { loader: "forge", fabric_api: None });
    }
    FABRIC_EDITIONS
        .iter()
        .find(|(mc, _, _)| *mc == minecraft_version)
        .map(|(_, version, sha)| Edition { loader: "fabric", fabric_api: Some((version, sha)) })
}

/// Como `encodeURIComponent` do JavaScript.
pub fn encode_uri_component(text: &str) -> String {
    let mut out = String::new();
    for byte in text.bytes() {
        let keep = byte.is_ascii_alphanumeric() || b"-_.!~*'()".contains(&byte);
        if keep {
            out.push(byte as char);
        } else {
            out.push_str(&format!("%{byte:02X}"));
        }
    }
    out
}

pub fn fabric_api_url(version: &str) -> String {
    let name = encode_uri_component(version);
    format!("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{name}/fabric-api-{name}.jar")
}

#[derive(Debug, Clone, PartialEq)]
pub struct Extra {
    pub path: String,
    pub sha256: String,
}

#[derive(Debug, Clone, PartialEq)]
pub struct Build {
    pub jar: String,
    pub sha256: String,
    pub loader: &'static str,
    pub extras: Vec<Extra>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct Manifest {
    pub version: String,
    pub notes: Option<String>,
    pub minecraft: BTreeMap<String, Build>,
}

/// Partes numéricas separadas por ponto, com pelo menos duas (ex.: 1.21, 0.102.0+1.21 não entra).
fn is_numeric_version(text: &str) -> bool {
    let parts: Vec<&str> = text.split('.').collect();
    parts.len() >= 2 && parts.iter().all(|p| !p.is_empty() && p.bytes().all(|b| b.is_ascii_digit()))
}

fn is_sha256(text: &str) -> bool {
    text.len() == 64 && text.bytes().all(|b| b.is_ascii_hexdigit())
}

/// Versão do Minecraft a partir do nome do jar: `yinclient-1.8.9.jar` ou
/// `yinclient-fabric-1.21-1.2.3.jar`. Outros nomes são ignorados.
fn game_from_name(name: &str, version: &str) -> Option<String> {
    if name == format!("yinclient-{version}.jar") {
        return Some("1.8.9".into());
    }
    let inner = name.strip_prefix("yinclient-fabric-")?.strip_suffix(".jar")?;
    let (game, build) = inner.split_once('-')?;
    (is_numeric_version(game) && is_numeric_version(build)).then(|| game.to_string())
}

/// Monta o manifesto a partir da release. Só entra jar com soma sha256 publicada e endereço
/// dentro das releases do próprio projeto.
pub fn manifest_from_release(release: &Value) -> Option<Manifest> {
    let tag = release.get("tag_name")?.as_str()?;
    let version = tag.strip_prefix('v')?;
    if !is_numeric_version(version) {
        return None;
    }
    let assets = release.get("assets")?.as_array()?;
    let mut minecraft = BTreeMap::new();
    for asset in assets {
        let name = asset.get("name").and_then(Value::as_str).unwrap_or("");
        let url = asset.get("browser_download_url").and_then(Value::as_str).unwrap_or("");
        let digest = asset.get("digest").and_then(Value::as_str).unwrap_or("");
        let Some(sha256) = digest.strip_prefix("sha256:").filter(|h| is_sha256(h)) else {
            continue;
        };
        if url != format!("{DOWNLOAD_BASE}{tag}/{name}") {
            continue;
        }
        let Some(game) = game_from_name(name, version) else {
            continue;
        };
        let Some(edition) = edition(&game) else {
            continue;
        };
        let extras = edition
            .fabric_api
            .map(|(v, sha)| vec![Extra { path: fabric_api_url(v), sha256: sha.to_string() }])
            .unwrap_or_default();
        minecraft.insert(game, Build { jar: url.to_string(), sha256: sha256.to_string(), loader: edition.loader, extras });
    }
    if minecraft.is_empty() {
        return None;
    }
    Some(Manifest {
        version: version.to_string(),
        notes: release.get("name").and_then(Value::as_str).map(String::from),
        minecraft,
    })
}

/// Lê a última release com timeout curto. Falha vira motivo em português.
pub async fn fetch_manifest() -> Result<Manifest, String> {
    let client = crate::downloader::client();
    let res = client
        .get(YIN_RELEASE_URL).timeout(std::time::Duration::from_secs(8))
        .header("Accept", "application/vnd.github+json")
        .header("User-Agent", "YinLauncher/0.1.0")
        .send()
        .await
        .map_err(|e| if e.is_timeout() { "Tempo esgotado ao falar com o GitHub.".to_string() } else { "Sem conexão com o GitHub.".to_string() })?;
    if !res.status().is_success() {
        return Err(format!("O GitHub respondeu {} ao procurar o Yin-Client.", res.status()));
    }
    let release: Value = res.json().await.map_err(|_| "Resposta inesperada do GitHub.".to_string())?;
    manifest_from_release(&release).ok_or_else(|| "A release do Yin-Client não tem os arquivos esperados.".to_string())
}

/// Começo do nome do jar até a versão (`fabric-api-0.102.0+1.21.jar` → `fabric-api-`), em minúsculas.
pub fn mod_prefix(file_name: &str) -> String {
    let bytes = file_name.as_bytes();
    for i in 0..bytes.len().saturating_sub(1) {
        if bytes[i] == b'-' && bytes[i + 1].is_ascii_digit() {
            return file_name[..=i].to_lowercase();
        }
    }
    String::new()
}

fn is_yin_client_jar(name: &str) -> bool {
    let lower = name.to_lowercase();
    lower.starts_with("yinclient-") && lower.ends_with(".jar")
}

/// Tira o Yin-Client da mods/ da instância. Os outros mods ficam como estão.
pub fn remove_build(game_dir: &Path, keep: &str) -> Result<(), String> {
    let mods = game_dir.join("mods");
    let Ok(entries) = std::fs::read_dir(&mods) else {
        return Ok(());
    };
    for entry in entries.flatten() {
        let name = entry.file_name().to_string_lossy().into_owned();
        if is_yin_client_jar(&name) && name != keep {
            std::fs::remove_file(entry.path()).map_err(|e| e.to_string())?;
        }
    }
    Ok(())
}

/// Nome do arquivo no fim do endereço, sem query e com `%2B` e afins decodificados.
pub fn file_name_from_url(url: &str) -> String {
    let path = url.split(['?', '#']).next().unwrap_or(url);
    let last = path.rsplit('/').next().unwrap_or("");
    // Decodifica antes de cortar: um %2F ou %5C não pode levar o arquivo para fora de mods/.
    let name = percent_decode(last);
    name.rsplit(['/', '\\']).next().unwrap_or("").to_string()
}

fn percent_decode(text: &str) -> String {
    let bytes = text.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            let hex = std::str::from_utf8(&bytes[i + 1..i + 3]).unwrap_or("");
            if let Ok(v) = u8::from_str_radix(hex, 16) {
                out.push(v);
                i += 3;
                continue;
            }
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

/// Instala o jar do Yin-Client e os extras (Fabric API) em mods/. O jar antigo só sai depois
/// que o novo baixou e a soma conferiu. Um extra é pulado se já há outra versão do mesmo mod.
pub async fn install_build(game_dir: &Path, build: &Build, opts: Options) -> Result<PathBuf, String> {
    let mods = game_dir.join("mods");
    std::fs::create_dir_all(&mods).map_err(|e| e.to_string())?;
    let present: Vec<String> = std::fs::read_dir(&mods)
        .map(|rd| rd.flatten().map(|e| e.file_name().to_string_lossy().to_lowercase()).collect())
        .unwrap_or_default();
    let jar_name = file_name_from_url(&build.jar);

    let mut jobs = vec![Job {
        url: build.jar.clone(),
        dest: mods.join(&jar_name),
        sha1: None,
        sha256: Some(build.sha256.clone()), sha512: None,
        size: None,
    }];
    for extra in &build.extras {
        let name = file_name_from_url(&extra.path);
        let prefix = mod_prefix(&name);
        let lower = name.to_lowercase();
        let same_other_version = !prefix.is_empty()
            && present.iter().any(|f| mod_prefix(f) == prefix && f.ends_with(".jar") && *f != lower);
        if same_other_version {
            continue;
        }
        jobs.push(Job {
            url: extra.path.clone(),
            dest: mods.join(&name),
            sha1: None,
            sha256: Some(extra.sha256.clone()), sha512: None,
            size: None,
        });
    }
    downloader::run("Yin-Client", jobs, opts, |_| {}).await?;
    remove_build(game_dir, &jar_name)?;
    Ok(mods.join(jar_name))
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    const SHA: &str = "a3800ddf4f17e659702a3dd3df7cf8422d7362be257bbe56770b530487f682ca";

    fn release(tag: &str, assets: Value) -> Value {
        json!({"tag_name": tag, "name": "Notas", "assets": assets})
    }

    #[test]
    fn monta_manifesto_so_com_soma_e_endereco_do_projeto() {
        let url = format!("{DOWNLOAD_BASE}v2.0.1/yinclient-2.0.1.jar");
        let rel = release(
            "v2.0.1",
            json!([
                {"name": "yinclient-2.0.1.jar", "browser_download_url": url, "digest": format!("sha256:{SHA}")},
                {"name": "yinclient-fabric-1.20.1-2.0.1.jar", "browser_download_url": format!("{DOWNLOAD_BASE}v2.0.1/yinclient-fabric-1.20.1-2.0.1.jar"), "digest": format!("sha256:{SHA}")},
                {"name": "yinclient-1.8.9.jar", "browser_download_url": "https://evil.example/x.jar", "digest": format!("sha256:{SHA}")},
                {"name": "yinclient-fabric-1.21-2.0.1.jar", "browser_download_url": format!("{DOWNLOAD_BASE}v2.0.1/yinclient-fabric-1.21-2.0.1.jar")},
            ]),
        );
        let m = manifest_from_release(&rel).unwrap();
        assert_eq!(m.version, "2.0.1");
        assert_eq!(m.notes.as_deref(), Some("Notas"));
        assert!(m.minecraft["1.8.9"].jar.starts_with(DOWNLOAD_BASE), "o endereço estranho foi ignorado");
        let fabric = &m.minecraft["1.20.1"];
        assert_eq!(fabric.loader, "fabric");
        assert_eq!(fabric.extras.len(), 1);
        assert!(fabric.extras[0].path.contains("0.92.13%2B1.20.1"));
        assert!(!m.minecraft.contains_key("1.21"), "versão sem edição não entra");
    }

    #[test]
    fn release_sem_tag_valida_ou_sem_assets_e_recusada() {
        assert!(manifest_from_release(&release("latest", json!([]))).is_none());
        assert!(manifest_from_release(&json!({"tag_name": "v1.0"})).is_none());
    }

    #[test]
    fn edicoes_por_versao() {
        assert_eq!(edition("1.8.9").unwrap().loader, "forge");
        assert_eq!(edition("1.21.4").unwrap().loader, "fabric");
        assert!(edition("1.19.4").is_none());
    }

    #[test]
    fn codifica_como_encode_uri_component() {
        assert_eq!(encode_uri_component("0.92.13+1.20.1"), "0.92.13%2B1.20.1");
        assert_eq!(encode_uri_component("a b"), "a%20b");
    }

    #[test]
    fn prefixo_do_mod_para_em_antes_da_versao() {
        assert_eq!(mod_prefix("fabric-api-0.102.0+1.21.jar"), "fabric-api-");
        assert_eq!(mod_prefix("semversao.jar"), "");
    }

    #[test]
    fn nome_do_arquivo_decodifica_mais() {
        assert_eq!(file_name_from_url("https://x/y/fabric-api-0.92.13%2B1.20.1.jar?t=1"), "fabric-api-0.92.13+1.20.1.jar");
        assert_eq!(file_name_from_url("https://x/..%2F..%5Cmau.jar"), "mau.jar");
    }

    #[test]
    fn remove_so_o_client_e_mantem_o_resto() {
        let dir = std::env::temp_dir().join(format!("yin-mods-{}", rand::random::<u64>()));
        let mods = dir.join("mods");
        std::fs::create_dir_all(&mods).unwrap();
        for f in ["yinclient-1.0.jar", "YinClient-0.9.jar", "outro-mod.jar"] {
            std::fs::write(mods.join(f), b"x").unwrap();
        }
        remove_build(&dir, "yinclient-1.0.jar").unwrap();
        assert!(mods.join("yinclient-1.0.jar").exists());
        assert!(!mods.join("YinClient-0.9.jar").exists());
        assert!(mods.join("outro-mod.jar").exists());
        std::fs::remove_dir_all(&dir).ok();
    }
}
