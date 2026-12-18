#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

//! Casca Tauri do Yin Launcher.
//!
//! Inicia o núcleo TypeScript (`core/dist/host/main.js`) como processo `node` e
//! repassa as chamadas da interface por JSON, uma linha por mensagem. Os eventos
//! do núcleo (log, progresso, jogo encerrado) viram o evento Tauri `launcher-event`.

mod accounts;
mod auth;
mod config;
// Motor de download: quem chama é o perfil/versão da próxima etapa, então ainda não há uso no app.
#[allow(dead_code)]
mod downloader;
// Regras e ZIP ainda não são chamados pelo app; entram com as versões e o launch.
#[allow(dead_code)]
mod rules;
#[allow(dead_code)]
mod zip;
// Manifesto e bibliotecas: o launch ainda não chama daqui; entra com as instâncias.
#[allow(dead_code)]
mod versions;
// Arquivos do jogo: ligados ao launch na próxima parte da Etapa 3.
#[allow(dead_code)]
mod game_files;
mod instances;
mod runs;
// Launch no Rust: ainda usa só a parte que cabe sem Yin, loaders ou Microsoft.
mod java;
mod launch;
mod play;
mod yin;
mod forge;
mod fabric;
mod perf_mods;
mod msauth;
mod mods;
mod skins;
mod cosmetics;
mod news;
mod log;
mod store_lock;
mod native;

use serde_json::{json, Value};
use std::collections::HashMap;
use std::io::{BufRead, BufReader, Write};
use std::path::PathBuf;
use std::process::{Child, ChildStdin, Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{self, Sender};
use std::sync::{Arc, Mutex};
use std::time::Duration;
use tauri::{AppHandle, Emitter, Manager, State, WebviewUrl, WebviewWindowBuilder};

/// Tempo máximo de espera por uma resposta. "play" pode demorar com downloads grandes.
const REPLY_TIMEOUT: Duration = Duration::from_secs(900);

struct Host {
    child: Arc<Mutex<Child>>,
    /// Falso depois que o processo do núcleo termina.
    alive: Arc<AtomicBool>,
    stdin: Mutex<ChildStdin>,
    pending: Arc<Mutex<HashMap<u64, Sender<Value>>>>,
    next_id: Mutex<u64>,
}

fn core_script(app: &AppHandle) -> Result<PathBuf, String> {
    let script = if cfg!(debug_assertions) {
        PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("..")
            .join("dist")
            .join("host")
            .join("main.js")
    } else {
        let dir = app.path().resource_dir().map_err(|e| e.to_string())?;
        dir.join("core").join("dist").join("host").join("main.js")
    };
    Ok(strip_verbatim(script))
}

/// O Node não aceita caminhos no formato `\\?\C:\...` (o Windows usa esse formato
/// nos recursos do app instalado). Remove o prefixo antes de passar o caminho.
fn strip_verbatim(path: PathBuf) -> PathBuf {
    let text = path.to_string_lossy().into_owned();
    match text.strip_prefix(r"\\?\") {
        Some(rest) => PathBuf::from(rest),
        None => path,
    }
}

/// O Node que vem junto no app instalado; rodando do código, o do PATH.
fn node_program(app: &AppHandle) -> PathBuf {
    if !cfg!(debug_assertions) {
        if let Ok(dir) = app.path().resource_dir() {
            let bundled = dir.join("core").join("node.exe");
            if bundled.is_file() {
                return strip_verbatim(bundled);
            }
        }
    }
    PathBuf::from("node")
}

/// Guarda o que o núcleo escreveu em erro, para saber por que ele caiu.
fn record(app: &AppHandle, line: &str) {
    eprintln!("[núcleo] {line}");
    let Ok(dir) = app.path().app_log_dir() else { return };
    let _ = std::fs::create_dir_all(&dir);
    let file = dir.join("nucleo.log");
    if std::fs::metadata(&file).is_ok_and(|m| m.len() > 512 * 1024) {
        let _ = std::fs::remove_file(&file);
    }
    if let Ok(mut out) = std::fs::OpenOptions::new().create(true).append(true).open(file) {
        let _ = writeln!(out, "{line}");
    }
}

/// O núcleo em uso. Se ele tiver caído, sobe outro.
struct HostSlot(Mutex<Arc<Host>>);

impl HostSlot {
    fn current(&self, app: &AppHandle) -> Result<Arc<Host>, String> {
        let mut host = self.0.lock().map_err(|e| e.to_string())?;
        if !host.alive.load(Ordering::SeqCst) {
            *host = Arc::new(start_host(app)?);
        }
        Ok(Arc::clone(&host))
    }
}

fn start_host(app: &AppHandle) -> Result<Host, String> {
    let script = core_script(app)?;
    let mut command = Command::new(node_program(app));
    command
        .arg(&script)
        .stdin(Stdio::piped())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        // CREATE_NO_WINDOW: não abre uma janela de console para o processo auxiliar.
        command.creation_flags(0x0800_0000);
    }
    let mut child = command.spawn().map_err(|e| {
        format!("Não foi possível iniciar o núcleo do launcher. Reinstale o Yin Launcher. ({e})")
    })?;

    let stdin = child.stdin.take().ok_or("stdin do núcleo indisponível")?;
    let stdout = child.stdout.take().ok_or("stdout do núcleo indisponível")?;
    let stderr = child.stderr.take().ok_or("stderr do núcleo indisponível")?;

    let pending: Arc<Mutex<HashMap<u64, Sender<Value>>>> = Arc::new(Mutex::new(HashMap::new()));
    let reader_pending = Arc::clone(&pending);
    let reader_app = app.clone();
    let alive = Arc::new(AtomicBool::new(true));
    let child = Arc::new(Mutex::new(child));
    let reader_alive = Arc::clone(&alive);
    let reader_child = Arc::clone(&child);
    std::thread::spawn(move || {
        for line in BufReader::new(stdout).lines().map_while(Result::ok) {
            let Ok(message) = serde_json::from_str::<Value>(&line) else {
                continue;
            };
            if let Some(event) = message.get("event").and_then(Value::as_str) {
                runs::global().apply_event(event, message.get("data").unwrap_or(&Value::Null));
                if event == "log" {
                    let data = message.get("data");
                    let source = data.and_then(|d| d.get("source")).and_then(Value::as_str).unwrap_or("núcleo");
                    let text = data.and_then(|d| d.get("text")).and_then(Value::as_str).unwrap_or("");
                    log::append(source, text);
                }
                let payload = json!({
                    "event": event,
                    "data": message.get("data").cloned().unwrap_or(Value::Null),
                });
                let _ = reader_app.emit("launcher-event", payload);
            } else if let Some(id) = message.get("id").and_then(Value::as_u64) {
                let waiter = reader_pending.lock().ok().and_then(|mut map| map.remove(&id));
                if let Some(tx) = waiter {
                    let _ = tx.send(message);
                }
            }
        }
        // A saída fechou: o núcleo terminou. Quem esperava resposta é avisado na hora.
        reader_alive.store(false, Ordering::SeqCst);
        runs::global().clear();
        if let Ok(mut map) = reader_pending.lock() {
            map.clear();
        }
        let status = reader_child.lock().ok().and_then(|mut c| c.wait().ok());
        record(&reader_app, &format!("núcleo encerrado: {status:?}"));
    });

    let error_app = app.clone();
    std::thread::spawn(move || {
        for line in BufReader::new(stderr).lines().map_while(Result::ok) {
            record(&error_app, &line);
        }
    });

    // O processo filho segue vivo enquanto o app roda; ao fechar o app o stdin é
    // fechado e o núcleo encerra sozinho (ver rl.on("close") no host).
    Ok(Host {
        child,
        alive,
        stdin: Mutex::new(stdin),
        pending,
        next_id: Mutex::new(0),
    })
}

fn call(host: &Host, method: &str, params: Value) -> Result<Value, String> {
    let (tx, rx) = mpsc::channel();
    let id = {
        let mut next = host.next_id.lock().map_err(|e| e.to_string())?;
        *next += 1;
        *next
    };
    host.pending
        .lock()
        .map_err(|e| e.to_string())?
        .insert(id, tx);

    let line = format!("{}\n", json!({ "id": id, "method": method, "params": params }));
    {
        let mut stdin = host.stdin.lock().map_err(|e| e.to_string())?;
        stdin
            .write_all(line.as_bytes())
            .and_then(|_| stdin.flush())
            .map_err(|e| format!("O núcleo parou de responder: {e}"))?;
    }

    let reply = rx
        .recv_timeout(REPLY_TIMEOUT)
        .map_err(|e| match e {
            mpsc::RecvTimeoutError::Timeout => "O núcleo não respondeu a tempo.".to_string(),
            mpsc::RecvTimeoutError::Disconnected => "O launcher teve um problema interno. Tente de novo.".to_string(),
        })?;
    if let Some(error) = reply.get("error").and_then(Value::as_str) {
        return Err(error.to_string());
    }
    Ok(reply.get("result").cloned().unwrap_or(Value::Null))
}

/// Ponto único de chamada: a interface envia `method` e `params`, recebe `result` ou erro em português.
/// Erros ficam no log do dia.
#[tauri::command]
async fn rpc(app: AppHandle, method: String, params: Value, slot: State<'_, HostSlot>) -> Result<Value, String> {
    let result = rpc_route(app, method.clone(), params, slot).await;
    if let Err(message) = &result {
        log::append("erro", &format!("{method}: {message}"));
    }
    result
}

async fn rpc_route(app: AppHandle, method: String, params: Value, slot: State<'_, HostSlot>) -> Result<Value, String> {
    // Métodos já portados para o Rust respondem aqui, sem passar pelo núcleo Node.
    if let Some(result) = native::handle(&app, &method, &params).await {
        return result;
    }
    let host = slot.current(&app)?;
    // Um `play` fica marcado como "abrindo" até o núcleo responder, mesmo se der erro.
    let play_id = (method == "play")
        .then(|| params.get("instanceId").and_then(Value::as_str).map(|s| s.trim().to_string()))
        .flatten();
    if let Some(id) = &play_id {
        runs::global().begin_start(id)?;
    }
    let result = tauri::async_runtime::spawn_blocking(move || call(&host, &method, params))
        .await
        .map_err(|e| e.to_string())
        .and_then(|r| r);
    if let Some(id) = &play_id {
        runs::global().end_start(id);
    }
    result
}

/// Página oficial onde a conta Microsoft é autorizada com o código do launcher.
const MS_CODE_URL: &str = "https://www.microsoft.com/link";
const MS_AUTHORIZE_PREFIX: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?";

/// Abre o login da Microsoft em uma janela própria. A janela não tem acesso a nenhum comando do
/// launcher e não guarda a sessão: cada login começa limpo. É `async` porque criar janelas em um
/// comando síncrono trava no Windows.
#[tauri::command]
async fn open_ms_login(app: AppHandle, url: Option<String>) -> Result<(), String> {
    // Sem endereço é o login por código. Fora isso, só a página de login da Microsoft.
    let address = url.unwrap_or_else(|| MS_CODE_URL.to_string());
    if address != MS_CODE_URL && !address.starts_with(MS_AUTHORIZE_PREFIX) {
        return Err("Endereço de login inválido.".to_string());
    }
    let url: tauri::Url = address.parse().map_err(|_| "Endereço de login inválido.".to_string())?;
    if let Some(window) = app.get_webview_window("ms-login") {
        window.navigate(url).map_err(|e| e.to_string())?;
        return window.set_focus().map_err(|e| e.to_string());
    }
    WebviewWindowBuilder::new(&app, "ms-login", WebviewUrl::External(url))
        .title("Entrar com a Microsoft")
        .inner_size(480.0, 660.0)
        .center()
        .incognito(true)
        .build()
        .map(|_| ())
        .map_err(|e| e.to_string())
}

#[tauri::command]
async fn close_ms_login(app: AppHandle) {
    if let Some(window) = app.get_webview_window("ms-login") {
        let _ = window.close();
    }
}

/// Minimiza o launcher ao abrir o jogo e o traz de volta depois.
#[tauri::command]
async fn set_minimized(app: AppHandle, minimized: bool) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = if minimized {
            window.minimize()
        } else {
            window.unminimize().and_then(|_| window.set_focus())
        };
    }
}

/// Baixa o instalador novo, encerra o núcleo (o instalador troca o node.exe dele), roda o
/// instalador em modo passivo, que reabre o launcher no fim, e fecha este.
#[tauri::command]
async fn apply_update(app: AppHandle, slot: State<'_, HostSlot>) -> Result<(), String> {
    let host = slot.current(&app)?;
    tauri::async_runtime::spawn_blocking(move || {
        let reply = call(&host, "download_launcher_update", json!({}))?;
        let installer = reply.as_str().ok_or("Instalador não encontrado.")?.to_string();
        {
            let mut child = host.child.lock().map_err(|e| e.to_string())?;
            let _ = child.kill();
            let _ = child.wait();
        }
        Command::new(installer)
            .args(["/P", "/R", "/UPDATE"])
            .spawn()
            .map_err(|e| format!("Não foi possível abrir o instalador: {e}"))?;
        app.exit(0);
        Ok(())
    })
    .await
    .map_err(|e| e.to_string())?
}

fn main() {
    tauri::Builder::default()
        .setup(|app| {
            log::prune();
            log::append("launcher", &format!("versão {} iniciada", env!("CARGO_PKG_VERSION")));
            let host = start_host(app.handle())?;
            app.manage(HostSlot(Mutex::new(Arc::new(host))));
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![rpc, open_ms_login, close_ms_login, set_minimized, apply_update])
        .run(tauri::generate_context!())
        .expect("erro ao iniciar o Yin Launcher");
}
