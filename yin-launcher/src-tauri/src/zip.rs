//! Leitura de ZIP/JAR em memória e extração de natives sem caminho para fora da pasta.
//!
//! Mesmo contrato do `zip.ts`: lê o diretório central, pula pastas e entradas com prefixos
//! excluídos (ex.: `META-INF/`), recusa caminhos absolutos e `..` que escapem do destino.

use flate2::read::DeflateDecoder;
use std::io::Read;
use std::path::{Path, PathBuf};

const EOCD_SIG: u32 = 0x0605_4b50;
const CEN_SIG: u32 = 0x0201_4b50;
const LOC_SIG: u32 = 0x0403_4b50;

#[derive(Debug, Clone, PartialEq)]
pub struct Entry {
    pub name: String,
    pub method: u16,
    pub compressed_size: usize,
    pub local_header_offset: usize,
}

fn bytes_at(buf: &[u8], off: usize, len: usize) -> Result<&[u8], String> {
    buf.get(off..off + len).ok_or_else(|| "Arquivo ZIP inválido: fim inesperado.".to_string())
}

fn u16_at(buf: &[u8], off: usize) -> Result<u16, String> {
    Ok(u16::from_le_bytes(bytes_at(buf, off, 2)?.try_into().unwrap()))
}

fn u32_at(buf: &[u8], off: usize) -> Result<u32, String> {
    Ok(u32::from_le_bytes(bytes_at(buf, off, 4)?.try_into().unwrap()))
}

/// Lê o diretório central de um ZIP/JAR.
pub fn read_central_directory(buf: &[u8]) -> Result<Vec<Entry>, String> {
    if buf.len() < 22 {
        return Err("Arquivo ZIP inválido: fim do diretório central não encontrado.".into());
    }
    // O fim do diretório fica no último trecho do arquivo (pode haver comentário de até 64 KiB).
    let lowest = buf.len().saturating_sub(22 + 0xffff);
    let eocd = (lowest..=buf.len() - 22)
        .rev()
        .find(|&i| u32_at(buf, i).ok() == Some(EOCD_SIG))
        .ok_or("Arquivo ZIP inválido: fim do diretório central não encontrado.")?;

    let count = u16_at(buf, eocd + 10)? as usize;
    let mut offset = u32_at(buf, eocd + 16)? as usize;
    let mut entries = Vec::with_capacity(count);
    for _ in 0..count {
        if u32_at(buf, offset)? != CEN_SIG {
            return Err("Arquivo ZIP inválido: entrada do diretório central corrompida.".into());
        }
        let method = u16_at(buf, offset + 10)?;
        let compressed_size = u32_at(buf, offset + 20)? as usize;
        let name_len = u16_at(buf, offset + 28)? as usize;
        let extra_len = u16_at(buf, offset + 30)? as usize;
        let comment_len = u16_at(buf, offset + 32)? as usize;
        let local_header_offset = u32_at(buf, offset + 42)? as usize;
        let name = String::from_utf8_lossy(bytes_at(buf, offset + 46, name_len)?).into_owned();
        entries.push(Entry { name, method, compressed_size, local_header_offset });
        offset += 46 + name_len + extra_len + comment_len;
    }
    Ok(entries)
}

/// Caminho de destino da entrada, sempre dentro de `dest_root`. Recusa absoluto e `..` que escape.
pub fn safe_target(dest_root: &Path, name: &str) -> Result<PathBuf, String> {
    let normalized = name.replace('\\', "/");
    let bytes = normalized.as_bytes();
    let drive = bytes.len() >= 2 && bytes[0].is_ascii_alphabetic() && bytes[1] == b':';
    if normalized.starts_with('/') || drive {
        return Err(format!("Caminho absoluto recusado no ZIP: {name}"));
    }
    let mut parts: Vec<&str> = Vec::new();
    for segment in normalized.split('/') {
        match segment {
            "" | "." => {}
            ".." => {
                if parts.pop().is_none() {
                    return Err(format!("Caminho fora da pasta de destino recusado no ZIP: {name}"));
                }
            }
            part => parts.push(part),
        }
    }
    let mut target = dest_root.to_path_buf();
    target.extend(parts);
    Ok(target)
}

fn read_entry(buf: &[u8], entry: &Entry) -> Result<Vec<u8>, String> {
    let loc = entry.local_header_offset;
    if u32_at(buf, loc)? != LOC_SIG {
        return Err(format!("Cabeçalho local inválido para {}", entry.name));
    }
    let name_len = u16_at(buf, loc + 26)? as usize;
    let extra_len = u16_at(buf, loc + 28)? as usize;
    let raw = bytes_at(buf, loc + 30 + name_len + extra_len, entry.compressed_size)?;
    match entry.method {
        0 => Ok(raw.to_vec()),
        8 => {
            let mut out = Vec::new();
            DeflateDecoder::new(raw).read_to_end(&mut out).map_err(|e| e.to_string())?;
            Ok(out)
        }
        m => Err(format!("Método de compressão não suportado ({m}) em {}", entry.name)),
    }
}

/// Extrai o JAR para `dest`, pulando diretórios e entradas que começam com um prefixo excluído.
/// Devolve quantos arquivos foram gravados.
pub fn extract_natives(jar: &Path, dest: &Path, exclude: &[&str]) -> Result<usize, String> {
    let buf = std::fs::read(jar).map_err(|e| e.to_string())?;
    let entries = read_central_directory(&buf)?;
    std::fs::create_dir_all(dest).map_err(|e| e.to_string())?;
    let mut written = 0;
    for entry in &entries {
        if entry.name.ends_with('/') || exclude.iter().any(|p| entry.name.starts_with(p)) {
            continue;
        }
        let target = safe_target(dest, &entry.name)?;
        let data = read_entry(&buf, entry)?;
        if let Some(parent) = target.parent() {
            std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
        }
        if let Err(e) = std::fs::write(&target, &data) {
            // Outra instância aberta segura a DLL; se o conteúdo é o mesmo, serve.
            if std::fs::read(&target).ok().as_ref() != Some(&data) {
                return Err(e.to_string());
            }
        }
        written += 1;
    }
    Ok(written)
}

#[cfg(test)]
mod tests {
    use super::*;
    use flate2::write::DeflateEncoder;
    use flate2::Compression;
    use std::io::Write;

    /// Monta um ZIP em memória: `(nome, conteúdo, método)` com método 0 (guardado) ou 8 (deflate).
    fn build_zip(files: &[(&str, &[u8], u16)]) -> Vec<u8> {
        let mut out = Vec::new();
        let mut central = Vec::new();
        for (name, data, method) in files {
            let body = if *method == 8 {
                let mut enc = DeflateEncoder::new(Vec::new(), Compression::default());
                enc.write_all(data).unwrap();
                enc.finish().unwrap()
            } else {
                data.to_vec()
            };
            let offset = out.len() as u32;
            out.extend(LOC_SIG.to_le_bytes());
            out.extend(20u16.to_le_bytes()); // versão
            out.extend(0u16.to_le_bytes()); // flags
            out.extend(method.to_le_bytes());
            out.extend([0u8; 4]); // hora e data
            out.extend([0u8; 4]); // crc
            out.extend((body.len() as u32).to_le_bytes());
            out.extend((data.len() as u32).to_le_bytes());
            out.extend((name.len() as u16).to_le_bytes());
            out.extend(0u16.to_le_bytes()); // extra
            out.extend(name.as_bytes());
            out.extend(&body);

            central.extend(CEN_SIG.to_le_bytes());
            central.extend(20u16.to_le_bytes());
            central.extend(20u16.to_le_bytes());
            central.extend(0u16.to_le_bytes());
            central.extend(method.to_le_bytes());
            central.extend([0u8; 4]);
            central.extend([0u8; 4]);
            central.extend((body.len() as u32).to_le_bytes());
            central.extend((data.len() as u32).to_le_bytes());
            central.extend((name.len() as u16).to_le_bytes());
            central.extend([0u8; 12]); // extra (2), comentário (2), disco (2), atributos (2 + 4)
            central.extend(offset.to_le_bytes());
            central.extend(name.as_bytes());
        }
        let cd_offset = out.len() as u32;
        let cd_size = central.len() as u32;
        out.extend(&central);
        out.extend(EOCD_SIG.to_le_bytes());
        out.extend([0u8; 4]);
        out.extend((files.len() as u16).to_le_bytes());
        out.extend((files.len() as u16).to_le_bytes());
        out.extend(cd_size.to_le_bytes());
        out.extend(cd_offset.to_le_bytes());
        out.extend(0u16.to_le_bytes());
        out
    }

    fn temp_dir() -> PathBuf {
        let dir = std::env::temp_dir().join(format!("yin-zip-{}", rand::random::<u64>()));
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[test]
    fn le_o_diretorio_central() {
        let zip = build_zip(&[("a.txt", b"oi", 0), ("pasta/b.txt", b"tchau", 8)]);
        let entries = read_central_directory(&zip).unwrap();
        assert_eq!(entries.len(), 2);
        assert_eq!(entries[1].name, "pasta/b.txt");
        assert_eq!(entries[1].method, 8);
    }

    #[test]
    fn extrai_pulando_meta_inf_e_aceita_deflate() {
        let dir = temp_dir();
        let jar = dir.join("natives.jar");
        let zip = build_zip(&[
            ("META-INF/MANIFEST.MF", b"x", 0),
            ("lwjgl.dll", b"conteudo", 8),
            ("sub/", b"", 0),
        ]);
        std::fs::write(&jar, zip).unwrap();
        let out = dir.join("natives");
        let written = extract_natives(&jar, &out, &["META-INF/"]).unwrap();
        assert_eq!(written, 1);
        assert_eq!(std::fs::read_to_string(out.join("lwjgl.dll")).unwrap(), "conteudo");
        assert!(!out.join("META-INF").exists());
    }

    #[test]
    fn recusa_caminho_que_sai_da_pasta() {
        let dir = temp_dir();
        let jar = dir.join("ruim.jar");
        std::fs::write(&jar, build_zip(&[("../fora.txt", b"x", 0)])).unwrap();
        let err = extract_natives(&jar, &dir.join("natives"), &[]).unwrap_err();
        assert!(err.contains("fora da pasta"), "{err}");
        assert!(!dir.join("fora.txt").exists());
    }

    #[test]
    fn recusa_caminho_absoluto_e_de_unidade() {
        let root = Path::new("destino");
        assert!(safe_target(root, "/etc/passwd").is_err());
        assert!(safe_target(root, "C:\\Windows\\x.dll").is_err());
        assert!(safe_target(root, "a/../b.txt").is_ok());
        assert_eq!(safe_target(root, "a/../b.txt").unwrap(), root.join("b.txt"));
    }

    #[test]
    fn zip_sem_fim_do_diretorio_e_recusado() {
        assert!(read_central_directory(&[0u8; 100]).is_err());
    }
}
