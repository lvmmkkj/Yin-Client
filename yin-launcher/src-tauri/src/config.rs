//! Pasta de dados, leitura e gravação em JSON e ajustes globais do launcher.
//!
//! Mesmos arquivos e formato das versões anteriores (`settings.json`), para que quem já
//! usa o launcher mantenha as configurações ao trocar de versão.

use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::fs;
use std::io::ErrorKind;
use std::path::{Path, PathBuf};

pub const HOME_SECTIONS: [&str; 4] = ["stats", "news", "recent", "servers"];
const ACCENTS: [&str; 9] = ["blue", "white", "violet", "ember", "jade", "sky", "rose", "ruby", "custom"];

/// Pasta de dados: `YIN_DATA_DIR` se existir, senão a pasta de aplicativos do sistema
/// (`%APPDATA%`, `~/Library/Application Support` ou `~/.local/share`) + `YinLauncher`.
pub fn data_dir() -> PathBuf {
    if let Ok(dir) = std::env::var("YIN_DATA_DIR") {
        return PathBuf::from(dir);
    }
    let var = |name: &str| std::env::var(name).ok().filter(|v| !v.is_empty()).map(PathBuf::from);
    let base = if cfg!(windows) {
        var("APPDATA").or_else(|| var("USERPROFILE"))
    } else if cfg!(target_os = "macos") {
        var("HOME").map(|home| home.join("Library/Application Support"))
    } else {
        var("XDG_DATA_HOME").or_else(|| var("HOME").map(|home| home.join(".local/share")))
    };
    base.unwrap_or_else(|| PathBuf::from(".")).join("YinLauncher")
}

/// Lê um JSON. Arquivo inexistente devolve `None`; JSON quebrado é erro.
pub fn read_json(file: &Path) -> Result<Option<Value>, String> {
    match fs::read_to_string(file) {
        Ok(text) => serde_json::from_str(&text)
            .map(Some)
            .map_err(|e| format!("{} está corrompido: {e}", file.display())),
        Err(e) if e.kind() == ErrorKind::NotFound => Ok(None),
        Err(e) => Err(format!("não foi possível ler {}: {e}", file.display())),
    }
}

/// Grava em arquivo temporário e troca o nome no fim, para não deixar JSON pela metade.
pub fn write_json(file: &Path, value: &impl Serialize) -> Result<(), String> {
    if let Some(parent) = file.parent() {
        fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    }
    let text = serde_json::to_string_pretty(value).map_err(|e| e.to_string())?;
    let tmp = PathBuf::from(format!("{}.tmp", file.display()));
    fs::write(&tmp, text).map_err(|e| e.to_string())?;
    // No Mac e no Linux não há DPAPI: o arquivo de contas fica legível só para o próprio usuário.
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        fs::set_permissions(&tmp, fs::Permissions::from_mode(0o600)).map_err(|e| e.to_string())?;
    }
    fs::rename(&tmp, file).map_err(|e| e.to_string())
}

/// Ajustes globais do launcher. Os nomes dos campos seguem o JSON do launcher anterior.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Settings {
    pub download_concurrency: i64,
    pub network_timeout_sec: i64,
    pub retries: i64,
    pub default_jvm_args: String,
    pub accent: String,
    pub accent_color: String,
    pub theme: String,
    pub background: String,
    pub background_image: String,
    pub corners: String,
    pub font: String,
    pub show_banners: bool,
    pub game_width: i64,
    pub game_height: i64,
    pub fullscreen: bool,
    pub default_memory_mb: i64,
    pub minimize_on_play: bool,
    pub console_on_play: bool,
    pub install_yin: bool,
    pub performance_mods: bool,
    pub ui_scale: i64,
    pub reduce_motion: bool,
    pub smooth_java: bool,
    pub advanced_mode: bool,
    pub advanced_accepted: bool,
    pub java_path: String,
    pub min_memory_mb: i64,
    pub process_priority: String,
    pub game_args: String,
    pub home_order: Vec<String>,
    pub home_hidden: Vec<String>,
}

impl Default for Settings {
    fn default() -> Self {
        Settings {
            download_concurrency: 8,
            network_timeout_sec: 30,
            retries: 3,
            default_jvm_args: String::new(),
            accent: "blue".into(),
            accent_color: "#6C8CFF".into(),
            theme: "system".into(),
            background: "glow".into(),
            background_image: String::new(),
            corners: "soft".into(),
            font: "launcher".into(),
            show_banners: true,
            game_width: 854,
            game_height: 480,
            fullscreen: false,
            default_memory_mb: 2048,
            minimize_on_play: false,
            console_on_play: false,
            install_yin: true,
            performance_mods: true,
            ui_scale: 100,
            reduce_motion: false,
            smooth_java: true,
            advanced_mode: false,
            advanced_accepted: false,
            java_path: String::new(),
            min_memory_mb: 0,
            process_priority: "normal".into(),
            game_args: String::new(),
            home_order: HOME_SECTIONS.iter().map(|s| s.to_string()).collect(),
            home_hidden: Vec::new(),
        }
    }
}

fn clamp_int(value: Option<&Value>, min: i64, max: i64, fallback: i64) -> i64 {
    let n = match value.and_then(Value::as_f64) {
        Some(f) if f.is_finite() => f.round() as i64,
        _ => fallback,
    };
    n.clamp(min, max)
}

fn one_of(value: Option<&Value>, options: &[&str], fallback: &str) -> String {
    match value.and_then(Value::as_str) {
        Some(s) if options.contains(&s) => s.to_string(),
        _ => fallback.to_string(),
    }
}

fn flag(value: Option<&Value>) -> bool {
    value.and_then(Value::as_bool) == Some(true)
}

/// Só `false` explícito desliga.
fn flag_on(value: Option<&Value>) -> bool {
    value.and_then(Value::as_bool) != Some(false)
}

fn text(value: Option<&Value>, max_chars: usize, trim: bool) -> String {
    match value.and_then(Value::as_str) {
        Some(s) => {
            let s = if trim { s.trim() } else { s };
            s.chars().take(max_chars).collect()
        }
        None => String::new(),
    }
}

fn sections(value: Option<&Value>) -> Vec<String> {
    let mut out: Vec<String> = Vec::new();
    if let Some(items) = value.and_then(Value::as_array) {
        for item in items {
            if let Some(s) = item.as_str() {
                if HOME_SECTIONS.contains(&s) && !out.iter().any(|x| x == s) {
                    out.push(s.to_string());
                }
            }
        }
    }
    out
}

fn is_hex_color(s: &str) -> bool {
    s.len() == 7 && s.starts_with('#') && s[1..].chars().all(|c| c.is_ascii_hexdigit())
}

/// Fundo JPEG em data URL, com o mesmo limite de tamanho do launcher anterior.
fn is_jpeg_data_url(s: &str) -> bool {
    const PREFIX: &str = "data:image/jpeg;base64,";
    match s.strip_prefix(PREFIX) {
        Some(body) => {
            !body.is_empty()
                && body.len() <= 3_000_000
                && body.chars().all(|c| c.is_ascii_alphanumeric() || c == '+' || c == '/' || c == '=')
        }
        None => false,
    }
}

/// Limita e completa um ajuste vindo do disco ou da interface, como o `sanitizeSettings` do TS.
pub fn sanitize(raw: &Value) -> Settings {
    let d = Settings::default();
    let get = |key: &str| raw.get(key);
    let jvm_args_raw = get("defaultJvmArgs").and_then(Value::as_str).unwrap_or("");

    let mut home_order = sections(get("homeOrder"));
    for s in HOME_SECTIONS {
        if !home_order.iter().any(|x| x == s) {
            home_order.push(s.to_string());
        }
    }

    Settings {
        download_concurrency: clamp_int(get("downloadConcurrency"), 1, 32, d.download_concurrency),
        network_timeout_sec: clamp_int(get("networkTimeoutSec"), 5, 300, d.network_timeout_sec),
        retries: clamp_int(get("retries"), 0, 10, d.retries),
        default_jvm_args: text(get("defaultJvmArgs"), 500, false),
        // "mono" era o padrão antigo: fora da lista, cai no azul. Branco agora é "white".
        accent: one_of(get("accent"), &ACCENTS, &d.accent),
        accent_color: match get("accentColor").and_then(Value::as_str) {
            Some(c) if is_hex_color(c) => c.to_string(),
            _ => d.accent_color.clone(),
        },
        theme: one_of(get("theme"), &["system", "dark", "light"], &d.theme),
        background: one_of(get("background"), &["glow", "plain", "image"], &d.background),
        background_image: match get("backgroundImage").and_then(Value::as_str) {
            Some(s) if is_jpeg_data_url(s) => s.to_string(),
            _ => String::new(),
        },
        corners: one_of(get("corners"), &["square", "soft", "round"], &d.corners),
        font: one_of(get("font"), &["launcher", "system"], &d.font),
        show_banners: flag_on(get("showBanners")),
        game_width: clamp_int(get("gameWidth"), 640, 7680, d.game_width),
        game_height: clamp_int(get("gameHeight"), 360, 4320, d.game_height),
        fullscreen: flag(get("fullscreen")),
        default_memory_mb: clamp_int(get("defaultMemoryMb"), 1024, 32768, d.default_memory_mb),
        minimize_on_play: flag(get("minimizeOnPlay")),
        console_on_play: flag(get("consoleOnPlay")),
        install_yin: flag_on(get("installYin")),
        performance_mods: flag_on(get("performanceMods")),
        // Quem já usava argumentos próprios continua com o modo avançado ligado.
        advanced_mode: match get("advancedMode").and_then(Value::as_bool) {
            Some(b) => b,
            None => !jvm_args_raw.trim().is_empty(),
        },
        advanced_accepted: flag(get("advancedAccepted")),
        java_path: text(get("javaPath"), 500, true),
        min_memory_mb: clamp_int(get("minMemoryMb"), 0, 32768, 0),
        process_priority: one_of(get("processPriority"), &["normal", "above", "high"], &d.process_priority),
        game_args: text(get("gameArgs"), 500, false),
        home_order,
        home_hidden: sections(get("homeHidden")),
        ui_scale: clamp_int(get("uiScale"), 90, 150, d.ui_scale),
        reduce_motion: flag(get("reduceMotion")),
        smooth_java: flag_on(get("smoothJava")),
    }
}

pub fn settings_file() -> PathBuf {
    data_dir().join("settings.json")
}

pub fn read_settings() -> Result<Settings, String> {
    let raw = read_json(&settings_file())?.unwrap_or(Value::Object(Default::default()));
    Ok(sanitize(&raw))
}

pub fn save_settings(raw: &Value) -> Result<Settings, String> {
    let next = sanitize(raw);
    write_json(&settings_file(), &next)?;
    Ok(next)
}

pub fn reset_settings() -> Result<Settings, String> {
    let defaults = Settings::default();
    write_json(&settings_file(), &defaults)?;
    Ok(defaults)
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn vazio_usa_os_padroes() {
        let s = sanitize(&json!({}));
        assert_eq!(s, Settings::default());
        assert_eq!(s.accent, "blue");
    }

    #[test]
    fn limites_numericos_sao_aplicados() {
        let s = sanitize(&json!({ "downloadConcurrency": 999, "retries": -4, "uiScale": 10 }));
        assert_eq!(s.download_concurrency, 32);
        assert_eq!(s.retries, 0);
        assert_eq!(s.ui_scale, 90);
    }

    #[test]
    fn valores_invalidos_voltam_ao_padrao() {
        let s = sanitize(&json!({ "accent": "neon", "accentColor": "azul", "theme": 3, "corners": "x" }));
        assert_eq!(s.accent, "blue");
        assert_eq!(s.accent_color, "#6C8CFF");
        assert_eq!(s.theme, "system");
        assert_eq!(s.corners, "soft");
    }

    #[test]
    fn ordem_da_inicio_inclui_secoes_novas_sem_repetir() {
        let s = sanitize(&json!({ "homeOrder": ["news", "news", "lixo"], "homeHidden": ["servers", "x"] }));
        assert_eq!(s.home_order, vec!["news", "stats", "recent", "servers"]);
        assert_eq!(s.home_hidden, vec!["servers"]);
    }

    #[test]
    fn quem_tinha_jvm_mantem_modo_avancado() {
        assert!(sanitize(&json!({ "defaultJvmArgs": "-Xmx2G" })).advanced_mode);
        assert!(!sanitize(&json!({ "defaultJvmArgs": "   " })).advanced_mode);
        assert!(!sanitize(&json!({ "defaultJvmArgs": "-Xmx2G", "advancedMode": false })).advanced_mode);
    }

    #[test]
    fn imagem_de_fundo_so_aceita_jpeg_em_data_url() {
        assert_eq!(sanitize(&json!({ "backgroundImage": "data:image/jpeg;base64,AAAA" })).background_image, "data:image/jpeg;base64,AAAA");
        assert_eq!(sanitize(&json!({ "backgroundImage": "data:image/png;base64,AAAA" })).background_image, "");
        assert_eq!(sanitize(&json!({ "backgroundImage": "data:image/jpeg;base64,AA AA" })).background_image, "");
    }

    #[test]
    fn booleanos_seguem_o_comportamento_do_ts() {
        let s = sanitize(&json!({ "showBanners": false, "installYin": "não", "fullscreen": "true" }));
        assert!(!s.show_banners);
        assert!(s.install_yin, "só false explícito desliga");
        assert!(!s.fullscreen, "só true explícito liga");
    }

    #[test]
    fn json_do_ts_e_lido_sem_perda() {
        // Mesmos nomes de campo gravados pelo launcher anterior.
        let s = sanitize(&json!({ "gameWidth": 1280, "gameHeight": 720, "processPriority": "high" }));
        let back: Settings = serde_json::from_value(serde_json::to_value(&s).unwrap()).unwrap();
        assert_eq!(back, s);
        assert_eq!(back.game_width, 1280);
    }
}
