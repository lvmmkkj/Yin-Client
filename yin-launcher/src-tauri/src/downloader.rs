//! Baixador concorrente com retry, verificação de hash e escrita atômica.
//!
//! Mesmo contrato do `downloader.ts`: arquivos já válidos são pulados; cada download grava em
//! `<destino>.part` e só vira o nome final depois que o hash (ou o tamanho) confere, então um
//! arquivo corrompido nunca fica com o nome final. Hash é calculado durante a escrita, sem
//! reler o arquivo.

use reqwest::Client;
use sha1::Sha1;
use sha2::{Digest, Sha256, Sha512};
use std::path::{Path, PathBuf};
use std::sync::{Arc, OnceLock};
use std::time::Duration;
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::sync::Semaphore;
use tokio::task::JoinSet;

#[derive(Debug, Clone)]
pub struct Job {
    pub url: String,
    pub dest: PathBuf,
    pub sha1: Option<String>,
    pub sha256: Option<String>,
    pub sha512: Option<String>,
    pub size: Option<u64>,
}

#[derive(Debug, Clone, Copy)]
pub struct Options {
    pub concurrency: usize,
    pub retries: u32,
    pub timeout: Duration,
}

#[derive(Debug, Clone, PartialEq)]
pub struct Progress {
    pub stage: String,
    pub done: usize,
    pub total: usize,
}

/// Um só cliente HTTP no launcher inteiro, para reaproveitar conexões.
pub fn client() -> &'static Client {
    static CLIENT: OnceLock<Client> = OnceLock::new();
    CLIENT.get_or_init(|| Client::builder().build().unwrap_or_else(|_| Client::new()))
}

fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

pub fn sha1_hex(data: &[u8]) -> String {
    hex(&Sha1::digest(data))
}

/// Hash de um arquivo em blocos de 64 KiB, sem carregar tudo na memória.
async fn file_digest<D: Digest + Default>(path: &Path) -> std::io::Result<String> {
    let mut file = tokio::fs::File::open(path).await?;
    let mut hasher = D::default();
    let mut buf = vec![0u8; 64 * 1024];
    loop {
        let n = file.read(&mut buf).await?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hex(&hasher.finalize()))
}

/// Verdadeiro se o destino existe e bate com o hash (ou, sem hash, com o tamanho) do job.
pub async fn matches(job: &Job) -> bool {
    let Ok(meta) = tokio::fs::metadata(&job.dest).await else {
        return false;
    };
    if !meta.is_file() {
        return false;
    }
    // Assets têm o próprio SHA-1 como nome e só ganham esse nome depois de conferidos.
    // shortcut: corrupção que mantém o tamanho passa; reler o hash se surgir um botão "reparar".
    let named_by_hash = job.sha1.as_deref().is_some_and(|h| job.dest.file_name().is_some_and(|n| n == h));
    if named_by_hash && job.size == Some(meta.len()) {
        return true;
    }
    if let Some(want) = &job.sha1 {
        return file_digest::<Sha1>(&job.dest).await.is_ok_and(|h| h.eq_ignore_ascii_case(want));
    }
    if let Some(want) = &job.sha256 {
        return file_digest::<Sha256>(&job.dest).await.is_ok_and(|h| h.eq_ignore_ascii_case(want));
    }
    if let Some(want) = &job.sha512 {
        return file_digest::<Sha512>(&job.dest).await.is_ok_and(|h| h.eq_ignore_ascii_case(want));
    }
    job.size.is_none_or(|size| meta.len() == size)
}

/// Uma tentativa: baixa para `.part`, confere e renomeia.
async fn fetch_once(client: &Client, job: &Job, opts: Options) -> Result<(), String> {
    if let Some(parent) = job.dest.parent() {
        tokio::fs::create_dir_all(parent).await.map_err(|e| e.to_string())?;
    }
    let part = PathBuf::from(format!("{}.part", job.dest.display()));
    // O limite vale para cada espera pela rede: um arquivo grande em internet lenta não é cortado.
    let idle = || "a rede parou de responder".to_string();
    let mut res = tokio::time::timeout(opts.timeout, client.get(&job.url).send())
        .await
        .map_err(|_| idle())?
        .map_err(|e| e.to_string())?;
    if !res.status().is_success() {
        return Err(format!("HTTP {}", res.status().as_u16()));
    }

    let mut file = tokio::fs::File::create(&part).await.map_err(|e| e.to_string())?;
    let mut sha1 = job.sha1.as_ref().map(|_| Sha1::new());
    let mut sha256 = job.sha256.as_ref().map(|_| Sha256::new());
    let mut sha512 = job.sha512.as_ref().map(|_| Sha512::new());
    let mut written: u64 = 0;
    while let Some(chunk) = tokio::time::timeout(opts.timeout, res.chunk()).await.map_err(|_| idle())?.map_err(|e| e.to_string())? {
        if let Some(h) = sha1.as_mut() {
            h.update(&chunk);
        }
        if let Some(h) = sha256.as_mut() {
            h.update(&chunk);
        }
        if let Some(h) = sha512.as_mut() {
            h.update(&chunk);
        }
        file.write_all(&chunk).await.map_err(|e| e.to_string())?;
        written += chunk.len() as u64;
    }
    file.flush().await.map_err(|e| e.to_string())?;
    drop(file);

    // Todo hash declarado tem de bater; sem hash, vale o tamanho.
    let declared = job.sha1.is_some() || job.sha256.is_some() || job.sha512.is_some();
    let ok = if declared {
        let ok1 = match (sha1, &job.sha1) { (Some(h), Some(w)) => hex(&h.finalize()).eq_ignore_ascii_case(w), _ => true };
        let ok256 = match (sha256, &job.sha256) { (Some(h), Some(w)) => hex(&h.finalize()).eq_ignore_ascii_case(w), _ => true };
        let ok512 = match (sha512, &job.sha512) { (Some(h), Some(w)) => hex(&h.finalize()).eq_ignore_ascii_case(w), _ => true };
        ok1 && ok256 && ok512
    } else {
        job.size.is_none_or(|size| size == written)
    };
    if !ok {
        let _ = tokio::fs::remove_file(&part).await;
        return Err("hash ou tamanho não confere".into());
    }
    tokio::fs::rename(&part, &job.dest).await.map_err(|e| e.to_string())
}

/// Retry com backoff exponencial (500 ms, 1 s, 2 s...) em volta de `fetch_once`.
async fn fetch_one(client: &Client, job: &Job, opts: Options) -> Result<(), String> {
    if matches(job).await {
        return Ok(());
    }
    let mut last = String::new();
    for attempt in 0..=opts.retries {
        if attempt > 0 {
            tokio::time::sleep(Duration::from_millis(500 * 2u64.pow(attempt - 1))).await;
        }
        match fetch_once(client, job, opts).await {
            Ok(()) => return Ok(()),
            Err(e) => last = e,
        }
    }
    Err(format!("{}: {}", job.url, last))
}

/// Roda todos os jobs com no máximo `opts.concurrency` ao mesmo tempo. `on_progress` é
/// chamado uma vez no início e depois a cada job que termina. Falhas são juntadas no erro final.
pub async fn run(stage: &str, mut jobs: Vec<Job>, opts: Options, mut on_progress: impl FnMut(Progress)) -> Result<(), String> {
    // Destino repetido (assets com o mesmo conteúdo) faria duas tarefas gravarem o mesmo .part.
    let mut seen = std::collections::HashSet::new();
    jobs.retain(|job| seen.insert(job.dest.clone()));
    let total = jobs.len();
    let mut done = 0;
    on_progress(Progress { stage: stage.to_string(), done, total });

    let semaphore = Arc::new(Semaphore::new(opts.concurrency.max(1)));
    let mut set = JoinSet::new();
    for job in jobs {
        let semaphore = Arc::clone(&semaphore);
        let client = client().clone();
        set.spawn(async move {
            let _permit = semaphore.acquire_owned().await.map_err(|e| e.to_string())?;
            fetch_one(&client, &job, opts).await
        });
    }

    let mut errors: Vec<String> = Vec::new();
    while let Some(joined) = set.join_next().await {
        done += 1;
        on_progress(Progress { stage: stage.to_string(), done, total });
        match joined {
            Ok(Ok(())) => {}
            Ok(Err(e)) => errors.push(e),
            Err(e) => errors.push(e.to_string()),
        }
    }
    match errors.first() {
        Some(first) => Err(format!("{} arquivo(s) falharam em \"{stage}\". Primeiro: {first}", errors.len())),
        None => Ok(()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::atomic::{AtomicUsize, Ordering};
    use tokio::net::TcpListener;

    /// Servidor de teste: `/ok` sempre responde, `/flaky` falha na primeira vez, o resto dá 404.
    async fn spawn_server() -> String {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let base = format!("http://{}", listener.local_addr().unwrap());
        let flaky_hits = Arc::new(AtomicUsize::new(0));
        tokio::spawn(async move {
            loop {
                let Ok((mut stream, _)) = listener.accept().await else { break };
                let flaky_hits = Arc::clone(&flaky_hits);
                tokio::spawn(async move {
                    let mut buf = vec![0u8; 4096];
                    let n = stream.read(&mut buf).await.unwrap_or(0);
                    let head = String::from_utf8_lossy(&buf[..n]).to_string();
                    let path = head.split_whitespace().nth(1).unwrap_or("/").to_string();
                    let (status, body): (&str, &str) = match path.as_str() {
                        "/ok" => ("200 OK", "hello world"),
                        "/flaky" => {
                            if flaky_hits.fetch_add(1, Ordering::SeqCst) == 0 {
                                ("500 Internal Server Error", "")
                            } else {
                                ("200 OK", "flaky body")
                            }
                        }
                        _ => ("404 Not Found", ""),
                    };
                    let response = format!(
                        "HTTP/1.1 {status}\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{body}",
                        body.len()
                    );
                    let _ = tokio::io::AsyncWriteExt::write_all(&mut stream, response.as_bytes()).await;
                });
            }
        });
        base
    }

    fn temp_dir() -> PathBuf {
        let dir = std::env::temp_dir().join(format!("yin-dl-{}", rand::random::<u64>()));
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    fn opts(retries: u32) -> Options {
        Options { concurrency: 4, retries, timeout: Duration::from_secs(5) }
    }

    const SHA1_HELLO: &str = "2aae6c35c94fcfb415dbe95f408b9ce91ee846ed";

    #[tokio::test]
    async fn baixa_confere_o_hash_e_nao_deixa_part() {
        let base = spawn_server().await;
        let dir = temp_dir();
        let dest = dir.join("a.txt");
        let job = Job { url: format!("{base}/ok"), dest: dest.clone(), sha1: Some(SHA1_HELLO.into()), sha256: None, sha512: None, size: None };
        run("teste", vec![job], opts(0), |_| {}).await.unwrap();
        assert_eq!(std::fs::read_to_string(&dest).unwrap(), "hello world");
        assert!(!dir.join("a.txt.part").exists());
    }

    #[tokio::test]
    async fn hash_errado_falha_e_nao_cria_o_arquivo_final() {
        let base = spawn_server().await;
        let dir = temp_dir();
        let dest = dir.join("b.txt");
        let job = Job { url: format!("{base}/ok"), dest: dest.clone(), sha1: Some("0".repeat(40)), sha256: None, sha512: None, size: None };
        let err = run("teste", vec![job], opts(0), |_| {}).await.unwrap_err();
        assert!(err.contains("hash ou tamanho não confere"), "{err}");
        assert!(!dest.exists());
        assert!(!dir.join("b.txt.part").exists());
    }

    #[tokio::test]
    async fn arquivo_valido_ja_existente_e_pulado() {
        let dir = temp_dir();
        let dest = dir.join("c.txt");
        std::fs::write(&dest, "hello world").unwrap();
        // URL inalcançável: se a rede fosse usada, o teste falharia.
        let job = Job { url: "http://127.0.0.1:1/ok".into(), dest: dest.clone(), sha1: Some(SHA1_HELLO.into()), sha256: None, sha512: None, size: None };
        run("teste", vec![job], opts(0), |_| {}).await.unwrap();
    }

    #[tokio::test]
    async fn tenta_de_novo_depois_de_erro_do_servidor() {
        let base = spawn_server().await;
        let dir = temp_dir();
        let dest = dir.join("d.txt");
        let job = Job { url: format!("{base}/flaky"), dest: dest.clone(), sha1: None, sha256: None, sha512: None, size: Some(10) };
        run("teste", vec![job], opts(2), |_| {}).await.unwrap();
        assert_eq!(std::fs::read_to_string(&dest).unwrap(), "flaky body");
    }

    #[tokio::test]
    async fn muitos_arquivos_em_paralelo_com_progresso_completo() {
        let base = spawn_server().await;
        let dir = temp_dir();
        let jobs: Vec<Job> = (0..20)
            .map(|i| Job {
                url: format!("{base}/ok"),
                dest: dir.join(format!("f{i}.txt")),
                sha1: Some(SHA1_HELLO.into()),
                sha256: None, sha512: None,
                size: None,
            })
            .collect();
        let mut last = None;
        run("paralelo", jobs, opts(0), |p| last = Some(p)).await.unwrap();
        let last = last.unwrap();
        assert_eq!((last.done, last.total), (20, 20));
        assert!((0..20).all(|i| dir.join(format!("f{i}.txt")).exists()));
    }

    #[tokio::test]
    async fn destino_repetido_baixa_uma_vez_so() {
        let base = spawn_server().await;
        let dest = temp_dir().join("r.txt");
        let job = Job { url: format!("{base}/ok"), dest, sha1: Some(SHA1_HELLO.into()), sha256: None, sha512: None, size: None };
        let mut total = 0;
        run("repetido", vec![job.clone(), job], opts(0), |p| total = p.total).await.unwrap();
        assert_eq!(total, 1);
    }

    #[tokio::test]
    async fn erro_junta_quantidade_e_primeira_falha() {
        let base = spawn_server().await;
        let dir = temp_dir();
        let jobs = vec![
            Job { url: format!("{base}/nao-existe"), dest: dir.join("x"), sha1: None, sha256: None, sha512: None, size: None },
            Job { url: format!("{base}/nao-existe"), dest: dir.join("y"), sha1: None, sha256: None, sha512: None, size: None },
        ];
        let err = run("falhas", jobs, opts(0), |_| {}).await.unwrap_err();
        assert!(err.starts_with("2 arquivo(s) falharam em \"falhas\""), "{err}");
    }
}
