//! Novidades (commits do launcher) e versões publicadas do Yin Client, lidas do GitHub com cache
//! de 10 minutos. Porta de `loadNews` e `loadReleases`.

use serde_json::{json, Value};
use std::sync::Mutex;
use std::time::{Duration, Instant};

const NEWS_URL: &str = "https://api.github.com/repos/lvmmkkj/Yin-Client/commits?path=yin-launcher&per_page=15";
const RELEASES_URL: &str = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases?per_page=10";
const TTL: Duration = Duration::from_secs(10 * 60);

type Cache = Mutex<Option<(Instant, Value)>>;
static NEWS: Cache = Mutex::new(None);
static RELEASES: Cache = Mutex::new(None);

async fn fetch(url: &str) -> Result<Value, String> {
    let client = reqwest::Client::builder().timeout(Duration::from_secs(8)).build().map_err(|e| e.to_string())?;
    let res = client
        .get(url)
        .header("Accept", "application/vnd.github+json")
        .header("User-Agent", "YinLauncher")
        .send()
        .await
        .map_err(|e| e.to_string())?;
    if !res.status().is_success() {
        return Err(format!("GitHub respondeu {}.", res.status().as_u16()));
    }
    res.json().await.map_err(|e| e.to_string())
}

fn cached(cache: &Cache) -> Option<Value> {
    let guard = cache.lock().ok()?;
    match guard.as_ref() {
        Some((at, items)) if at.elapsed() < TTL => Some(items.clone()),
        _ => None,
    }
}

fn store(cache: &Cache, items: &Value) {
    if let Ok(mut guard) = cache.lock() {
        *guard = Some((Instant::now(), items.clone()));
    }
}

async fn load_news() -> Result<Value, String> {
    if let Some(items) = cached(&NEWS) {
        return Ok(items);
    }
    let commits = fetch(NEWS_URL).await?;
    let items: Vec<Value> = commits
        .as_array()
        .ok_or("Resposta inesperada do GitHub.")?
        .iter()
        .map(|c| {
            let sha = c.get("sha").and_then(Value::as_str).unwrap_or("");
            let message = c.pointer("/commit/message").and_then(Value::as_str).unwrap_or("");
            json!({
                "sha": sha.chars().take(7).collect::<String>(),
                "message": message.split('\n').next().unwrap_or(""),
                "date": c.pointer("/commit/committer/date").and_then(Value::as_str).unwrap_or(""),
            })
        })
        .collect();
    let value = Value::Array(items);
    store(&NEWS, &value);
    Ok(value)
}

async fn load_releases() -> Result<Value, String> {
    if let Some(items) = cached(&RELEASES) {
        return Ok(items);
    }
    let releases = fetch(RELEASES_URL).await?;
    let items: Vec<Value> = releases
        .as_array()
        .ok_or("Resposta inesperada do GitHub.")?
        .iter()
        .map(|r| {
            let tag = r.get("tag_name").and_then(Value::as_str).unwrap_or("");
            let name = r.get("name").and_then(Value::as_str).filter(|s| !s.is_empty()).unwrap_or(tag);
            json!({
                "version": tag.strip_prefix('v').unwrap_or(tag),
                "title": name,
                "body": r.get("body").and_then(Value::as_str).unwrap_or(""),
                "date": r.get("published_at").and_then(Value::as_str).unwrap_or(""),
            })
        })
        .collect();
    let value = Value::Array(items);
    store(&RELEASES, &value);
    Ok(value)
}

/// Resposta do método: `{ items }`, ou `{ items: [], error }` se o GitHub não responder.
pub async fn news() -> Value {
    match load_news().await {
        Ok(items) => json!({ "items": items }),
        Err(error) => json!({ "items": [], "error": if error.is_empty() { "Não foi possível carregar as novidades.".to_string() } else { error } }),
    }
}

pub async fn releases() -> Value {
    match load_releases().await {
        Ok(items) => json!({ "items": items }),
        Err(error) => json!({ "items": [], "error": if error.is_empty() { "Não foi possível carregar as versões.".to_string() } else { error } }),
    }
}
