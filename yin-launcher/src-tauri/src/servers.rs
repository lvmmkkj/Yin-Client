//! Servidores favoritos (`servers.json`) e a consulta de status que a lista do jogo mostra.

use crate::config::{data_dir, read_json, write_json};
use serde_json::{json, Value};
use std::sync::{Mutex, MutexGuard, OnceLock};
use std::time::Duration;
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpStream;

const MAX_REPLY: usize = 512 * 1024;
const MAX_FAVICON: usize = 200 * 1024;

fn lock() -> MutexGuard<'static, ()> {
    static LOCK: OnceLock<Mutex<()>> = OnceLock::new();
    LOCK.get_or_init(Default::default).lock().unwrap_or_else(|e| e.into_inner())
}

fn file() -> std::path::PathBuf {
    data_dir().join("servers.json")
}

pub fn list() -> Result<Vec<Value>, String> {
    match read_json(&file())? {
        Some(Value::Array(items)) => Ok(items),
        Some(_) => Err("servers.json não é uma lista.".into()),
        None => Ok(Vec::new()),
    }
}

fn change<T>(edit: impl FnOnce(&mut Vec<Value>) -> Result<T, String>) -> Result<T, String> {
    let _guard = lock();
    let mut items = list()?;
    let out = edit(&mut items)?;
    write_json(&file(), &items)?;
    Ok(out)
}

fn has_id(server: &Value, id: &str) -> bool {
    server["id"].as_str() == Some(id)
}

/// "host" ou "host:porta" (25565 por padrão): domínio ou IPv4.
pub fn parse_address(input: &str) -> Result<(String, u16), String> {
    let text = input.trim();
    let (host, port) = text.rsplit_once(':').unwrap_or((text, ""));
    let label_ok = |l: &str| {
        !l.is_empty() && l.len() <= 63 && !l.starts_with('-') && !l.ends_with('-') && l.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-')
    };
    if host.len() > 253 || !host.split('.').all(label_ok) {
        return Err("Endereço inválido. Use um domínio ou IP, como jogar.exemplo.com ou 192.168.0.10.".into());
    }
    if port.is_empty() {
        return Ok((host.to_string(), 25565));
    }
    match port.parse::<u16>() {
        Ok(port) if port > 0 => Ok((host.to_string(), port)),
        _ => Err("A porta precisa ser um número entre 1 e 65535.".into()),
    }
}

pub fn add(name: &str, address: &str) -> Result<Value, String> {
    let (host, port) = parse_address(address)?;
    let millis = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_millis()).unwrap_or(0);
    let server = json!({ "id": format!("{millis:x}"), "name": name, "host": host, "port": port });
    change(|items| {
        items.push(server.clone());
        Ok(server.clone())
    })
}

pub fn remove(id: &str) -> Result<(), String> {
    change(|items| {
        items.retain(|s| !has_id(s, id));
        Ok(())
    })
}

/// Endereço de um servidor salvo, contando a entrada para a lista dos mais jogados.
pub fn enter(id: &str, now_ms: i64) -> Result<(String, i64), String> {
    change(|items| {
        let entry = items.iter_mut().find(|s| has_id(s, id)).ok_or("Servidor não encontrado.")?;
        entry["playCount"] = json!(entry["playCount"].as_i64().unwrap_or(0) + 1);
        entry["lastPlayedAt"] = json!(now_ms);
        Ok((entry["host"].as_str().unwrap_or("").to_string(), entry["port"].as_i64().unwrap_or(25565)))
    })
}

/// Ícone e jogadores. O ícone fica guardado para quando o servidor estiver fora do ar.
pub async fn status(id: &str) -> Result<Value, String> {
    let server = list()?.into_iter().find(|s| has_id(s, id)).ok_or("Servidor não encontrado.")?;
    let host = server["host"].as_str().unwrap_or("").to_string();
    let port = server["port"].as_u64().unwrap_or(25565) as u16;
    let reply = tokio::time::timeout(Duration::from_secs(5), ping(host, port)).await.ok().flatten();
    let icon = reply.as_ref().and_then(|r| r.favicon.clone());
    if let Some(icon) = icon.as_ref().filter(|i| server["favicon"].as_str() != Some(i.as_str())) {
        change(|items| {
            if let Some(stored) = items.iter_mut().find(|s| has_id(s, id)) {
                stored["favicon"] = json!(icon);
            }
            Ok(())
        })?;
    }
    Ok(json!({
        "reachable": reply.is_some(),
        "favicon": icon.map(Value::from).unwrap_or_else(|| server["favicon"].clone()),
        "online": reply.as_ref().map_or(0, |r| r.online),
        "max": reply.as_ref().map_or(0, |r| r.max),
    }))
}

struct Reply {
    favicon: Option<String>,
    online: u64,
    max: u64,
}

fn var_int(mut value: u32, out: &mut Vec<u8>) {
    loop {
        let byte = (value & 0x7f) as u8;
        value >>= 7;
        out.push(if value == 0 { byte } else { byte | 0x80 });
        if value == 0 {
            break;
        }
    }
}

/// Valor e posição seguinte; `None` se ainda não chegou inteiro (ou é inválido).
fn read_var_int(data: &[u8], at: usize) -> Option<(usize, usize)> {
    let mut value = 0u32;
    for i in 0..5 {
        let byte = *data.get(at + i)?;
        value |= u32::from(byte & 0x7f) << (7 * i);
        if byte & 0x80 == 0 {
            return Some((value as usize, at + i + 1));
        }
    }
    None
}

fn packet(body: Vec<u8>) -> Vec<u8> {
    let mut out = Vec::new();
    var_int(body.len() as u32, &mut out);
    out.extend(body);
    out
}

fn parse_status(text: &[u8]) -> Option<Reply> {
    let status: Value = serde_json::from_slice(text).ok()?;
    let favicon = status["favicon"].as_str().map(|i| i.replace('\n', "")).filter(|i| {
        i.len() <= MAX_FAVICON
            && i.strip_prefix("data:image/png;base64,")
                .is_some_and(|b| !b.is_empty() && b.bytes().all(|c| c.is_ascii_alphanumeric() || b"+/=".contains(&c)))
    });
    Some(Reply { favicon, online: status["players"]["online"].as_u64().unwrap_or(0), max: status["players"]["max"].as_u64().unwrap_or(0) })
}

async fn ping(mut host: String, mut port: u16) -> Option<Reply> {
    // Muitos servidores publicam o endereço real em um registro SRV.
    if port == 25565 {
        let name = format!("_minecraft._tcp.{host}");
        if let Ok(Some(target)) = tokio::task::spawn_blocking(move || resolve_srv(&name)).await {
            (host, port) = target;
        }
    }
    let mut socket = TcpStream::connect((host.as_str(), port)).await.ok()?;
    // Aperto de mão pedindo o estado (próximo passo 1), seguido do pedido em si.
    let mut hello = vec![0];
    var_int(47, &mut hello);
    var_int(host.len() as u32, &mut hello);
    hello.extend(host.as_bytes());
    hello.extend(port.to_be_bytes());
    hello.push(1);
    let mut out = packet(hello);
    out.extend(packet(vec![0]));
    socket.write_all(&out).await.ok()?;

    let mut data = Vec::new();
    let mut chunk = [0u8; 8192];
    loop {
        let n = socket.read(&mut chunk).await.ok()?;
        if n == 0 || data.len() + n > MAX_REPLY {
            return None;
        }
        data.extend_from_slice(&chunk[..n]);
        let Some((length, start)) = read_var_int(&data, 0) else { continue };
        if data.len() < start + length {
            continue;
        }
        let (_, after_id) = read_var_int(&data, start)?;
        let (size, text) = read_var_int(&data, after_id)?;
        return parse_status(data.get(text..text + size)?);
    }
}

#[cfg(windows)]
fn resolve_srv(name: &str) -> Option<(String, u16)> {
    use windows::core::PCSTR;
    use windows::Win32::NetworkManagement::Dns::{DnsFree, DnsFreeRecordList, DnsQuery_UTF8, DNS_QUERY_STANDARD, DNS_RECORDA, DNS_TYPE_SRV};
    let query = std::ffi::CString::new(name).ok()?;
    let mut records: *mut DNS_RECORDA = std::ptr::null_mut();
    // SAFETY: a lista devolvida só é lida aqui e é liberada com DnsFree antes de sair.
    unsafe {
        let status = DnsQuery_UTF8(PCSTR(query.as_ptr().cast()), DNS_TYPE_SRV, DNS_QUERY_STANDARD, None, &mut records, None);
        let mut found = None;
        let mut next = records;
        while status.0 == 0 && found.is_none() && !next.is_null() {
            let record = &*next;
            if record.wType == DNS_TYPE_SRV.0 {
                let srv = record.Data.SRV;
                found = PCSTR(srv.pNameTarget.0.cast()).to_string().ok().map(|host| (host, srv.wPort));
            }
            next = record.pNext;
        }
        if !records.is_null() {
            DnsFree(Some(records.cast()), DnsFreeRecordList);
        }
        found
    }
}

#[cfg(not(windows))]
fn resolve_srv(name: &str) -> Option<(String, u16)> {
    let resolver = hickory_resolver::Resolver::from_system_conf().ok()?;
    let records = resolver.srv_lookup(name).ok()?;
    let srv = records.iter().next()?;
    Some((srv.target().to_utf8().trim_end_matches('.').to_string(), srv.port()))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn le_enderecos() {
        assert_eq!(parse_address(" mc.exemplo.com ").unwrap(), ("mc.exemplo.com".into(), 25565));
        assert_eq!(parse_address("10.0.0.2:25570").unwrap(), ("10.0.0.2".into(), 25570));
        for bad in ["", "-a.com", "a b", "a.com:0", "a.com:70000", "a.com:x", "a..com"] {
            assert!(parse_address(bad).is_err(), "{bad}");
        }
    }

    /// Servidor falso local: confere o aperto de mão e a leitura da resposta em partes.
    #[tokio::test]
    async fn consulta_um_servidor() {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let port = listener.local_addr().unwrap().port();
        tokio::spawn(async move {
            let (mut socket, _) = listener.accept().await.unwrap();
            let mut buf = [0u8; 256];
            let _ = socket.read(&mut buf).await.unwrap();
            let text = r#"{"players":{"online":7,"max":20},"favicon":"data:image/png;base64,AAAA"}"#;
            let mut body = vec![0];
            var_int(text.len() as u32, &mut body);
            body.extend(text.as_bytes());
            let reply = packet(body);
            socket.write_all(&reply[..5]).await.unwrap();
            tokio::time::sleep(Duration::from_millis(30)).await;
            socket.write_all(&reply[5..]).await.unwrap();
        });
        let reply = ping("127.0.0.1".into(), port).await.unwrap();
        assert_eq!((reply.online, reply.max), (7, 20));
        assert_eq!(reply.favicon.as_deref(), Some("data:image/png;base64,AAAA"));
    }
}
