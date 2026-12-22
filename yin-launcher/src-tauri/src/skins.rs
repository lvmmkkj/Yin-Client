//! Skins: validação do PNG, armazenamento por conta offline, skin pública da Mojang para contas
//! originais e skin padrão (Steve ou Alex) guardada em cache. Porta de `skins.ts` e `mojangSkin.ts`.

use crate::config;
use base64::{engine::general_purpose::STANDARD, Engine as _};
use serde_json::{json, Value};
use std::path::PathBuf;
use std::time::Duration;

/// Tamanho máximo de um PNG de skin. As skins oficiais têm poucos KB.
pub const MAX_SKIN_BYTES: usize = 64 * 1024;
const PNG_SIGNATURE: [u8; 8] = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
const MOJANG_IMAGE_MAX: usize = 128 * 1024;

/// Valida o PNG: assinatura, 64x64 (ou 64x32), 8 bits por canal, RGB, paleta ou RGBA.
/// Devolve a mensagem de erro em português, ou None se estiver certo.
pub fn validate_png(data: &[u8]) -> Option<&'static str> {
    if data.len() < 33 || data.len() > MAX_SKIN_BYTES {
        return Some("A skin deve ser um PNG de até 64 KB.");
    }
    if data[..8] != PNG_SIGNATURE {
        return Some("O arquivo não é um PNG válido.");
    }
    // IHDR é sempre o primeiro bloco: largura em 16..20, altura em 20..24, bits em 24, cor em 25.
    if &data[12..16] != b"IHDR" {
        return Some("O PNG não tem cabeçalho IHDR válido.");
    }
    let width = u32::from_be_bytes([data[16], data[17], data[18], data[19]]);
    let height = u32::from_be_bytes([data[20], data[21], data[22], data[23]]);
    if width != 64 || (height != 64 && height != 32) {
        return Some("A skin deve ter 64x64 pixels (ou 64x32, formato antigo).");
    }
    if data[24] != 8 || ![2u8, 3, 6].contains(&data[25]) {
        return Some("A skin deve ser PNG de 8 bits por canal (RGB, paleta ou RGBA).");
    }
    None
}

/// Caminho do arquivo de skin de uma conta. O UUID é checado para não sair da pasta.
pub fn skin_path(data_dir: &std::path::Path, uuid: &str) -> Result<PathBuf, String> {
    if !is_uuid(uuid) {
        return Err("UUID de conta inválido.".into());
    }
    Ok(data_dir.join("skins").join(format!("{}.png", uuid.to_lowercase())))
}

fn is_uuid(text: &str) -> bool {
    let bytes = text.as_bytes();
    bytes.len() == 36
        && bytes.iter().enumerate().all(|(i, b)| match i {
            8 | 13 | 18 | 23 => *b == b'-',
            _ => b.is_ascii_hexdigit(),
        })
}

/// Grava em arquivo temporário e troca no fim: queda no meio não deixa skin corrompida.
pub fn write_skin(data_dir: &std::path::Path, uuid: &str, data: &[u8]) -> Result<(), String> {
    let file = skin_path(data_dir, uuid)?;
    std::fs::create_dir_all(file.parent().unwrap_or(data_dir)).map_err(|e| e.to_string())?;
    let temp = PathBuf::from(format!("{}.tmp", file.display()));
    std::fs::write(&temp, data).map_err(|e| e.to_string())?;
    std::fs::rename(&temp, &file).map_err(|e| e.to_string())
}

/// Skin da conta, ou None se ela não tiver.
pub fn read_skin(data_dir: &std::path::Path, uuid: &str) -> Result<Option<Vec<u8>>, String> {
    match std::fs::read(skin_path(data_dir, uuid)?) {
        Ok(data) => Ok(Some(data)),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(None),
        Err(e) => Err(e.to_string()),
    }
}

pub fn remove_skin(data_dir: &std::path::Path, uuid: &str) -> Result<(), String> {
    match std::fs::remove_file(skin_path(data_dir, uuid)?) {
        Ok(()) => Ok(()),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(()),
        Err(e) => Err(e.to_string()),
    }
}

pub fn data_url(png: &[u8]) -> String {
    format!("data:image/png;base64,{}", STANDARD.encode(png))
}

/// Skin pública de uma conta original, direto dos serviços da Mojang. None se não houver.
pub async fn fetch_mojang(uuid: &str) -> Option<Value> {
    let id: String = uuid.chars().filter(|c| *c != '-').collect::<String>().to_lowercase();
    if id.len() != 32 || !id.chars().all(|c| c.is_ascii_hexdigit()) {
        return None;
    }
    let client = crate::downloader::client();
    let profile = client
        .get(format!("https://sessionserver.mojang.com/session/minecraft/profile/{id}")).timeout(Duration::from_secs(8))
        .send()
        .await
        .ok()?;
    if !profile.status().is_success() || profile.status().as_u16() == 204 {
        return None;
    }
    let body: Value = profile.json().await.ok()?;
    let textures = body.get("properties")?.as_array()?.iter().find(|p| p.get("name").and_then(Value::as_str) == Some("textures"))?;
    let raw = STANDARD.decode(textures.get("value")?.as_str()?).ok()?;
    let decoded: Value = serde_json::from_slice(&raw).ok()?;
    let skin = decoded.get("textures")?.get("SKIN")?;
    let mut url = reqwest::Url::parse(skin.get("url")?.as_str()?).ok()?;
    if url.host_str() != Some("textures.minecraft.net") {
        return None;
    }
    url.set_scheme("https").ok()?;
    let image = client.get(url).timeout(Duration::from_secs(8)).send().await.ok()?;
    if !image.status().is_success() {
        return None;
    }
    let data = image.bytes().await.ok()?;
    if data.len() > MOJANG_IMAGE_MAX {
        return None;
    }
    let slim = skin.get("metadata").and_then(|m| m.get("model")).and_then(Value::as_str) == Some("slim");
    Some(json!({ "dataUrl": data_url(&data), "slim": slim }))
}

/// Perfis oficiais da Mojang com as skins padrão do jogo.
fn default_profile(name: &str) -> &'static str {
    match name {
        "alex" => "6ab4317889fd490597f60f67d9d76fd9",
        _ => "c06f89064c8a49119c29ea1dbd1aab82",
    }
}

/// Mesma regra do jogo para quem não tem skin: o UUID decide entre Steve e Alex.
pub fn default_skin_name(uuid: &str) -> &'static str {
    let id: String = uuid.chars().filter(|c| *c != '-').collect();
    if id.len() != 32 || !id.chars().all(|c| c.is_ascii_hexdigit()) {
        return "steve";
    }
    let hi = u64::from_str_radix(&id[..16], 16).unwrap_or(0);
    let lo = u64::from_str_radix(&id[16..], 16).unwrap_or(0);
    let mixed = (hi ^ lo) as u128;
    if ((mixed >> 32) ^ mixed) & 1 == 1 {
        "alex"
    } else {
        "steve"
    }
}

/// Skin padrão que a conta veria no jogo. Baixada da própria Mojang e guardada em cache.
pub async fn default_skin(uuid: &str) -> Option<Value> {
    let name = default_skin_name(uuid);
    let cache = config::data_dir().join("cache").join(format!("{name}.json"));
    if let Ok(raw) = std::fs::read(&cache) {
        if let Ok(value) = serde_json::from_slice::<Value>(&raw) {
            return Some(value);
        }
    }
    let skin = fetch_mojang(default_profile(name)).await?;
    if std::fs::create_dir_all(cache.parent()?).is_ok() {
        let _ = std::fs::write(&cache, skin.to_string());
    }
    Some(skin)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn png(width: u32, height: u32, bit_depth: u8, color: u8) -> Vec<u8> {
        let mut d = PNG_SIGNATURE.to_vec();
        d.extend_from_slice(&[0, 0, 0, 13]);
        d.extend_from_slice(b"IHDR");
        d.extend_from_slice(&width.to_be_bytes());
        d.extend_from_slice(&height.to_be_bytes());
        d.extend_from_slice(&[bit_depth, color, 0, 0, 0]);
        d.extend_from_slice(&[0; 4]);
        d
    }

    #[test]
    fn valida_dimensoes_e_formato() {
        assert_eq!(validate_png(&png(64, 64, 8, 6)), None);
        assert_eq!(validate_png(&png(64, 32, 8, 2)), None);
        assert!(validate_png(&png(128, 128, 8, 6)).is_some());
        assert!(validate_png(&png(64, 64, 16, 6)).is_some());
        assert!(validate_png(&png(64, 64, 8, 4)).is_some());
        let mut not_png = png(64, 64, 8, 6);
        not_png[0] = 0;
        assert!(validate_png(&not_png).is_some());
        assert!(validate_png(&[0u8; 10]).is_some());
    }

    #[test]
    fn uuid_fora_do_formato_nao_vira_caminho() {
        let dir = std::path::Path::new("/d");
        assert!(skin_path(dir, "../../etc/passwd").is_err());
        let p = skin_path(dir, "AABBCCDD-1122-3344-5566-778899AABBCC").unwrap();
        assert!(p.ends_with("aabbccdd-1122-3344-5566-778899aabbcc.png"));
    }

    #[test]
    fn steve_ou_alex_segue_o_uuid() {
        // Mesma conta do jogo: UUIDs conhecidos caem em um dos dois.
        assert!(matches!(default_skin_name("00000000-0000-0000-0000-000000000000"), "steve"));
        let alex = default_skin_name("00000000-0000-0000-0000-000000000001");
        assert_eq!(alex, "alex");
        assert_eq!(default_skin_name("lixo"), "steve");
    }

    #[test]
    fn grava_le_e_remove() {
        let dir = std::env::temp_dir().join(format!("yin-skins-{}", rand::random::<u64>()));
        let uuid = "aabbccdd-1122-3344-5566-778899aabbcc";
        assert_eq!(read_skin(&dir, uuid).unwrap(), None);
        write_skin(&dir, uuid, &png(64, 64, 8, 6)).unwrap();
        assert!(read_skin(&dir, uuid).unwrap().is_some());
        remove_skin(&dir, uuid).unwrap();
        assert_eq!(read_skin(&dir, uuid).unwrap(), None);
        std::fs::remove_dir_all(&dir).ok();
    }
}
