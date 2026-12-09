#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

//! Casca Tauri do Yin Launcher.
//!
//! Inicia o núcleo TypeScript (`core/dist/host/main.js`) como processo `node` e
//! repassa as chamadas da interface por JSON, uma linha por mensagem. Os eventos
//! do núcleo (log, progresso, jogo encerrado) viram o evento Tauri `launcher-event`.

use serde_json::{json, Value};
use std::collections::HashMap;
use std::io::{BufRead, BufReader, Write};
use std::path::PathBuf;
use std::process::{Child, ChildStdin, Command, Stdio};
use std::sync::mpsc::{self, Sender};
use std::sync::{Arc, Mutex};
use std::time::Duration;
use tauri::{AppHandle, Emitter, Manager, State, WebviewUrl, WebviewWindowBuilder};

/// Tempo máximo de espera por uma resposta. "play" pode demorar com downloads grandes.
const REPLY_TIMEOUT: Duration = Duration::from_secs(900);

struct Host {
    child: Mutex<Child>,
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
    std::thread::spawn(move || {
        for line in BufReader::new(stdout).lines().map_while(Result::ok) {
            let Ok(message) = serde_json::from_str::<Value>(&line) else {
                continue;
            };
            if let Some(event) = message.get("event").and_then(Value::as_str) {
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
    });

    std::thread::spawn(move || {
        for line in BufReader::new(stderr).lines().map_while(Result::ok) {
            eprintln!("[núcleo] {line}");
        }
    });

    // O processo filho segue vivo enquanto o app roda; ao fechar o app o stdin é
    // fechado e o núcleo encerra sozinho (ver rl.on("close") no host).
    Ok(Host {
        child: Mutex::new(child),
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
        .map_err(|_| "O núcleo não respondeu a tempo.".to_string())?;
    if let Some(error) = reply.get("error").and_then(Value::as_str) {
        return Err(error.to_string());
    }
    Ok(reply.get("result").cloned().unwrap_or(Value::Null))
}

/// Ponto único de chamada: a interface envia `method` e `params`, recebe `result` ou erro em português.
#[tauri::command]
async fn rpc(method: String, params: Value, host: State<'_, Arc<Host>>) -> Result<Value, String> {
    let host = Arc::clone(host.inner());
    tauri::async_runtime::spawn_blocking(move || call(&host, &method, params))
        .await
        .map_err(|e| e.to_string())?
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
async fn apply_update(app: AppHandle, host: State<'_, Arc<Host>>) -> Result<(), String> {
    let host = Arc::clone(host.inner());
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
            let host = start_host(app.handle())?;
            app.manage(Arc::new(host));
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![rpc, open_ms_login, close_ms_login, set_minimized, apply_update])
        .run(tauri::generate_context!())
        .expect("erro ao iniciar o Yin Launcher");
}
