//! Manifesto de versões do Minecraft (formato Mojang): herança (`inheritsFrom`), bibliotecas,
//! natives e argumentos. Porta do `versions.ts`; download e cópia de assets ficam no motor.

use crate::downloader;
use crate::rules::{self, Context, Rule};
use serde::Deserialize;
use std::collections::HashMap;

pub const MOJANG_MANIFEST_URL: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
pub const ASSET_BASE_URL: &str = "https://resources.download.minecraft.net";
pub const LIBRARIES_DEFAULT_URL: &str = "https://libraries.minecraft.net/";

/// Atalhos das versões mais jogadas. Os ids reais vêm do manifesto oficial.
pub const POPULAR_VERSIONS: [&str; 17] = [
    "1.8.9", "1.16.5", "1.18.2", "1.19.4", "1.20.1", "1.20.4", "1.21", "1.21.1", "1.21.4", "1.21.6", "1.21.7",
    "1.21.8", "1.21.9", "1.21.10", "1.21.11", "26.1", "26.4",
];

// ---------- Manifesto geral de versões ----------

#[derive(Debug, Clone, Deserialize)]
pub struct Manifest {
    pub latest: Latest,
    pub versions: Vec<ManifestEntry>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Latest {
    pub release: String,
    #[serde(default)]
    pub snapshot: String,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ManifestEntry {
    pub id: String,
    #[serde(rename = "type")]
    pub kind: String,
    #[serde(default)]
    pub url: String,
    #[serde(default)]
    pub sha1: String,
    #[serde(default)]
    pub release_time: String,
}

#[derive(Debug, Clone, PartialEq)]
pub struct CatalogEntry {
    pub id: String,
    pub kind: String,
    pub release_time: String,
    pub popular: bool,
}

/// Baixa o manifesto oficial de versões (sem cache, como o launcher antigo).
pub async fn fetch_manifest() -> Result<Manifest, String> {
    let client = reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(20))
        .build()
        .map_err(|e| e.to_string())?;
    let res = client
        .get(MOJANG_MANIFEST_URL)
        .send()
        .await
        .map_err(|e| format!("Não foi possível consultar o manifesto de versões: {e}"))?;
    if !res.status().is_success() {
        return Err(format!("Manifesto de versões respondeu {}", res.status()));
    }
    res.json::<Manifest>().await.map_err(|e| format!("Manifesto de versões inválido: {e}"))
}

/// Baixa o JSON de uma versão para `cache_dir/versions/<id>/<id>.json`, validando o sha1 do manifesto.
pub async fn fetch_version_json(entry: &ManifestEntry, cache_dir: &std::path::Path, opts: downloader::Options) -> Result<VersionJson, String> {
    let dest = cache_dir.join("versions").join(&entry.id).join(format!("{}.json", entry.id));
    let job = downloader::Job {
        url: entry.url.clone(),
        dest: dest.clone(),
        sha1: Some(entry.sha1.clone()),
        sha256: None, sha512: None,
        size: None,
    };
    downloader::run("Metadados da versão", vec![job], opts, |_| {}).await?;
    let raw = std::fs::read(&dest).map_err(|e| e.to_string())?;
    serde_json::from_slice(&raw).map_err(|e| format!("JSON da versão {} inválido: {e}", entry.id))
}

/// Procura uma versão pelo id no manifesto.
pub fn find_version<'a>(manifest: &'a Manifest, id: &str) -> Option<&'a ManifestEntry> {
    manifest.versions.iter().find(|v| v.id == id)
}

/// Catálogo a partir do manifesto, marcando as versões populares.
pub fn catalog_from_manifest(manifest: &Manifest) -> Vec<CatalogEntry> {
    manifest
        .versions
        .iter()
        .map(|e| CatalogEntry {
            id: e.id.clone(),
            kind: e.kind.clone(),
            release_time: e.release_time.clone(),
            popular: POPULAR_VERSIONS.contains(&e.id.as_str()),
        })
        .collect()
}

/// Lista embutida usada quando não há rede nem cache.
pub fn fallback_catalog() -> Vec<CatalogEntry> {
    POPULAR_VERSIONS
        .iter()
        .map(|id| CatalogEntry {
            id: (*id).to_string(),
            kind: "release".into(),
            release_time: String::new(),
            popular: true,
        })
        .collect()
}

// ---------- JSON de uma versão ----------

#[derive(Debug, Clone, Default, Deserialize)]
pub struct FileRef {
    #[serde(default)]
    pub path: String,
    pub url: String,
    #[serde(default)]
    pub sha1: Option<String>,
    #[serde(default)]
    pub size: Option<u64>,
}

#[derive(Debug, Clone, Default, Deserialize)]
pub struct LibraryDownloads {
    #[serde(default)]
    pub artifact: Option<FileRef>,
    #[serde(default)]
    pub classifiers: Option<HashMap<String, FileRef>>,
}

#[derive(Debug, Clone, Default, Deserialize)]
pub struct Extract {
    #[serde(default)]
    pub exclude: Option<Vec<String>>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Library {
    pub name: String,
    #[serde(default)]
    pub downloads: Option<LibraryDownloads>,
    #[serde(default)]
    pub natives: Option<HashMap<String, String>>,
    #[serde(default)]
    pub extract: Option<Extract>,
    #[serde(default)]
    pub rules: Option<Vec<Rule>>,
    #[serde(default)]
    pub url: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(untagged)]
pub enum OneOrMany {
    One(String),
    Many(Vec<String>),
}

#[derive(Debug, Clone, Deserialize)]
#[serde(untagged)]
pub enum ArgumentValue {
    Plain(String),
    Conditional {
        #[serde(default)]
        rules: Option<Vec<Rule>>,
        value: OneOrMany,
    },
}

#[derive(Debug, Clone, Default, Deserialize)]
pub struct Arguments {
    #[serde(default)]
    pub game: Vec<ArgumentValue>,
    #[serde(default)]
    pub jvm: Vec<ArgumentValue>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AssetIndexRef {
    pub id: String,
    pub url: String,
    pub sha1: String,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Downloads {
    pub client: FileRef,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct VersionJson {
    pub id: String,
    #[serde(rename = "type", default)]
    pub kind: String,
    #[serde(default)]
    pub main_class: Option<String>,
    #[serde(default)]
    pub asset_index: Option<AssetIndexRef>,
    #[serde(default)]
    pub assets: Option<String>,
    #[serde(default)]
    pub downloads: Option<Downloads>,
    #[serde(default)]
    pub libraries: Vec<Library>,
    #[serde(default)]
    pub arguments: Option<Arguments>,
    /// Formato antigo (1.12 e anteriores), usado pela 1.8.9.
    #[serde(default)]
    pub minecraft_arguments: Option<String>,
    #[serde(default)]
    pub inherits_from: Option<String>,
    #[serde(default)]
    pub java_version: Option<JavaVersion>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct JavaVersion {
    pub major_version: u32,
}

/// Resolve `inheritsFrom` (loaders como Fabric/Forge) mesclando o filho sobre o pai.
/// Bibliotecas e argumentos somam (pai primeiro); os campos simples do filho prevalecem.
pub fn resolve(json: VersionJson, load: &dyn Fn(&str) -> Result<VersionJson, String>) -> Result<VersionJson, String> {
    let Some(parent_id) = json.inherits_from.clone() else {
        return Ok(json);
    };
    let parent = resolve(load(&parent_id)?, load)?;

    // A biblioteca que o loader traz substitui a do jogo: duas versões no classpath derrubam o Fabric.
    let replaced = |p: &Library| json.libraries.iter().any(|c| c.natives.is_some() == p.natives.is_some() && artifact_key(&c.name) == artifact_key(&p.name));
    let mut libraries: Vec<Library> = parent.libraries.iter().filter(|p| !replaced(p)).cloned().collect();
    libraries.extend(json.libraries.iter().cloned());

    let arguments = if parent.arguments.is_some() || json.arguments.is_some() {
        let p = parent.arguments.clone().unwrap_or_default();
        let c = json.arguments.clone().unwrap_or_default();
        Some(Arguments {
            game: [p.game, c.game].concat(),
            jvm: [p.jvm, c.jvm].concat(),
        })
    } else {
        None
    };

    Ok(VersionJson {
        id: json.id.clone(),
        kind: if json.kind.is_empty() { parent.kind.clone() } else { json.kind.clone() },
        main_class: json.main_class.clone().or(parent.main_class.clone()),
        asset_index: json.asset_index.clone().or(parent.asset_index.clone()),
        assets: json.assets.clone().or(parent.assets.clone()),
        downloads: json.downloads.clone().or(parent.downloads.clone()),
        libraries,
        arguments,
        minecraft_arguments: json.minecraft_arguments.clone().or(parent.minecraft_arguments.clone()),
        inherits_from: json.inherits_from.clone(),
        java_version: json.java_version.clone().or(parent.java_version.clone()),
    })
}

/// "grupo:artefato[:classificador]", sem a versão.
fn artifact_key(name: &str) -> (&str, &str, &str) {
    let mut parts = name.split(':');
    let group = parts.next().unwrap_or("");
    let artifact = parts.next().unwrap_or("");
    (group, artifact, parts.nth(1).unwrap_or(""))
}

/// Caminho Maven de "grupo:artefato:versão[:classificador]".
pub fn maven_path(name: &str) -> String {
    let parts: Vec<&str> = name.split(':').collect();
    let group = parts[0];
    let artifact = parts.get(1).copied().unwrap_or("");
    let version = parts.get(2).copied().unwrap_or("");
    let file = match parts.get(3) {
        Some(classifier) => format!("{artifact}-{version}-{classifier}.jar"),
        None => format!("{artifact}-{version}.jar"),
    };
    format!("{}/{artifact}/{version}/{file}", group.replace('.', "/"))
}

#[derive(Debug, Clone, PartialEq)]
pub struct ResolvedLibrary {
    pub path: String,
    pub url: String,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    /// Verdadeiro para JARs de natives que precisam ser extraídos.
    pub native: bool,
    pub exclude: Vec<String>,
}

/// Bibliotecas que valem para o sistema do `ctx` (regras + natives).
pub fn select_libraries(libs: &[Library], ctx: &Context) -> Vec<ResolvedLibrary> {
    let mut out = Vec::new();
    for lib in libs {
        if !rules::evaluate(lib.rules.as_deref(), ctx) {
            continue;
        }
        let arch_bits = if ctx.arch == "x64" { "64" } else { "32" };
        let native_key = lib
            .natives
            .as_ref()
            .and_then(|n| n.get(ctx.os_name))
            .map(|k| k.replace("${arch}", arch_bits));
        if let Some(key) = native_key {
            if let Some(c) = lib.downloads.as_ref().and_then(|d| d.classifiers.as_ref()).and_then(|c| c.get(&key)) {
                out.push(ResolvedLibrary {
                    path: c.path.clone(),
                    url: c.url.clone(),
                    sha1: c.sha1.clone(),
                    size: c.size,
                    native: true,
                    exclude: lib.extract.as_ref().and_then(|e| e.exclude.clone()).unwrap_or_default(),
                });
            }
            // Com chave de natives, a biblioteca não tem JAR comum: nunca cai no artefato.
            continue;
        }
        if let Some(a) = lib.downloads.as_ref().and_then(|d| d.artifact.as_ref()) {
            out.push(ResolvedLibrary {
                path: a.path.clone(),
                url: a.url.clone(),
                sha1: a.sha1.clone(),
                size: a.size,
                native: false,
                exclude: Vec::new(),
            });
        } else {
            // Sem download nem URL: usa o repositório padrão, no layout Maven.
            let path = maven_path(&lib.name);
            let base = format!("{}/", lib.url.as_deref().unwrap_or(LIBRARIES_DEFAULT_URL).trim_end_matches('/'));
            out.push(ResolvedLibrary {
                url: format!("{base}{path}"),
                path,
                sha1: None,
                size: None,
                native: false,
                exclude: Vec::new(),
            });
        }
    }
    out
}

/// Argumentos de jogo/JVM em texto, respeitando as regras de cada item.
pub fn expand_arguments(values: &[ArgumentValue], ctx: &Context) -> Vec<String> {
    let mut out = Vec::new();
    for value in values {
        match value {
            ArgumentValue::Plain(s) => out.push(s.clone()),
            ArgumentValue::Conditional { rules, value } => {
                if rules::evaluate(rules.as_deref(), ctx) {
                    match value {
                        OneOrMany::One(s) => out.push(s.clone()),
                        OneOrMany::Many(list) => out.extend(list.iter().cloned()),
                    }
                }
            }
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashMap;

    fn ctx(os: &'static str, arch: &'static str) -> Context {
        Context { os_name: os, arch, features: HashMap::new() }
    }

    fn parse(json: &str) -> VersionJson {
        serde_json::from_str(json).expect("JSON de teste válido")
    }

    const LEGADA: &str = r#"{
        "id": "1.8.9", "type": "release", "mainClass": "net.minecraft.client.main.Main",
        "minecraftArguments": "--username ${auth_player_name} --version ${version_name}",
        "assetIndex": {"id": "1.8", "url": "https://x/1.8.json", "sha1": "abc", "size": 10, "totalSize": 20},
        "assets": "1.8",
        "downloads": {"client": {"url": "https://x/client.jar", "sha1": "def", "size": 5}},
        "libraries": [
            {"name": "org.ow2.asm:asm-all:5.0.3", "downloads": {"artifact": {"path": "org/ow2/asm/asm-all/5.0.3/asm-all-5.0.3.jar", "url": "https://x/asm.jar", "sha1": "1", "size": 2}}},
            {"name": "org.lwjgl:lwjgl-platform:2.9.4", "natives": {"windows": "natives-windows", "linux": "natives-linux"},
             "downloads": {"classifiers": {"natives-windows": {"path": "w.jar", "url": "https://x/w.jar", "sha1": "2", "size": 3},
                                          "natives-linux": {"path": "l.jar", "url": "https://x/l.jar", "sha1": "3", "size": 4}}},
             "extract": {"exclude": ["META-INF/"]}},
            {"name": "com.only.macos:lib:1.0", "rules": [{"action": "allow", "os": {"name": "osx"}}]}
        ]
    }"#;

    #[test]
    fn maven_path_com_e_sem_classificador() {
        assert_eq!(maven_path("org.ow2.asm:asm:9.6"), "org/ow2/asm/asm/9.6/asm-9.6.jar");
        assert_eq!(
            maven_path("org.lwjgl:lwjgl:3.3.1:natives-windows"),
            "org/lwjgl/lwjgl/3.3.1/lwjgl-3.3.1-natives-windows.jar"
        );
    }

    #[test]
    fn seleciona_natives_do_sistema_atual() {
        let v = parse(LEGADA);
        let win = select_libraries(&v.libraries, &ctx("windows", "x64"));
        let natives: Vec<_> = win.iter().filter(|l| l.native).collect();
        assert_eq!(natives.len(), 1);
        assert_eq!(natives[0].path, "w.jar");
        assert_eq!(natives[0].exclude, vec!["META-INF/".to_string()]);

        let linux = select_libraries(&v.libraries, &ctx("linux", "x64"));
        assert!(linux.iter().any(|l| l.path == "l.jar"));
        assert!(!linux.iter().any(|l| l.path == "w.jar"));
    }

    #[test]
    fn biblioteca_com_regra_de_so_so_entra_no_sistema_certo() {
        let v = parse(LEGADA);
        let win = select_libraries(&v.libraries, &ctx("windows", "x64"));
        assert!(!win.iter().any(|l| l.path.contains("only/macos")));
        let mac = select_libraries(&v.libraries, &ctx("osx", "arm64"));
        assert!(mac.iter().any(|l| l.path.contains("only/macos")));
    }

    #[test]
    fn biblioteca_sem_download_usa_repositorio_padrao() {
        let lib: Library = serde_json::from_str(r#"{"name":"net.fabricmc:fabric-loader:0.15.0"}"#).unwrap();
        let out = select_libraries(&[lib], &ctx("windows", "x64"));
        assert_eq!(out[0].path, "net/fabricmc/fabric-loader/0.15.0/fabric-loader-0.15.0.jar");
        assert_eq!(out[0].url, format!("{LIBRARIES_DEFAULT_URL}{}", out[0].path));
    }

    #[test]
    fn herança_soma_bibliotecas_e_argumentos_com_pai_primeiro() {
        let pai = parse(LEGADA);
        let filho = parse(
            r#"{"id":"fabric-1.8.9","inheritsFrom":"1.8.9","mainClass":"net.fabricmc.Loader",
                "libraries":[{"name":"net.fabricmc:x:1"}],
                "arguments":{"game":["--fabric"],"jvm":[{"rules":[{"action":"allow","os":{"name":"windows"}}],"value":["-Da=b","-Dc=d"]}]}}"#,
        );
        let load = |id: &str| if id == "1.8.9" { Ok(pai.clone()) } else { Err(format!("sem {id}")) };
        let r = resolve(filho, &load).unwrap();
        assert_eq!(r.id, "fabric-1.8.9");
        assert_eq!(r.main_class.as_deref(), Some("net.fabricmc.Loader"));
        assert_eq!(r.libraries.len(), 4);
        assert_eq!(r.libraries[3].name, "net.fabricmc:x:1");
        assert_eq!(r.minecraft_arguments.as_deref(), LEGADA_ARGS);
        assert!(r.asset_index.is_some(), "campo ausente no filho vem do pai");
        let args = r.arguments.unwrap();
        assert_eq!(args.game.len(), 1);
    }

    const LEGADA_ARGS: Option<&str> = Some("--username ${auth_player_name} --version ${version_name}");

    #[test]
    fn argumentos_condicionais_respeitam_regra() {
        let v = parse(
            r#"{"id":"x","arguments":{"game":["--a",{"rules":[{"action":"allow","os":{"name":"windows"}}],"value":["--w1","--w2"]}],"jvm":[]}}"#,
        );
        let args = v.arguments.unwrap();
        assert_eq!(expand_arguments(&args.game, &ctx("windows", "x64")), vec!["--a", "--w1", "--w2"]);
        assert_eq!(expand_arguments(&args.game, &ctx("linux", "x64")), vec!["--a"]);
    }

    #[test]
    fn manifesto_marca_populares_e_fallback_tem_lista_embutida() {
        let m: Manifest = serde_json::from_str(
            r#"{"latest":{"release":"1.8.9","snapshot":"x"},"versions":[
                {"id":"1.8.9","type":"release","url":"u","sha1":"s","releaseTime":"2015"},
                {"id":"15w14a","type":"snapshot","url":"u","sha1":"s","releaseTime":"2015"}]}"#,
        )
        .unwrap();
        let cat = catalog_from_manifest(&m);
        assert!(cat[0].popular);
        assert!(!cat[1].popular);
        assert_eq!(find_version(&m, "15w14a").unwrap().kind, "snapshot");
        assert_eq!(fallback_catalog().len(), POPULAR_VERSIONS.len());
    }

    #[test]
    fn a_biblioteca_do_loader_substitui_a_do_jogo() {
        let version = |json: &str| -> VersionJson { serde_json::from_str(json).unwrap() };
        let parent = version(r#"{"id":"1.21.4","libraries":[{"name":"org.ow2.asm:asm:9.6"},{"name":"org.lwjgl:lwjgl:3.3.3"},{"name":"org.lwjgl:lwjgl:3.3.3:natives-windows"}]}"#);
        let child = version(r#"{"id":"fabric","inheritsFrom":"1.21.4","libraries":[{"name":"org.ow2.asm:asm:9.10.1"}]}"#);
        let merged = resolve(child, &|_| Ok(parent.clone())).unwrap();
        let names: Vec<&str> = merged.libraries.iter().map(|l| l.name.as_str()).collect();
        assert_eq!(names, ["org.lwjgl:lwjgl:3.3.3", "org.lwjgl:lwjgl:3.3.3:natives-windows", "org.ow2.asm:asm:9.10.1"]);
    }
}
