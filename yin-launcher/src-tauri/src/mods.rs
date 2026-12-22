//! Mods pela Modrinth: busca, versões, lista dos instalados, instalar (com dependências
//! obrigatórias), ativar/desativar e remover. Porta de `modrinth.ts` e dos handlers `mods_*`.

use crate::config;
use crate::downloader::{self, Job, Options};
use crate::yin::{self, mod_prefix};
use serde::{Deserialize, Serialize};
use serde_json::{json, Map, Value};
use std::path::Path;
use std::sync::OnceLock;
use std::time::Duration;

pub const MODRINTH_API: &str = "https://api.modrinth.com/v2";
const USER_AGENT: &str = "YinLauncher/0.1.0";
const MODS_RECORD: &str = "yin-mods.json";
const DISABLED: &str = ".disabled";
pub const SORTS: [&str; 5] = ["relevance", "downloads", "follows", "updated", "newest"];

/// Registro de um mod instalado pelo launcher, em `yin-mods.json`. Campos desconhecidos são preservados.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct InstalledMod {
    pub project_id: String,
    pub title: String,
    pub version_number: String,
    pub file_name: String,
    #[serde(default)]
    pub dependency: bool,
    #[serde(default)]
    pub icon_url: Option<String>,
    #[serde(default)]
    pub enabled: Option<bool>,
    #[serde(flatten)]
    pub extra: Map<String, Value>,
}

/// Nome do jar como está na pasta: desativado ganha `.disabled`.
pub fn installed_file_name(m: &InstalledMod) -> String {
    if m.enabled == Some(false) {
        format!("{}{DISABLED}", m.file_name)
    } else {
        m.file_name.clone()
    }
}

#[derive(Debug, Clone, PartialEq)]
pub struct ModFile {
    pub file_name: String,
    pub url: String,
    pub sha1: String,
    pub size: u64,
    pub primary: bool,
}

#[derive(Debug, Clone, PartialEq)]
pub struct Dependency {
    pub project_id: Option<String>,
    pub dependency_type: String,
}

#[derive(Debug, Clone, PartialEq)]
pub struct ModVersion {
    pub id: String,
    pub project_id: String,
    pub version_number: String,
    pub files: Vec<ModFile>,
    pub dependencies: Vec<Dependency>,
}

/// Arquivo principal de uma versão: o marcado como primary, ou o primeiro.
/// O nome vem da rede: só um nome de .jar simples pode ser gravado em mods/.
fn is_safe_jar_name(name: &str) -> bool {
    name.to_lowercase().ends_with(".jar") && !name.contains(['/', '\\', ':'])
}

pub fn pick_file(version: &ModVersion) -> Option<&ModFile> {
    version.files.iter().find(|f| f.primary).or_else(|| version.files.first())
}

fn str_field<'a>(v: &'a Value, key: &str) -> &'a str {
    v.get(key).and_then(Value::as_str).unwrap_or("")
}

/// Converte a resposta da API de versão.
pub fn parse_version(v: &Value) -> Option<ModVersion> {
    let files = v
        .get("files")?
        .as_array()?
        .iter()
        .map(|f| ModFile {
            file_name: str_field(f, "filename").to_string(),
            url: str_field(f, "url").to_string(),
            sha1: f.get("hashes").and_then(|h| h.get("sha1")).and_then(Value::as_str).unwrap_or("").to_string(),
            size: f.get("size").and_then(Value::as_u64).unwrap_or(0),
            primary: f.get("primary").and_then(Value::as_bool) == Some(true),
        })
        .collect();
    let dependencies = v
        .get("dependencies")
        .and_then(Value::as_array)
        .map(|list| {
            list.iter()
                .map(|d| Dependency {
                    project_id: d.get("project_id").and_then(Value::as_str).map(String::from),
                    dependency_type: str_field(d, "dependency_type").to_string(),
                })
                .collect()
        })
        .unwrap_or_default();
    Some(ModVersion {
        id: str_field(v, "id").to_string(),
        project_id: str_field(v, "project_id").to_string(),
        version_number: str_field(v, "version_number").to_string(),
        files,
        dependencies,
    })
}

/// Filtros da busca: versão e loader do Minecraft, categoria, ordem e paginação.
pub struct SearchOptions<'a> {
    pub game_version: Option<&'a str>,
    pub loader: Option<&'a str>,
    pub category: Option<&'a str>,
    pub sort: &'a str,
    pub offset: u32,
    pub limit: u32,
}

/// Monta a URL de busca com as facetas (mesma forma do launcher antigo).
pub fn search_url(query: &str, o: &SearchOptions) -> Result<String, String> {
    let mut facets: Vec<Vec<String>> = vec![vec!["project_type:mod".into()]];
    if let Some(v) = o.game_version {
        facets.push(vec![format!("versions:{v}")]);
    }
    if let Some(l) = o.loader {
        facets.push(vec![format!("categories:{l}")]);
    }
    if let Some(c) = o.category {
        facets.push(vec![format!("categories:{c}")]);
    }
    let facets_json = serde_json::to_string(&facets).map_err(|e| e.to_string())?;
    let url = reqwest::Url::parse_with_params(
        &format!("{MODRINTH_API}/search"),
        &[
            ("query", query.to_string()),
            ("facets", facets_json),
            ("index", o.sort.to_string()),
            ("limit", o.limit.to_string()),
            ("offset", o.offset.to_string()),
        ],
    )
    .map_err(|e| e.to_string())?;
    Ok(url.to_string())
}

async fn get_json(url: &str) -> Result<Value, String> {
    let client = crate::downloader::client();
    let res = client
        .get(url).timeout(Duration::from_secs(20))
        .header("User-Agent", USER_AGENT)
        .header("Accept", "application/json")
        .send()
        .await
        .map_err(|e| format!("Não foi possível falar com a Modrinth: {e}"))?;
    if !res.status().is_success() {
        return Err(format!("Modrinth respondeu {}.", res.status()));
    }
    res.json().await.map_err(|e| format!("Resposta inesperada da Modrinth: {e}"))
}

pub async fn search(query: &str, o: &SearchOptions<'_>) -> Result<Value, String> {
    let data = get_json(&search_url(query, o)?).await?;
    let hits: Vec<Value> = data
        .get("hits")
        .and_then(Value::as_array)
        .map(|list| {
            list.iter()
                .map(|h| {
                    let icon = h.get("icon_url").and_then(Value::as_str).filter(|s| !s.is_empty());
                    json!({
                        "projectId": h.get("project_id").map(|v| v.to_string().trim_matches('"').to_string()).unwrap_or_default(),
                        "slug": str_field(h, "slug"),
                        "title": str_field(h, "title"),
                        "description": str_field(h, "description"),
                        "author": str_field(h, "author"),
                        "iconUrl": icon,
                        "downloads": h.get("downloads").and_then(Value::as_u64).unwrap_or(0),
                    })
                })
                .collect()
        })
        .unwrap_or_default();
    let total = data.get("total_hits").and_then(Value::as_u64).unwrap_or(hits.len() as u64);
    Ok(json!({ "hits": hits, "totalHits": total }))
}

/// Versões de um projeto para o Minecraft e o loader pedidos, da mais nova para a mais antiga.
pub async fn list_versions(project_id: &str, mc: &str, loader: &str) -> Result<Vec<Value>, String> {
    let url = reqwest::Url::parse_with_params(
        &format!("{MODRINTH_API}/project/{project_id}/version"),
        &[
            ("loaders", serde_json::to_string(&[loader]).unwrap_or_default()),
            ("game_versions", serde_json::to_string(&[mc]).unwrap_or_default()),
        ],
    )
    .map_err(|e| e.to_string())?;
    let list = get_json(url.as_str()).await?;
    Ok(list
        .as_array()
        .map(|items| {
            items
                .iter()
                .map(|v| {
                    json!({
                        "id": str_field(v, "id"),
                        "versionNumber": str_field(v, "version_number"),
                        "name": v.get("name").and_then(Value::as_str).unwrap_or(str_field(v, "version_number")),
                        "gameVersions": v.get("game_versions").cloned().unwrap_or(json!([])),
                        "loaders": v.get("loaders").cloned().unwrap_or(json!([])),
                        "datePublished": str_field(v, "date_published"),
                        "versionType": v.get("version_type").and_then(Value::as_str).unwrap_or("release"),
                    })
                })
                .collect()
        })
        .unwrap_or_default())
}

pub async fn fetch_version(version_id: &str) -> Result<ModVersion, String> {
    let v = get_json(&format!("{MODRINTH_API}/version/{}", yin::encode_uri_component(version_id))).await?;
    parse_version(&v).ok_or_else(|| "Versão de mod inválida.".to_string())
}

/// Versão mais recente do projeto para o Minecraft e o loader. None se não houver.
pub async fn find_version(project_id: &str, mc: &str, loader: &str) -> Result<Option<ModVersion>, String> {
    match list_versions(project_id, mc, loader).await?.first() {
        Some(first) => Ok(Some(fetch_version(str_field(first, "id")).await?)),
        None => Ok(None),
    }
}

/// Título e ícone do projeto.
pub async fn project_info(project_id: &str) -> Result<(String, Option<String>), String> {
    let v = get_json(&format!("{MODRINTH_API}/project/{project_id}")).await?;
    let icon = v.get("icon_url").and_then(Value::as_str).filter(|s| !s.is_empty()).map(String::from);
    Ok((str_field(&v, "title").to_string(), icon))
}

pub fn read_installed(game_dir: &Path) -> Result<Vec<InstalledMod>, String> {
    let file = game_dir.join(MODS_RECORD);
    match std::fs::read(&file) {
        Ok(raw) => serde_json::from_slice(&raw).map_err(|e| format!("{MODS_RECORD} inválido: {e}")),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(Vec::new()),
        Err(e) => Err(e.to_string()),
    }
}

pub fn write_installed(game_dir: &Path, mods: &[InstalledMod]) -> Result<(), String> {
    config::write_json(&game_dir.join(MODS_RECORD), &mods)
}

/// Jar da mesma mod já na pasta (mesmo nome ou mesmo começo), em qualquer versão ou estado.
pub fn find_same_file(game_dir: &Path, file_name: &str) -> Option<String> {
    let name = file_name.to_lowercase();
    let prefix = mod_prefix(file_name).to_lowercase();
    let entries = std::fs::read_dir(game_dir.join("mods")).ok()?;
    for entry in entries.flatten() {
        let original = entry.file_name().to_string_lossy().into_owned();
        let lower = original.to_lowercase();
        if lower.ends_with(".jar") && (lower == name || (!prefix.is_empty() && mod_prefix(&lower) == prefix)) {
            return Some(original);
        }
    }
    None
}

/// Apaga o jar e a versão desativada, se existirem.
pub fn remove_file(game_dir: &Path, file_name: &str) -> Result<(), String> {
    let mods = game_dir.join("mods");
    for name in [file_name.to_string(), format!("{file_name}{DISABLED}")] {
        match std::fs::remove_file(mods.join(&name)) {
            Ok(()) => {}
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => {}
            Err(e) => return Err(e.to_string()),
        }
    }
    Ok(())
}

/// Ativa ou desativa renomeando entre o nome original e o `.disabled`.
pub fn set_file_enabled(game_dir: &Path, m: &InstalledMod, enabled: bool) -> Result<(), String> {
    let mods = game_dir.join("mods");
    let from = mods.join(installed_file_name(m));
    let to = mods.join(if enabled { m.file_name.clone() } else { format!("{}{DISABLED}", m.file_name) });
    if from == to {
        return Ok(());
    }
    std::fs::rename(&from, &to).map_err(|e| e.to_string())
}

/// Loader de mods da instância pelos campos salvos, ou None se ela não tem nenhum.
pub fn instance_loader(extra: &Map<String, Value>) -> Option<&'static str> {
    let set = |k: &str| extra.get(k).is_some_and(|v| !v.is_null());
    if set("fabricLoaderVersion") {
        Some("fabric")
    } else if set("quiltLoaderVersion") {
        Some("quilt")
    } else if set("neoforgeVersionId") {
        Some("neoforge")
    } else if set("forgeVersionId") {
        Some("forge")
    } else {
        None
    }
}

/// Fila própria para mods: um download longo não trava as outras gravações.
pub fn mods_lock() -> &'static tokio::sync::Mutex<()> {
    static LOCK: OnceLock<tokio::sync::Mutex<()>> = OnceLock::new();
    LOCK.get_or_init(|| tokio::sync::Mutex::new(()))
}

/// Instala um mod e as dependências obrigatórias (até 3 níveis). Se algo falha no meio,
/// os arquivos baixados nesta instalação saem da pasta.
pub async fn install(
    game_dir: &Path,
    mc: &str,
    loader: &str,
    project_id: &str,
    chosen_version: Option<&str>,
    opts: Options,
) -> Result<Vec<InstalledMod>, String> {
    let _guard = mods_lock().lock().await;
    let mut installed = read_installed(game_dir)?;
    if installed.iter().any(|m| m.project_id == project_id) {
        return Err("Este mod já está instalado.".into());
    }
    let already: Vec<String> = installed.iter().map(|m| m.project_id.clone()).collect();
    let mut downloaded: Vec<String> = Vec::new();
    // Pilha em pré-ordem, igual à recursão do launcher antigo: dependências entram logo depois do mod.
    let mut stack: Vec<(String, bool, u32, Option<String>)> = vec![(project_id.to_string(), false, 0, chosen_version.map(String::from))];
    let outcome: Result<(), String> = async {
        while let Some((id, dependency, depth, chosen)) = stack.pop() {
            if depth > 3 || already.contains(&id) || installed.iter().any(|m| m.project_id == id) {
                continue;
            }
            let version = match chosen.as_deref().filter(|_| id == project_id) {
                Some(v) => Some(fetch_version(v).await?),
                None => find_version(&id, mc, loader).await?,
            };
            if let Some(v) = &version {
                if v.project_id != id {
                    return Err("A versão escolhida não é deste mod.".into());
                }
            }
            let file = version.as_ref().and_then(pick_file).cloned();
            let (Some(version), Some(file)) = (version, file) else {
                let loader_label = if loader == "fabric" { "Fabric" } else { "Forge" };
                return Err(format!("Não há versão de {id} para o Minecraft {mc} com {loader_label}."));
            };
            if !is_safe_jar_name(&file.file_name) {
                return Err(format!("A Modrinth enviou um nome de arquivo inválido: {}", file.file_name));
            }
            if let Some(same) = find_same_file(game_dir, &file.file_name) {
                if dependency {
                    continue;
                }
                return Err(format!("Este mod já está na pasta mods ({same}). Remova o arquivo antigo antes de instalar outra versão."));
            }
            let dest = game_dir.join("mods").join(&file.file_name);
            let job = Job { url: file.url.clone(), dest, sha1: Some(file.sha1.clone()), sha256: None, sha512: None, size: Some(file.size) };
            downloader::run("Mods", vec![job], opts, |_| {}).await?;
            downloaded.push(file.file_name.clone());
            let (title, icon) = project_info(&id).await?;
            installed.push(InstalledMod {
                project_id: id.clone(),
                title,
                version_number: version.version_number.clone(),
                file_name: file.file_name.clone(),
                dependency,
                icon_url: icon,
                enabled: Some(true),
                extra: Map::new(),
            });
            // Empilha as obrigatórias na ordem inversa, para sair na ordem original.
            for dep in version.dependencies.iter().rev() {
                if dep.dependency_type == "required" {
                    if let Some(dep_id) = &dep.project_id {
                        stack.push((dep_id.clone(), true, depth + 1, None));
                    }
                }
            }
        }
        Ok(())
    }
    .await;
    if let Err(message) = outcome {
        for name in &downloaded {
            let _ = remove_file(game_dir, name);
        }
        return Err(message);
    }
    write_installed(game_dir, &installed)?;
    Ok(installed)
}

/// Da resposta da Modrinth (`sha1 atual -> versão mais nova`), o arquivo que ainda não se tem.
fn newer_file(response: &Value, sha1: &str, project_id: &str) -> Option<(ModVersion, ModFile)> {
    let version = parse_version(response.get(sha1)?)?;
    let file = pick_file(&version)?.clone();
    let changed = version.project_id == project_id && !file.sha1.is_empty() && file.sha1 != sha1;
    (changed && is_safe_jar_name(&file.file_name)).then_some((version, file))
}

async fn latest_versions(api: &str, hashes: &[&str], mc: &str, loader: &str) -> Result<Value, String> {
    let body = json!({ "hashes": hashes, "algorithm": "sha1", "loaders": [loader], "game_versions": [mc] });
    let res = downloader::client()
        .post(format!("{api}/version_files/update"))
        .timeout(Duration::from_secs(20))
        .header("User-Agent", USER_AGENT)
        .json(&body)
        .send()
        .await
        .map_err(|e| format!("Não foi possível falar com a Modrinth: {e}"))?;
    if !res.status().is_success() {
        return Err(format!("Modrinth respondeu {}.", res.status()));
    }
    res.json().await.map_err(|e| format!("Resposta inesperada da Modrinth: {e}"))
}

/// Troca os arquivos dos mods que têm versão nova. Devolve a lista e as dependências que faltam.
async fn replace_outdated(api: &str, game_dir: &Path, mc: &str, loader: &str, opts: Options) -> Result<(Vec<InstalledMod>, Vec<String>), String> {
    let _guard = mods_lock().lock().await;
    let mut installed = read_installed(game_dir)?;
    let mut missing: Vec<String> = Vec::new();
    let mods = game_dir.join("mods");
    let hashes: Vec<(usize, String)> = installed
        .iter()
        .enumerate()
        .filter_map(|(i, m)| std::fs::read(mods.join(installed_file_name(m))).ok().map(|d| (i, downloader::sha1_hex(&d))))
        .collect();
    if hashes.is_empty() {
        return Ok((installed, missing));
    }
    let list: Vec<&str> = hashes.iter().map(|h| h.1.as_str()).collect();
    let response = latest_versions(api, &list, mc, loader).await?;
    for (index, sha1) in &hashes {
        let old = installed[*index].clone();
        let Some((version, file)) = newer_file(&response, sha1, &old.project_id) else { continue };
        let updated = InstalledMod { version_number: version.version_number, file_name: file.file_name.clone(), ..old.clone() };
        let dest = mods.join(installed_file_name(&updated));
        let job = Job { url: file.url, dest, sha1: Some(file.sha1), sha256: None, sha512: None, size: Some(file.size) };
        downloader::run("Mods", vec![job], opts, |_| {}).await?;
        // O antigo só sai depois que o novo foi baixado e conferido.
        if !old.file_name.eq_ignore_ascii_case(&updated.file_name) {
            remove_file(game_dir, &old.file_name)?;
        }
        installed[*index] = updated;
        write_installed(game_dir, &installed)?;
        for dep in version.dependencies {
            if let Some(id) = dep.project_id.filter(|_| dep.dependency_type == "required") {
                if !installed.iter().any(|m| m.project_id == id) && !missing.contains(&id) {
                    missing.push(id);
                }
            }
        }
    }
    Ok((installed, missing))
}

/// Atualiza de uma vez os mods instalados pelo launcher, com as dependências novas.
/// Quem estava desligado continua desligado.
pub async fn update_all(game_dir: &Path, mc: &str, loader: &str, opts: Options) -> Result<Vec<InstalledMod>, String> {
    let (mut installed, missing) = replace_outdated(MODRINTH_API, game_dir, mc, loader, opts).await?;
    for id in missing {
        match install(game_dir, mc, loader, &id, None, opts).await {
            Ok(mut list) => {
                let _guard = mods_lock().lock().await;
                if let Some(added) = list.iter_mut().find(|m| m.project_id == id) {
                    added.dependency = true;
                }
                write_installed(game_dir, &list)?;
                installed = list;
            }
            // Já instalada à mão: está atendida.
            Err(e) if e.starts_with("Este mod já") => {}
            Err(e) => return Err(format!("Os mods foram atualizados, mas faltou uma dependência: {e}")),
        }
    }
    Ok(installed)
}

/// Opções de rede do launcher (retries e tempo limite) para os downloads de mods.
pub fn net_options() -> Options {
    let s = config::read_settings().unwrap_or_default();
    Options {
        concurrency: 2,
        retries: s.retries.clamp(0, 10) as u32,
        timeout: Duration::from_secs(s.network_timeout_sec.clamp(5, 300) as u64),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::PathBuf;

    fn installed(file: &str, enabled: Option<bool>) -> InstalledMod {
        InstalledMod {
            project_id: "p".into(),
            title: "t".into(),
            version_number: "1".into(),
            file_name: file.into(),
            dependency: false,
            icon_url: None,
            enabled,
            extra: Map::new(),
        }
    }

    fn temp_game() -> PathBuf {
        let dir = std::env::temp_dir().join(format!("yin-modsrs-{}", rand::random::<u64>()));
        std::fs::create_dir_all(dir.join("mods")).unwrap();
        dir
    }

    #[test]
    fn url_de_busca_tem_facetas_e_paginacao() {
        let o = SearchOptions { game_version: Some("1.21.4"), loader: Some("fabric"), category: None, sort: "downloads", offset: 20, limit: 20 };
        let url = search_url("sodium", &o).unwrap();
        assert!(url.starts_with("https://api.modrinth.com/v2/search?"));
        assert!(url.contains("query=sodium"));
        assert!(url.contains("index=downloads"));
        assert!(url.contains("offset=20"));
        assert!(url.contains("versions%3A1.21.4") || url.contains("versions:1.21.4"));
    }

    #[test]
    fn escolhe_o_arquivo_primario() {
        let v = parse_version(&json!({
            "id": "v1", "project_id": "p1", "version_number": "1.0",
            "files": [
                {"filename": "a.jar", "url": "u1", "hashes": {"sha1": "s1"}, "size": 1, "primary": false},
                {"filename": "b.jar", "url": "u2", "hashes": {"sha1": "s2"}, "size": 2, "primary": true}
            ],
            "dependencies": [{"project_id": "dep", "dependency_type": "required"}]
        }))
        .unwrap();
        assert_eq!(pick_file(&v).unwrap().file_name, "b.jar");
        assert_eq!(v.dependencies[0].project_id.as_deref(), Some("dep"));
    }

    #[test]
    fn nome_instalado_desativado_ganha_sufixo() {
        assert_eq!(installed_file_name(&installed("x.jar", Some(false))), "x.jar.disabled");
        assert_eq!(installed_file_name(&installed("x.jar", None)), "x.jar");
    }

    #[test]
    fn ativar_e_desativar_renomeia() {
        let dir = temp_game();
        let mods = dir.join("mods");
        std::fs::write(mods.join("x.jar"), b"1").unwrap();
        let m = installed("x.jar", Some(true));
        set_file_enabled(&dir, &m, false).unwrap();
        assert!(mods.join("x.jar.disabled").exists());
        let off = installed("x.jar", Some(false));
        set_file_enabled(&dir, &off, true).unwrap();
        assert!(mods.join("x.jar").exists());
        std::fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn acha_a_mesma_mod_em_outra_versao_e_remove_as_duas_formas() {
        let dir = temp_game();
        let mods = dir.join("mods");
        std::fs::write(mods.join("fabric-api-0.92.0+1.20.1.jar"), b"1").unwrap();
        assert_eq!(find_same_file(&dir, "fabric-api-0.102.0+1.21.jar").as_deref(), Some("fabric-api-0.92.0+1.20.1.jar"));
        std::fs::write(mods.join("y.jar.disabled"), b"1").unwrap();
        std::fs::write(mods.join("y.jar"), b"1").unwrap();
        remove_file(&dir, "y.jar").unwrap();
        assert!(!mods.join("y.jar").exists() && !mods.join("y.jar.disabled").exists());
        std::fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn loader_da_instancia_vem_dos_campos() {
        let mut m = Map::new();
        assert_eq!(instance_loader(&m), None);
        m.insert("fabricLoaderVersion".into(), json!("0.15"));
        assert_eq!(instance_loader(&m), Some("fabric"));
        let mut n = Map::new();
        n.insert("forgeVersionId".into(), Value::Null);
        assert_eq!(instance_loader(&n), None);
    }

    #[test]
    fn registro_preserva_campos_desconhecidos() {
        let raw = r#"[{"projectId":"p","title":"T","versionNumber":"1","fileName":"f.jar","dependency":true,"extra":1}]"#;
        let list: Vec<InstalledMod> = serde_json::from_str(raw).unwrap();
        assert_eq!(list[0].extra.get("extra"), Some(&json!(1)));
        let back = serde_json::to_string(&list).unwrap();
        assert!(back.contains("\"extra\":1"));
    }

    #[test]
    fn so_atualiza_quando_o_arquivo_mudou_e_e_do_mesmo_mod() {
        let response = json!({"aaa": {"id": "v2", "project_id": "P", "version_number": "2",
            "files": [{"filename": "m-2.jar", "url": "u", "hashes": {"sha1": "bbb"}, "size": 1, "primary": true}]}});
        assert_eq!(newer_file(&response, "aaa", "P").unwrap().1.file_name, "m-2.jar");
        assert!(newer_file(&response, "aaa", "outro").is_none());
        assert!(newer_file(&response, "zzz", "P").is_none());
    }

    #[test]
    fn recusa_nome_de_arquivo_que_sai_da_pasta() {
        assert!(is_safe_jar_name("sodium-0.5.jar"));
        assert!(!is_safe_jar_name("../x.jar"));
        assert!(!is_safe_jar_name("C:x.jar"));
        assert!(!is_safe_jar_name("x.exe"));
    }

    /// Modrinth de mentira: responde a atualização e entrega o jar novo.
    async fn fake_modrinth(new_jar: &'static [u8]) -> String {
        use tokio::io::{AsyncReadExt, AsyncWriteExt};
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let base = format!("http://{}", listener.local_addr().unwrap());
        let (url, old_sha) = (base.clone(), downloader::sha1_hex(b"velho"));
        tokio::spawn(async move {
            while let Ok((mut stream, _)) = listener.accept().await {
                let mut buf = vec![0u8; 8192];
                let n = stream.read(&mut buf).await.unwrap_or(0);
                let body = if buf[..n].starts_with(b"POST") {
                    let file = json!({"filename": "m-2.jar", "url": format!("{url}/m-2.jar"),
                        "hashes": {"sha1": downloader::sha1_hex(new_jar)}, "size": new_jar.len(), "primary": true});
                    let mut answer = Map::new();
                    answer.insert(old_sha.clone(), json!({"id": "v2", "project_id": "P", "version_number": "2", "files": [file],
                        "dependencies": [{"project_id": "DEP", "dependency_type": "required"}]}));
                    Value::Object(answer).to_string().into_bytes()
                } else {
                    new_jar.to_vec()
                };
                let head = format!("HTTP/1.1 200 OK\r\nContent-Length: {}\r\nConnection: close\r\n\r\n", body.len());
                let _ = stream.write_all(head.as_bytes()).await;
                let _ = stream.write_all(&body).await;
            }
        });
        base
    }

    #[tokio::test]
    async fn atualiza_o_jar_mantem_desligado_e_aponta_a_dependencia() {
        let api = fake_modrinth(b"novo").await;
        let dir = std::env::temp_dir().join(format!("yin-upd-{}", rand::random::<u64>()));
        std::fs::create_dir_all(dir.join("mods")).unwrap();
        std::fs::write(dir.join("mods").join("m-1.jar.disabled"), "velho").unwrap();
        let old = InstalledMod { project_id: "P".into(), title: "M".into(), version_number: "1".into(), file_name: "m-1.jar".into(),
            dependency: false, icon_url: None, enabled: Some(false), extra: Map::new() };
        write_installed(&dir, &[old]).unwrap();
        let opts = Options { concurrency: 1, retries: 0, timeout: Duration::from_secs(5) };
        let (list, missing) = replace_outdated(&api, &dir, "1.21.1", "fabric", opts).await.unwrap();
        assert_eq!((list[0].file_name.as_str(), list[0].version_number.as_str()), ("m-2.jar", "2"));
        assert_eq!(missing, vec!["DEP".to_string()]);
        assert_eq!(std::fs::read(dir.join("mods").join("m-2.jar.disabled")).unwrap(), b"novo");
        assert!(!dir.join("mods").join("m-1.jar.disabled").exists());
        assert_eq!(read_installed(&dir).unwrap()[0].file_name, "m-2.jar");
        std::fs::remove_dir_all(&dir).ok();
    }

    /// Fala com a Modrinth de verdade (só consultas, nada é baixado): `cargo test -- --ignored`.
    #[tokio::test]
    #[ignore]
    async fn modrinth_de_verdade_aceita_o_pedido() {
        let list = list_versions("AANobbMI", "1.21.1", "fabric").await.unwrap();
        let oldest = fetch_version(str_field(list.last().unwrap(), "id")).await.unwrap();
        let sha1 = pick_file(&oldest).unwrap().sha1.clone();
        let response = latest_versions(MODRINTH_API, &[&sha1], "1.21.1", "fabric").await.unwrap();
        let (version, file) = newer_file(&response, &sha1, &oldest.project_id).expect("há versão mais nova");
        assert_ne!(version.id, oldest.id);
        assert!(file.url.starts_with("https://cdn.modrinth.com/"), "{}", file.url);
    }
}
