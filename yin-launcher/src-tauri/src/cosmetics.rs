//! Cosméticos do Yin Client dentro de uma instância. O launcher só troca a entrada "Cosmetics"
//! do perfil ativo; o resto do arquivo (HUD, módulos, teclas) fica como o client gravou.
//!
//! 1.8.9:          <jogo>/yinclient/profiles/<perfil>.json   {version, modules: {Cosmetics: {enabled, settings}}}
//! versões novas:  <jogo>/config/yinclient/perfil*.json      {Cosmetics: {ligado, ...opções}}
//! Porta de `cosmetics.ts`.

use serde_json::{json, Map, Value};
use std::path::{Path, PathBuf};

type Json = Map<String, Value>;

const SUSPENDED: &str = "cosmeticos-suspensos.txt";

/// Predefinições do client para a versão nova: nome no ativo.txt -> arquivo perfil-<id>.json.
fn preset(active: &str) -> Option<&'static str> {
    match active {
        "PvP" => Some("pvp"),
        "BedWars" => Some("bedwars"),
        "Desempenho" => Some("desempenho"),
        "Sobrevivência" => Some("sobrevivencia"),
        "Minimalista" => Some("limpo"),
        _ => None,
    }
}

/// Nome de perfil: 1 a 32 letras, números, espaço, `_` ou `-`.
fn valid_profile_name(name: &str) -> bool {
    let len = name.chars().count();
    (1..=32).contains(&len) && name.chars().all(|c| c.is_alphanumeric() || c == ' ' || c == '_' || c == '-')
}

fn object(value: Option<&Value>) -> Json {
    value.and_then(Value::as_object).cloned().unwrap_or_default()
}

fn read_text(file: &Path) -> Result<Option<String>, String> {
    match std::fs::read_to_string(file) {
        Ok(text) => Ok(Some(text)),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(None),
        Err(e) => Err(e.to_string()),
    }
}

fn read_profile(file: &Path) -> Result<Json, String> {
    let Some(text) = read_text(file)? else {
        return Ok(Json::new());
    };
    match serde_json::from_str::<Value>(&text) {
        Ok(Value::Object(map)) => Ok(map),
        _ => Err("O perfil do Yin Client nesta instância está ilegível. Abra o jogo uma vez para ele se recuperar.".into()),
    }
}

struct Location {
    classic: bool,
    root: PathBuf,
    file: PathBuf,
    profile: String,
}

fn locate(game_dir: &Path, mc: &str) -> Result<Location, String> {
    if mc == "1.8.9" {
        let root = game_dir.join("yinclient");
        let mut profile = "default".to_string();
        if let Some(state) = read_text(&root.join("client.json"))? {
            // O client guarda o nome do perfil em uso; um valor estranho volta ao padrão.
            let found = serde_json::from_str::<Value>(&state).ok().and_then(|v| v.get("activeProfile").and_then(Value::as_str).map(String::from));
            if let Some(name) = found.filter(|n| valid_profile_name(n)) {
                profile = name;
            }
        }
        let file = root.join("profiles").join(format!("{profile}.json"));
        return Ok(Location { classic: true, root, file, profile });
    }
    let root = game_dir.join("config").join("yinclient");
    let active = read_text(&root.join("ativo.txt"))?.unwrap_or_default().trim().to_string();
    let (file, profile) = match preset(&active) {
        Some(id) => (root.join(format!("perfil-{id}.json")), active),
        None => (root.join("perfil.json"), "Padrão".to_string()),
    };
    Ok(Location { classic: false, root, file, profile })
}

fn primitives(source: &Json) -> Json {
    source
        .iter()
        .filter(|(_, v)| v.is_string() || v.is_number() || v.is_boolean())
        .map(|(k, v)| (k.clone(), v.clone()))
        .collect()
}

/// Estado dos cosméticos da instância: ligado, opções, se foram suspensos e o perfil em uso.
pub fn read(game_dir: &Path, mc: &str) -> Result<Value, String> {
    let at = locate(game_dir, mc)?;
    let root = read_profile(&at.file)?;
    let (enabled, mut settings) = if at.classic {
        let entry = object(root.get("modules").and_then(|m| m.get("Cosmetics")));
        let enabled = entry.get("enabled").and_then(Value::as_bool) == Some(true);
        (enabled, primitives(&object(entry.get("settings"))))
    } else {
        let entry = object(root.get("Cosmetics"));
        let enabled = entry.get("ligado").and_then(Value::as_bool) == Some(true);
        (enabled, primitives(&entry))
    };
    settings.remove("ligado");
    let suspended = read_text(&at.root.join(SUSPENDED))?.is_some();
    Ok(json!({ "enabled": enabled, "settings": settings, "suspended": suspended, "profile": at.profile }))
}

/// Grava o estado dos cosméticos no perfil ativo, mantendo o resto do arquivo e guardando um backup.
pub fn write(game_dir: &Path, mc: &str, enabled: bool, settings: &Json) -> Result<(), String> {
    let at = locate(game_dir, mc)?;
    if read_text(&at.root.join(SUSPENDED))?.is_some() {
        return Err("Os cosméticos estão suspensos nesta instalação.".into());
    }
    let changes = primitives(settings);
    let too_big = changes.len() > 64
        || changes.iter().any(|(k, v)| {
            let text = match v {
                Value::String(s) => s.clone(),
                other => other.to_string(),
            };
            k.chars().count() > 64 || text.chars().count() > 64
        });
    if too_big {
        return Err("Cosméticos em formato inesperado.".into());
    }
    let mut root = read_profile(&at.file)?;
    if at.classic {
        let mut modules = object(root.get("modules"));
        let mut entry = object(modules.get("Cosmetics"));
        entry.insert("enabled".into(), json!(enabled));
        let mut merged = object(entry.get("settings"));
        merged.extend(changes);
        entry.insert("settings".into(), Value::Object(merged));
        modules.insert("Cosmetics".into(), Value::Object(entry));
        root.entry("version").or_insert(json!(1));
        root.insert("modules".into(), Value::Object(modules));
    } else {
        let mut entry = object(root.get("Cosmetics"));
        entry.extend(changes);
        entry.insert("ligado".into(), json!(enabled));
        root.insert("Cosmetics".into(), Value::Object(entry));
    }
    let parent = at.file.parent().ok_or("Caminho de perfil inválido.")?;
    std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    let temp = PathBuf::from(format!("{}.tmp", at.file.display()));
    let text = serde_json::to_string_pretty(&Value::Object(root)).map_err(|e| e.to_string())?;
    std::fs::write(&temp, text).map_err(|e| e.to_string())?;
    if at.file.exists() {
        let backup = if at.classic {
            PathBuf::from(format!("{}.bak", at.file.display()))
        } else {
            at.file.with_extension("backup.json")
        };
        std::fs::copy(&at.file, backup).map_err(|e| e.to_string())?;
    }
    std::fs::rename(&temp, &at.file).map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_game() -> PathBuf {
        let dir = std::env::temp_dir().join(format!("yin-cos-{}", rand::random::<u64>()));
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[test]
    fn nome_de_perfil_aceita_so_o_seguro() {
        assert!(valid_profile_name("meu perfil_1"));
        assert!(!valid_profile_name(""));
        assert!(!valid_profile_name("../x"));
        assert!(!valid_profile_name(&"a".repeat(33)));
    }

    #[test]
    fn versao_nova_grava_e_le_sem_perder_o_resto() {
        let dir = temp_game();
        let cfg = dir.join("config").join("yinclient");
        std::fs::create_dir_all(&cfg).unwrap();
        std::fs::write(cfg.join("perfil.json"), r#"{"Hud":{"x":1},"Cosmetics":{"ligado":false,"cor":"azul"}}"#).unwrap();
        let mut s = Map::new();
        s.insert("cor".into(), json!("verde"));
        write(&dir, "1.21.4", true, &s).unwrap();
        let state = read(&dir, "1.21.4").unwrap();
        assert_eq!(state["enabled"], json!(true));
        assert_eq!(state["settings"]["cor"], json!("verde"));
        assert!(state["settings"].get("ligado").is_none());
        let raw: Value = serde_json::from_str(&std::fs::read_to_string(cfg.join("perfil.json")).unwrap()).unwrap();
        assert_eq!(raw["Hud"]["x"], json!(1), "outras partes do perfil ficam como estavam");
        std::fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn versao_1_8_9_usa_o_perfil_ativo_e_guarda_backup() {
        let dir = temp_game();
        let root = dir.join("yinclient");
        std::fs::create_dir_all(root.join("profiles")).unwrap();
        std::fs::write(root.join("client.json"), r#"{"activeProfile":"PvP"}"#).unwrap();
        std::fs::write(root.join("profiles").join("PvP.json"), r#"{"version":1,"modules":{"Cosmetics":{"enabled":false}}}"#).unwrap();
        let mut s = Map::new();
        s.insert("capa".into(), json!(3));
        write(&dir, "1.8.9", true, &s).unwrap();
        let state = read(&dir, "1.8.9").unwrap();
        assert_eq!(state["enabled"], json!(true));
        assert_eq!(state["profile"], json!("PvP"));
        assert!(root.join("profiles").join("PvP.json.bak").exists());
        std::fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn suspenso_bloqueia_a_escrita() {
        let dir = temp_game();
        let cfg = dir.join("config").join("yinclient");
        std::fs::create_dir_all(&cfg).unwrap();
        std::fs::write(cfg.join(SUSPENDED), "").unwrap();
        assert!(write(&dir, "1.21.4", true, &Map::new()).is_err());
        assert!(read(&dir, "1.21.4").unwrap()["suspended"] == json!(true));
        std::fs::remove_dir_all(&dir).ok();
    }
}
