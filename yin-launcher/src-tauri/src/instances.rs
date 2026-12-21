//! Instâncias (versões do jogo salvas pelo usuário) em `instances.json`.
//! Mesmo formato do launcher antigo: campos desconhecidos são preservados ao regravar,
//! para que nada que outra versão do launcher escreveu seja perdido.

use crate::config::{read_json, write_json};
use crate::store_lock::StoreLock;
use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use std::time::{SystemTime, UNIX_EPOCH};

static LOCK: Mutex<()> = Mutex::new(());

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Instance {
    pub id: String,
    pub name: String,
    pub minecraft_version: String,
    pub game_dir: String,
    #[serde(default)]
    pub jvm_args: Vec<String>,
    #[serde(default)]
    pub min_memory_mb: u32,
    #[serde(default)]
    pub max_memory_mb: u32,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub java_path: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub yin_build: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub use_yin: Option<bool>,
    #[serde(default = "default_loader")]
    pub loader: String,
    #[serde(default)]
    pub playtime_minutes: u64,
    #[serde(default)]
    pub last_played: Option<u64>,
    /// Campos de outras versões do launcher (loader, versões instaladas…), guardados como estão.
    #[serde(flatten)]
    pub extra: Map<String, Value>,
}

fn default_loader() -> String {
    "vanilla".into()
}

/// Lê a lista. Arquivo ausente vira lista vazia; arquivo corrompido é erro, para não ser sobrescrito.
pub fn read_all(file: &Path) -> Result<Vec<Instance>, String> {
    match read_json(file)? {
        None => Ok(Vec::new()),
        Some(value) => serde_json::from_value(value)
            .map_err(|e| format!("instances.json inválido ({e}). Corrija ou remova o arquivo antes de continuar.")),
    }
}

/// Valida o id da versão do Minecraft (mesma regra do launcher antigo).
pub fn valid_version(id: &str) -> bool {
    !id.contains("..")
        && id.len() <= 64
        && id.chars().next().is_some_and(|c| c.is_ascii_alphanumeric())
        && id.chars().all(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '_' | '-'))
}

fn to_base36(mut n: u64) -> String {
    const DIGITS: &[u8] = b"0123456789abcdefghijklmnopqrstuvwxyz";
    if n == 0 {
        return "0".into();
    }
    let mut out = Vec::new();
    while n > 0 {
        out.push(DIGITS[(n % 36) as usize]);
        n /= 36;
    }
    out.reverse();
    String::from_utf8(out).unwrap_or_default()
}

/// Cria uma instância vanilla nova, com a pasta `<root>/instances/<id>`, e a grava.
#[cfg(test)]
pub fn create(file: &Path, root: &Path, name: &str, minecraft_version: &str, default_memory_mb: u32) -> Result<Instance, String> {
    create_with_options(file, root, name, minecraft_version, default_memory_mb, None)
}

/// Igual a `create`, com a opção de ligar ou desligar o Yin-Client nesta instância.
pub fn create_with_options(
    file: &Path,
    root: &Path,
    name: &str,
    minecraft_version: &str,
    default_memory_mb: u32,
    use_yin: Option<bool>,
) -> Result<Instance, String> {
    let name = name.trim();
    let minecraft_version = minecraft_version.trim();
    if name.is_empty() {
        return Err("Campo obrigatório ausente: name".into());
    }
    if !valid_version(minecraft_version) {
        return Err(format!("Versão inválida: {minecraft_version}"));
    }
    let _guard = LOCK.lock().unwrap_or_else(|e| e.into_inner());
    let _file_lock = StoreLock::acquire(file)?;
    let mut list = read_all(file)?;
    let id = new_id(minecraft_version);
    let game_dir: PathBuf = root.join("instances").join(&id);
    std::fs::create_dir_all(&game_dir).map_err(|e| e.to_string())?;
    let instance = Instance {
        id,
        name: name.to_string(),
        minecraft_version: minecraft_version.to_string(),
        game_dir: game_dir.to_string_lossy().into_owned(),
        jvm_args: Vec::new(),
        min_memory_mb: 512,
        max_memory_mb: default_memory_mb,
        java_path: None,
        yin_build: Some("yin".into()),
        use_yin,
        loader: default_loader(),
        playtime_minutes: 0,
        last_played: None,
        extra: Map::new(),
    };
    list.push(instance.clone());
    write_json(file, &list)?;
    Ok(instance)
}

/// Altera uma instância salva, sob a mesma trava das outras gravações. Id inexistente não faz nada.
pub fn update_stored(file: &Path, id: &str, change: impl FnOnce(&mut Instance)) -> Result<(), String> {
    let _guard = LOCK.lock().unwrap_or_else(|e| e.into_inner());
    let _file_lock = StoreLock::acquire(file)?;
    let mut list = read_all(file)?;
    if let Some(item) = list.iter_mut().find(|i| i.id == id) {
        change(item);
        write_json(file, &list)?;
    }
    Ok(())
}

/// Acrescenta uma instância já montada (usado ao duplicar).
pub fn push(file: &Path, instance: Instance) -> Result<(), String> {
    let _guard = LOCK.lock().unwrap_or_else(|e| e.into_inner());
    let _file_lock = StoreLock::acquire(file)?;
    let mut list = read_all(file)?;
    list.push(instance);
    write_json(file, &list)
}

/// Id novo para uma versão do Minecraft.
pub fn new_id(minecraft_version: &str) -> String {
    let millis = SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_millis()).unwrap_or(0);
    format!("{}-{}", minecraft_version.replace('.', "-"), to_base36(millis as u64))
}

/// Remove a instância da lista e apaga a pasta, mas só se ela estiver dentro de `<root>/instances`.
pub fn remove(file: &Path, root: &Path, id: &str) -> Result<(), String> {
    let _guard = LOCK.lock().unwrap_or_else(|e| e.into_inner());
    let _file_lock = StoreLock::acquire(file)?;
    let mut list = read_all(file)?;
    let Some(index) = list.iter().position(|i| i.id == id) else {
        return Err("Instância não encontrada.".into());
    };
    let removed = list.remove(index);
    let instances_root = root.join("instances");
    let folder = PathBuf::from(&removed.game_dir);
    if folder.parent() == Some(instances_root.as_path()) {
        std::fs::remove_dir_all(&folder).or_else(|e| if e.kind() == std::io::ErrorKind::NotFound { Ok(()) } else { Err(e) })
            .map_err(|e| e.to_string())?;
    }
    write_json(file, &list)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_root() -> PathBuf {
        let dir = std::env::temp_dir().join(format!("yin-inst-{}", rand::random::<u64>()));
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[test]
    fn valida_versoes() {
        assert!(valid_version("1.8.9"));
        assert!(valid_version("26.1-snapshot_2"));
        assert!(!valid_version("../x"));
        assert!(!valid_version("-1"));
        assert!(!valid_version(""));
        assert!(!valid_version("1 8"));
    }

    #[test]
    fn cria_grava_e_relê() {
        let root = temp_root();
        let file = root.join("instances.json");
        let a = create(&file, &root, "  PvP  ", "1.8.9", 4096).unwrap();
        assert_eq!(a.name, "PvP");
        assert!(a.id.starts_with("1-8-9-"));
        assert!(Path::new(&a.game_dir).is_dir());
        let list = read_all(&file).unwrap();
        assert_eq!(list.len(), 1);
        assert_eq!(list[0].max_memory_mb, 4096);
        std::fs::remove_dir_all(&root).ok();
    }

    #[test]
    fn rejeita_versao_invalida() {
        let root = temp_root();
        let file = root.join("instances.json");
        assert!(create(&file, &root, "x", "../etc", 1024).is_err());
        assert!(!file.exists());
        std::fs::remove_dir_all(&root).ok();
    }

    #[test]
    fn preserva_campos_desconhecidos_ao_regravar() {
        let root = temp_root();
        let file = root.join("instances.json");
        std::fs::write(
            &file,
            r#"[{"id":"a","name":"A","minecraftVersion":"1.20.1","gameDir":"g","loader":"fabric",
                "fabricLoaderVersion":"0.15.0","playtimeMinutes":5,"lastPlayed":10}]"#,
        )
        .unwrap();
        create(&file, &root, "B", "1.8.9", 2048).unwrap();
        let list = read_all(&file).unwrap();
        let a = list.iter().find(|i| i.id == "a").unwrap();
        assert_eq!(a.loader, "fabric");
        assert_eq!(a.extra.get("fabricLoaderVersion").and_then(Value::as_str), Some("0.15.0"));
        std::fs::remove_dir_all(&root).ok();
    }

    #[test]
    fn arquivo_corrompido_nao_e_sobrescrito() {
        let root = temp_root();
        let file = root.join("instances.json");
        std::fs::write(&file, "{ nao é json").unwrap();
        assert!(create(&file, &root, "B", "1.8.9", 2048).is_err());
        assert_eq!(std::fs::read_to_string(&file).unwrap(), "{ nao é json");
        std::fs::remove_dir_all(&root).ok();
    }

    #[test]
    fn remove_apaga_pasta_dentro_do_launcher_e_nao_fora() {
        let root = temp_root();
        let file = root.join("instances.json");
        let a = create(&file, &root, "A", "1.8.9", 2048).unwrap();
        assert!(Path::new(&a.game_dir).is_dir());
        remove(&file, &root, &a.id).unwrap();
        assert!(!Path::new(&a.game_dir).exists());
        assert!(read_all(&file).unwrap().is_empty());

        // Pasta fora de <root>/instances: some da lista, mas não é apagada.
        let outside = root.join("meus-dados");
        std::fs::create_dir_all(&outside).unwrap();
        let external = Instance { game_dir: outside.to_string_lossy().into_owned(), ..a.clone() };
        write_json(&file, &vec![external.clone()]).unwrap();
        remove(&file, &root, &external.id).unwrap();
        assert!(outside.is_dir());
        std::fs::remove_dir_all(&root).ok();
    }

    #[test]
    fn base36_basico() {
        assert_eq!(to_base36(0), "0");
        assert_eq!(to_base36(35), "z");
        assert_eq!(to_base36(36), "10");
    }
}
