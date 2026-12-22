//! Arquivos do jogo: cliente, bibliotecas, índice e objetos de assets, baixados pelo motor Rust.
//! Porta do `downloadGameFiles` do `versions.ts`. A montagem do plano é pura e testada;
//! o download de fato usa o `downloader`.

use crate::downloader::{self, Job, Options, Progress};
use crate::rules::Context;
use crate::versions::{self, ResolvedLibrary, VersionJson, ASSET_BASE_URL};
use crate::zip::safe_target;
use serde::Deserialize;
use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AssetIndex {
    pub objects: BTreeMap<String, AssetObject>,
    #[serde(rename = "virtual", default)]
    pub is_virtual: bool,
    #[serde(default)]
    pub map_to_resources: bool,
}

#[derive(Debug, Clone, Deserialize)]
pub struct AssetObject {
    pub hash: String,
    pub size: u64,
}

/// O que baixar para uma versão, com os caminhos já decididos.
#[derive(Debug, Clone)]
pub struct Plan {
    pub client_jar: PathBuf,
    pub client_job: Job,
    pub libraries: Vec<ResolvedLibrary>,
    pub library_jobs: Vec<Job>,
    pub index_file: PathBuf,
    pub index_job: Job,
    pub assets_dir: PathBuf,
}

/// Assets antigos: o jogo lê pelo nome do arquivo, então é preciso uma cópia com nomes.
#[derive(Debug, Clone, PartialEq)]
pub struct LegacyAssets {
    pub dir: PathBuf,
    /// Antes da 1.6 o jogo procura os arquivos em <instância>/resources.
    pub map_to_resources: bool,
}

/// Monta o plano de downloads de uma versão já resolvida (sem herança pendente).
pub fn plan(json: &VersionJson, cache_dir: &Path, ctx: &Context) -> Result<Plan, String> {
    let downloads = json.downloads.as_ref().ok_or("A versão não tem o cliente (downloads.client).")?;
    let index_ref = json.asset_index.as_ref().ok_or("A versão não tem o índice de assets.")?;

    let client_jar = cache_dir.join("versions").join(&json.id).join(format!("{}.jar", json.id));
    let client_job = Job {
        url: downloads.client.url.clone(),
        dest: client_jar.clone(),
        sha1: downloads.client.sha1.clone(),
        sha256: None, sha512: None,
        size: downloads.client.size,
    };

    let libraries = versions::select_libraries(&json.libraries, ctx);
    let lib_root = cache_dir.join("libraries");
    let library_jobs = libraries
        .iter()
        .map(|lib| Job {
            url: lib.url.clone(),
            dest: lib_root.join(&lib.path),
            sha1: lib.sha1.clone(),
            sha256: None, sha512: None,
            size: lib.size,
        })
        .collect();

    let assets_dir = cache_dir.join("assets");
    let index_file = assets_dir.join("indexes").join(format!("{}.json", index_ref.id));
    let index_job = Job {
        url: index_ref.url.clone(),
        dest: index_file.clone(),
        sha1: Some(index_ref.sha1.clone()),
        sha256: None, sha512: None,
        size: None,
    };

    Ok(Plan { client_jar, client_job, libraries, library_jobs, index_file, index_job, assets_dir })
}

/// Um job por objeto do índice, no layout `objects/<2 primeiros caracteres>/<hash>`.
pub fn asset_jobs(index: &AssetIndex, assets_dir: &Path) -> Vec<Job> {
    index
        .objects
        .values()
        .map(|o| {
            let prefix = &o.hash[..2];
            Job {
                url: format!("{ASSET_BASE_URL}/{prefix}/{}", o.hash),
                dest: assets_dir.join("objects").join(prefix).join(&o.hash),
                sha1: Some(o.hash.clone()),
                sha256: None, sha512: None,
                size: Some(o.size),
            }
        })
        .collect()
}

/// Copia cada asset para `target` com o nome original. Pula o que já existe com o mesmo tamanho.
pub fn copy_by_name(index: &AssetIndex, assets_dir: &Path, target: &Path) -> Result<(), String> {
    for (name, o) in &index.objects {
        let dest = safe_target(target, name)?;
        if std::fs::metadata(&dest).map(|m| m.len() == o.size).unwrap_or(false) {
            continue;
        }
        if let Some(parent) = dest.parent() {
            std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
        }
        let src = assets_dir.join("objects").join(&o.hash[..2]).join(&o.hash);
        std::fs::copy(&src, &dest).map_err(|e| format!("Falha ao copiar asset {name}: {e}"))?;
    }
    Ok(())
}

/// Baixa tudo do plano na ordem cliente → bibliotecas → índice → assets.
/// Devolve os assets legados, se a versão precisa de cópia com nomes.
pub async fn download(
    plan: &Plan,
    opts: Options,
    repair: bool,
    mut progress: impl FnMut(Progress),
) -> Result<Option<LegacyAssets>, String> {
    downloader::run("Cliente", vec![plan.client_job.clone()], opts, &mut progress).await?;
    downloader::run("Bibliotecas", plan.library_jobs.clone(), opts, &mut progress).await?;
    downloader::run("Índice de assets", vec![plan.index_job.clone()], opts, &mut progress).await?;

    let raw = std::fs::read(&plan.index_file).map_err(|e| e.to_string())?;
    let index: AssetIndex = serde_json::from_slice(&raw).map_err(|e| format!("Índice de assets inválido: {e}"))?;
    let mut assets = asset_jobs(&index, &plan.assets_dir);
    if repair {
        // Sem o tamanho, o atalho do downloader não vale e o SHA-1 de cada asset é relido.
        assets.iter_mut().for_each(|job| job.size = None);
    }
    downloader::run("Assets", assets, opts, &mut progress).await?;

    if !index.is_virtual && !index.map_to_resources {
        return Ok(None);
    }
    let dir = plan.assets_dir.join("virtual").join(
        plan.index_file.file_stem().map(|s| s.to_string_lossy().into_owned()).unwrap_or_default(),
    );
    copy_by_name(&index, &plan.assets_dir, &dir)?;
    Ok(Some(LegacyAssets { dir, map_to_resources: index.map_to_resources }))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::rules;
    use std::collections::HashMap;

    fn ctx(os: &'static str) -> Context {
        Context { os_name: os, arch: "x64", features: HashMap::new() }
    }

    fn sample() -> VersionJson {
        serde_json::from_str(
            r#"{"id":"1.8.9","mainClass":"M","assetIndex":{"id":"1.8","url":"https://x/1.8.json","sha1":"ii","size":1},
                "downloads":{"client":{"url":"https://x/client.jar","sha1":"cc","size":9}},
                "libraries":[{"name":"a:b:1.0","downloads":{"artifact":{"path":"a/b/1.0/b-1.0.jar","url":"https://x/b.jar","sha1":"s","size":2}}},
                             {"name":"c:d:2.0","natives":{"windows":"n"},"downloads":{"classifiers":{"n":{"path":"w.jar","url":"https://x/w.jar"}}}}]}"#,
        )
        .unwrap()
    }

    #[test]
    fn plano_decide_caminhos_do_cliente_e_bibliotecas() {
        let cache = Path::new("cache");
        let p = plan(&sample(), cache, &ctx("windows")).unwrap();
        assert_eq!(p.client_jar, cache.join("versions").join("1.8.9").join("1.8.9.jar"));
        assert_eq!(p.client_job.sha1.as_deref(), Some("cc"));
        assert_eq!(p.libraries.len(), 2);
        assert_eq!(p.library_jobs[0].dest, cache.join("libraries").join("a/b/1.0/b-1.0.jar"));
        assert_eq!(p.index_file, cache.join("assets").join("indexes").join("1.8.json"));
    }

    #[test]
    fn plano_sem_cliente_da_erro() {
        let mut v = sample();
        v.downloads = None;
        assert!(plan(&v, Path::new("c"), &ctx("windows")).is_err());
    }

    #[test]
    fn jobs_de_assets_usam_hash_no_layout_objects() {
        let index: AssetIndex = serde_json::from_str(
            r#"{"objects":{"minecraft/x.png":{"hash":"abcdef","size":4}}}"#,
        )
        .unwrap();
        let jobs = asset_jobs(&index, Path::new("assets"));
        assert_eq!(jobs[0].url, format!("{ASSET_BASE_URL}/ab/abcdef"));
        assert_eq!(jobs[0].dest, Path::new("assets").join("objects").join("ab").join("abcdef"));
        assert_eq!(jobs[0].sha1.as_deref(), Some("abcdef"));
    }

    #[test]
    fn copia_assets_com_nome_e_pula_os_existentes() {
        let root = std::env::temp_dir().join(format!("yin-assets-{}", rand::random::<u64>()));
        let assets = root.join("assets");
        let obj = assets.join("objects").join("ab");
        std::fs::create_dir_all(&obj).unwrap();
        std::fs::write(obj.join("abcdef"), b"oi!").unwrap();
        let index: AssetIndex = serde_json::from_str(
            r#"{"virtual":true,"objects":{"sounds/a.ogg":{"hash":"abcdef","size":3}}}"#,
        )
        .unwrap();
        let target = root.join("virtual");
        copy_by_name(&index, &assets, &target).unwrap();
        assert_eq!(std::fs::read(target.join("sounds").join("a.ogg")).unwrap(), b"oi!");
        // Segunda cópia: arquivo já existe com o mesmo tamanho, nada muda.
        copy_by_name(&index, &assets, &target).unwrap();
        std::fs::remove_dir_all(&root).ok();
    }

    #[test]
    fn copia_recusa_nome_que_sai_da_pasta() {
        let index: AssetIndex = serde_json::from_str(
            r#"{"objects":{"../fora.txt":{"hash":"abcdef","size":3}}}"#,
        )
        .unwrap();
        assert!(copy_by_name(&index, Path::new("a"), Path::new("destino")).is_err());
    }

    #[test]
    fn contexto_atual_existe() {
        let _ = rules::current_context();
    }
}
