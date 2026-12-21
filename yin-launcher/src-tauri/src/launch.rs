//! Montagem dos argumentos do `java` e processo do jogo. Porta de `launch.ts`.
//! A montagem é pura e testada; o processo lê stdout/stderr e manda as linhas, com tokens
//! trocados por [REDACTED], para quem chamou.

use crate::versions::{self, ResolvedLibrary, VersionJson};
use crate::rules::Context;
use std::collections::HashMap;
use std::io::{BufRead, BufReader, Read};
use std::path::{Path, PathBuf};
use std::process::{Child, Command, Stdio};

pub struct Window {
    pub width: i64,
    pub height: i64,
    pub fullscreen: bool,
}

pub struct LaunchInput<'a> {
    pub json: &'a VersionJson,
    pub game_dir: &'a Path,
    pub client_jar: &'a Path,
    pub libraries: &'a [ResolvedLibrary],
    pub lib_root: &'a Path,
    pub assets_dir: &'a Path,
    pub game_assets_dir: Option<&'a Path>,
    pub natives_dir: &'a Path,
    pub username: &'a str,
    pub uuid: &'a str,
    /// Token da conta Microsoft; offline usa "0".
    pub access_token: &'a str,
    /// "msa" para Microsoft, "legacy" para offline.
    pub user_type: &'a str,
    pub min_memory_mb: i64,
    pub max_memory_mb: i64,
    /// JVM já filtrados (padrão do launcher antes dos da instância).
    pub jvm_args: &'a [String],
    pub server: Option<(&'a str, i64)>,
    pub window: Option<&'a Window>,
    pub extra_game_args: &'a [String],
    pub ctx: &'a Context,
}

#[cfg(windows)]
const SEP: &str = ";";
#[cfg(not(windows))]
const SEP: &str = ":";

/// Classpath: bibliotecas comuns e, no fim, o client.jar.
pub fn classpath(lib_root: &Path, libraries: &[ResolvedLibrary], client_jar: &Path) -> String {
    let mut parts: Vec<String> = libraries
        .iter()
        .filter(|l| !l.native)
        .map(|l| lib_root.join(&l.path).to_string_lossy().into_owned())
        .collect();
    parts.push(client_jar.to_string_lossy().into_owned());
    parts.join(SEP)
}

/// Troca `${chave}` pelo valor; chave desconhecida vira vazio, como no launcher antigo.
fn fill(text: &str, vars: &HashMap<&str, String>) -> String {
    let mut out = String::new();
    let mut rest = text;
    while let Some(start) = rest.find("${") {
        out.push_str(&rest[..start]);
        let after = &rest[start + 2..];
        match after.find('}') {
            Some(end) => {
                let key = &after[..end];
                out.push_str(vars.get(key).map(String::as_str).unwrap_or(""));
                rest = &after[end + 1..];
            }
            None => {
                out.push_str(&rest[start..]);
                rest = "";
            }
        }
    }
    out.push_str(rest);
    out
}

/// Argumentos para entrar direto num servidor: 1.20+ usa `--quickPlayMultiplayer`, antes `--server`/`--port`.
pub fn server_args(version_id: &str, host: &str, port: i64) -> Vec<String> {
    let mut parts = version_id.split('.');
    let major = parts.next().and_then(|p| p.parse::<u32>().ok());
    let minor = parts.next().and_then(|p| p.chars().take_while(|c| c.is_ascii_digit()).collect::<String>().parse::<u32>().ok());
    let modern = matches!((major, minor), (Some(ma), Some(mi)) if ma > 1 || mi >= 20);
    if modern {
        vec!["--quickPlayMultiplayer".into(), format!("{host}:{port}")]
    } else {
        vec!["--server".into(), host.into(), "--port".into(), port.to_string()]
    }
}

pub fn window_args(window: &Window) -> Vec<String> {
    if window.fullscreen {
        vec!["--fullscreen".into()]
    } else {
        vec!["--width".into(), window.width.to_string(), "--height".into(), window.height.to_string()]
    }
}

/// Lista completa para o `java`: memória, JVM, classe principal e argumentos do jogo.
pub fn build_args(input: &LaunchInput) -> Vec<String> {
    let json = input.json;
    let mut vars: HashMap<&str, String> = HashMap::new();
    vars.insert("auth_player_name", input.username.into());
    vars.insert("version_name", json.id.clone());
    vars.insert("game_directory", input.game_dir.to_string_lossy().into_owned());
    vars.insert("assets_root", input.assets_dir.to_string_lossy().into_owned());
    vars.insert("assets_index_name", json.asset_index.as_ref().map(|a| a.id.clone()).unwrap_or_default());
    vars.insert("auth_uuid", input.uuid.into());
    vars.insert("auth_access_token", input.access_token.into());
    vars.insert("clientid", String::new());
    vars.insert("auth_xuid", String::new());
    vars.insert("user_type", input.user_type.into());
    vars.insert("version_type", json.kind.clone());
    vars.insert("natives_directory", input.natives_dir.to_string_lossy().into_owned());
    vars.insert("launcher_name", "YinLauncher".into());
    vars.insert("launcher_version", env!("CARGO_PKG_VERSION").into());
    vars.insert("classpath", classpath(input.lib_root, input.libraries, input.client_jar));
    vars.insert("library_directory", input.lib_root.to_string_lossy().into_owned());
    vars.insert("classpath_separator", SEP.into());
    let game_assets = input.game_assets_dir.unwrap_or(input.assets_dir);
    vars.insert("game_assets", game_assets.to_string_lossy().into_owned());
    vars.insert("user_properties", "{}".into());
    vars.insert("resolution_width", "854".into());
    vars.insert("resolution_height", "480".into());

    let memory = vec![format!("-Xms{}M", input.min_memory_mb), format!("-Xmx{}M", input.max_memory_mb)];
    let jvm_from_json: Vec<String> = match &json.arguments {
        Some(args) => versions::expand_arguments(&args.jvm, input.ctx).iter().map(|a| fill(a, &vars)).collect(),
        None => ["-Djava.library.path=${natives_directory}", "-cp", "${classpath}"]
            .iter()
            .map(|a| fill(a, &vars))
            .collect(),
    };
    let game_from_json: Vec<String> = match &json.arguments {
        Some(args) => versions::expand_arguments(&args.game, input.ctx).iter().map(|a| fill(a, &vars)).collect(),
        None => json
            .minecraft_arguments
            .as_deref()
            .unwrap_or("")
            .split_whitespace()
            .map(|a| fill(a, &vars))
            .collect(),
    };

    let mut out = memory;
    out.extend(input.jvm_args.iter().cloned());
    out.extend(jvm_from_json);
    out.push(json.main_class.clone().unwrap_or_default());
    out.extend(game_from_json);
    if let Some(window) = input.window {
        out.extend(window_args(window));
    }
    if let Some((host, port)) = input.server {
        out.extend(server_args(&json.id, host, port));
    }
    out.extend(input.extra_game_args.iter().cloned());
    out
}

/// Flags de coleta de lixo do "Suavizar Java". Não entram se a instância já escolheu um coletor.
const SMOOTH_FLAGS: [&str; 6] = [
    "-XX:+UnlockExperimentalVMOptions",
    "-XX:+UseG1GC",
    "-XX:G1NewSizePercent=20",
    "-XX:G1ReservePercent=20",
    "-XX:MaxGCPauseMillis=50",
    "-XX:G1HeapRegionSize=32M",
];

pub fn with_smooth_flags(user_args: &[String], enabled: bool) -> Vec<String> {
    let has_gc = user_args.iter().any(|a| {
        a.starts_with("-XX:+Use") && a.ends_with("GC")
    });
    if enabled && !has_gc {
        SMOOTH_FLAGS.iter().map(|s| s.to_string()).chain(user_args.iter().cloned()).collect()
    } else {
        user_args.to_vec()
    }
}

/// Troca tokens por [REDACTED] antes da linha ir para o log.
pub fn redact(text: &str, secrets: &[String]) -> String {
    let mut out = text.to_string();
    for secret in secrets.iter().filter(|s| s.len() >= 8) {
        out = out.replace(secret.as_str(), "[REDACTED]");
    }
    out
}

/// Prioridade do processo do jogo: "above" (acima do normal) ou "high". No Windows muda a classe;
/// nas outras plataformas não há efeito. Devolve false se o sistema recusou.
pub fn set_priority(child: &Child, priority: &str) -> bool {
    #[cfg(windows)]
    {
        use std::os::windows::io::AsRawHandle;
        use windows::Win32::Foundation::HANDLE;
        use windows::Win32::System::Threading::{SetPriorityClass, ABOVE_NORMAL_PRIORITY_CLASS, HIGH_PRIORITY_CLASS};
        let class = if priority == "high" { HIGH_PRIORITY_CLASS } else { ABOVE_NORMAL_PRIORITY_CLASS };
        let handle = HANDLE(child.as_raw_handle() as _);
        unsafe { SetPriorityClass(handle, class).is_ok() }
    }
    #[cfg(not(windows))]
    {
        let _ = (child, priority);
        true
    }
}

/// Inicia o processo do jogo com `cwd` na pasta da instância.
pub fn spawn(java: &Path, args: &[String], cwd: &Path) -> Result<Child, String> {
    let mut cmd = Command::new(java);
    cmd.args(args).current_dir(cwd).stdout(Stdio::piped()).stderr(Stdio::piped());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        cmd.creation_flags(0x0800_0000); // CREATE_NO_WINDOW
    }
    cmd.spawn().map_err(|e| format!("Falha ao iniciar o Java: {e}"))
}

/// Lê uma saída linha a linha em uma thread e entrega cada linha (já redigida) a `on_line`.
pub fn pipe<R: Read + Send + 'static>(stream: R, secrets: Vec<String>, on_line: impl Fn(String) + Send + 'static) {
    std::thread::spawn(move || {
        each_line(BufReader::new(stream), |line| on_line(redact(line, &secrets)));
    });
}

/// Lê linha a linha sem exigir UTF-8: o Java no Windows escreve acentos em outra codificação,
/// e isso não pode encerrar o log.
fn each_line(mut reader: impl BufRead, mut on_line: impl FnMut(&str)) {
    let mut bytes = Vec::new();
    while reader.read_until(b'\n', &mut bytes).is_ok_and(|n| n > 0) {
        on_line(String::from_utf8_lossy(&bytes).trim_end_matches(['\r', '\n']));
        bytes.clear();
    }
}

/// Pasta do jogo com o caminho de natives, para o log e para o chamador.
pub fn natives_dir(data_dir: &Path, version_id: &str) -> PathBuf {
    data_dir.join("versions").join(version_id).join("natives")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn log_continues_after_invalid_utf8() {
        let mut lines = Vec::new();
        each_line(&b"ol\xe1\r\nfim\n"[..], |line| lines.push(line.to_string()));
        assert_eq!(lines, ["ol\u{fffd}", "fim"]);
    }
    use crate::versions::VersionJson;

    fn ctx(os: &'static str) -> Context {
        Context { os_name: os, arch: "x64", features: HashMap::new() }
    }

    fn json(text: &str) -> VersionJson {
        serde_json::from_str(text).unwrap()
    }

    const LEGADA: &str = r#"{"id":"1.8.9","type":"release","mainClass":"net.minecraft.client.main.Main",
        "minecraftArguments":"--username ${auth_player_name} --version ${version_name} --gameDir ${game_directory} --assetsDir ${assets_root} --uuid ${auth_uuid} --accessToken ${auth_access_token} --userType ${user_type}",
        "assetIndex":{"id":"1.8","url":"u","sha1":"s","size":1},
        "downloads":{"client":{"url":"u","sha1":"s","size":1}}}"#;

    #[test]
    fn monta_argumentos_do_formato_antigo() {
        let v = json(LEGADA);
        let c = ctx("windows");
        let libs: Vec<ResolvedLibrary> = vec![];
        let jvm = vec!["-Dfoo=1".to_string()];
        let input = LaunchInput {
            json: &v,
            game_dir: Path::new("G"),
            client_jar: Path::new("C.jar"),
            libraries: &libs,
            lib_root: Path::new("L"),
            assets_dir: Path::new("A"),
            game_assets_dir: None,
            natives_dir: Path::new("N"),
            username: "Steve",
            uuid: "uuid-1",
            access_token: "0",
            user_type: "legacy",
            min_memory_mb: 512,
            max_memory_mb: 2048,
            jvm_args: &jvm,
            server: None,
            window: None,
            extra_game_args: &[],
            ctx: &c,
        };
        let args = build_args(&input);
        assert_eq!(&args[..3], &["-Xms512M", "-Xmx2048M", "-Dfoo=1"]);
        assert!(args.contains(&"net.minecraft.client.main.Main".to_string()));
        let pos = args.iter().position(|a| a == "--username").unwrap();
        assert_eq!(args[pos + 1], "Steve");
        assert!(args.contains(&"legacy".to_string()));
        assert!(args.contains(&"0".to_string()), "token offline é 0");
    }

    #[test]
    fn janela_e_servidor_entram_no_fim() {
        let v = json(LEGADA);
        let c = ctx("linux");
        let w = Window { width: 854, height: 480, fullscreen: false };
        let input = LaunchInput {
            json: &v,
            game_dir: Path::new("G"),
            client_jar: Path::new("C.jar"),
            libraries: &[],
            lib_root: Path::new("L"),
            assets_dir: Path::new("A"),
            game_assets_dir: None,
            natives_dir: Path::new("N"),
            username: "S",
            uuid: "u",
            access_token: "0",
            user_type: "legacy",
            min_memory_mb: 1,
            max_memory_mb: 2,
            jvm_args: &[],
            server: Some(("mc.exemplo", 25565)),
            window: Some(&w),
            extra_game_args: &["--demo".to_string()],
            ctx: &c,
        };
        let args = build_args(&input);
        let tail = &args[args.len() - 9..args.len() - 1];
        assert_eq!(tail, &["--width", "854", "--height", "480", "--server", "mc.exemplo", "--port", "25565"]);
        assert_eq!(args.last().unwrap(), "--demo");
    }

    #[test]
    fn servidor_moderno_usa_quickplay() {
        assert_eq!(server_args("1.21.4", "h", 1), vec!["--quickPlayMultiplayer", "h:1"]);
        assert_eq!(server_args("26.1", "h", 1), vec!["--quickPlayMultiplayer", "h:1"]);
        assert_eq!(server_args("1.19.4", "h", 1)[0], "--server");
        assert_eq!(server_args("24w14a", "h", 1)[0], "--server");
    }

    #[test]
    fn classpath_tem_client_no_fim_e_pula_natives() {
        let libs = vec![
            ResolvedLibrary { path: "a/a.jar".into(), url: String::new(), sha1: None, size: None, native: false, exclude: vec![] },
            ResolvedLibrary { path: "n/n.jar".into(), url: String::new(), sha1: None, size: None, native: true, exclude: vec![] },
        ];
        let cp = classpath(Path::new("L"), &libs, Path::new("C.jar"));
        assert!(cp.ends_with("C.jar"));
        assert!(!cp.contains("n.jar"));
        assert_eq!(cp.matches(SEP).count(), 1);
    }

    #[test]
    fn suavizar_nao_mexe_se_ja_ha_coletor() {
        let plain = vec!["-Xss1M".to_string()];
        assert_eq!(with_smooth_flags(&plain, true).len(), plain.len() + 6);
        let own = vec!["-XX:+UseParallelGC".to_string()];
        assert_eq!(with_smooth_flags(&own, true), own);
        assert_eq!(with_smooth_flags(&plain, false), plain);
    }

    #[test]
    fn redige_tokens_curtos_fica_intacto() {
        let secrets = vec!["segredo-longo-123".to_string(), "abc".to_string()];
        assert_eq!(redact("token=segredo-longo-123 abc", &secrets), "token=[REDACTED] abc");
    }

    #[test]
    fn preenchimento_de_variavel_desconhecida_vira_vazio() {
        let mut vars = HashMap::new();
        vars.insert("a", "1".to_string());
        assert_eq!(fill("x${a}y${nada}z", &vars), "x1yz");
        assert_eq!(fill("sem fecho ${a", &vars), "sem fecho ${a");
    }
}
