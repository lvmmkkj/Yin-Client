//! Contas offline e proteção de segredos (tokens) em repouso.
//!
//! O formato dos segredos é o mesmo do núcleo TypeScript: `dpapi:<base64>` no Windows
//! (DPAPI, usuário atual) e `plain:<base64>` fora dele, para que contas já salvas
//! continuem abrindo.

use base64::{engine::general_purpose::STANDARD, Engine as _};

const NICK_MIN: usize = 3;
const NICK_MAX: usize = 16;

/// Valida um nick offline pelas regras do Minecraft (3 a 16 caracteres: letras, números e `_`).
/// Devolve a mensagem de erro em português, ou `None` se o nick é válido.
pub fn validate_offline_username(name: &str) -> Option<&'static str> {
    let ok_len = (NICK_MIN..=NICK_MAX).contains(&name.len());
    let ok_chars = name.chars().all(|c| c.is_ascii_alphanumeric() || c == '_');
    if ok_len && ok_chars {
        None
    } else {
        Some("O nome deve ter de 3 a 16 caracteres: letras, números ou _.")
    }
}

/// UUID offline determinístico: MD5 de `OfflinePlayer:<nick>`, com versão 3 e variante RFC 4122.
pub fn offline_uuid(name: &str) -> String {
    let mut bytes = md5::compute(format!("OfflinePlayer:{name}")).0;
    bytes[6] = (bytes[6] & 0x0f) | 0x30;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    let hex: String = bytes.iter().map(|b| format!("{b:02x}")).collect();
    format!("{}-{}-{}-{}-{}", &hex[0..8], &hex[8..12], &hex[12..16], &hex[16..20], &hex[20..32])
}

/// Cifra um texto. No Windows usa DPAPI (escopo do usuário atual); fora dele, só codifica.
pub fn protect_secret(plain: &str) -> Result<String, String> {
    #[cfg(windows)]
    {
        let cipher = dpapi::protect(plain.as_bytes())?;
        Ok(format!("dpapi:{}", STANDARD.encode(cipher)))
    }
    #[cfg(not(windows))]
    {
        Ok(format!("plain:{}", STANDARD.encode(plain.as_bytes())))
    }
}

/// Reverte `protect_secret`. Falha se o segredo foi cifrado por outro usuário ou máquina.
pub fn unprotect_secret(value: &str) -> Result<String, String> {
    if let Some(body) = value.strip_prefix("plain:") {
        return decode_utf8(&STANDARD.decode(body).map_err(|e| e.to_string())?);
    }
    if let Some(body) = value.strip_prefix("dpapi:") {
        #[cfg(windows)]
        {
            let cipher = STANDARD.decode(body).map_err(|e| e.to_string())?;
            return decode_utf8(&dpapi::unprotect(&cipher)?);
        }
        #[cfg(not(windows))]
        {
            let _ = body;
            return Err("Este segredo foi protegido pelo Windows e não pode ser lido nesta plataforma.".into());
        }
    }
    Err("Formato de segredo desconhecido.".into())
}

fn decode_utf8(bytes: &[u8]) -> Result<String, String> {
    String::from_utf8(bytes.to_vec()).map_err(|e| e.to_string())
}

#[cfg(windows)]
mod dpapi {
    use windows::Win32::Foundation::{LocalFree, HLOCAL};
    use windows::Win32::Security::Cryptography::{
        CryptProtectData, CryptUnprotectData, CRYPT_INTEGER_BLOB,
    };
    use windows::core::PCWSTR;

    /// Copia o resultado para memória do Rust e libera o buffer que o Windows alocou.
    unsafe fn take_blob(blob: CRYPT_INTEGER_BLOB) -> Vec<u8> {
        let out = std::slice::from_raw_parts(blob.pbData, blob.cbData as usize).to_vec();
        let _ = LocalFree(HLOCAL(blob.pbData as *mut std::ffi::c_void));
        out
    }

    pub fn protect(data: &[u8]) -> Result<Vec<u8>, String> {
        let input = CRYPT_INTEGER_BLOB { cbData: data.len() as u32, pbData: data.as_ptr() as *mut u8 };
        let mut output = CRYPT_INTEGER_BLOB::default();
        unsafe {
            CryptProtectData(&input, PCWSTR::null(), None, None, None, 0, &mut output)
                .map_err(|e| format!("Falha ao proteger os dados: {e}"))?;
            Ok(take_blob(output))
        }
    }

    pub fn unprotect(data: &[u8]) -> Result<Vec<u8>, String> {
        let input = CRYPT_INTEGER_BLOB { cbData: data.len() as u32, pbData: data.as_ptr() as *mut u8 };
        let mut output = CRYPT_INTEGER_BLOB::default();
        unsafe {
            CryptUnprotectData(&input, None, None, None, None, 0, &mut output)
                .map_err(|e| format!("Falha ao abrir os dados protegidos: {e}"))?;
            Ok(take_blob(output))
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn uuid_offline_bate_com_o_valor_conhecido() {
        assert_eq!(offline_uuid("Notch"), "b50ad385-829d-3141-a216-7e7d7539ba7f");
    }

    #[test]
    fn uuid_offline_tem_versao_3_e_variante_rfc() {
        let uuid = offline_uuid("Steve");
        let parts: Vec<&str> = uuid.split('-').collect();
        assert_eq!(parts.len(), 5);
        assert!(parts[2].starts_with('3'));
        assert!(matches!(parts[3].chars().next(), Some('8' | '9' | 'a' | 'b')));
    }

    #[test]
    fn validacao_do_nick_offline() {
        assert!(validate_offline_username("ab").is_some());
        assert!(validate_offline_username("Steve_01").is_none());
        assert!(validate_offline_username("nome-com-hifen").is_some());
        assert!(validate_offline_username(&"a".repeat(17)).is_some());
        assert!(validate_offline_username("x y").is_some());
    }

    #[test]
    fn segredo_plain_faz_ida_e_volta() {
        let texto = r#"{"accessToken":"abc","refreshToken":"ção"}"#;
        #[cfg(not(windows))]
        {
            let cifrado = protect_secret(texto).unwrap();
            assert!(cifrado.starts_with("plain:"));
            assert_eq!(unprotect_secret(&cifrado).unwrap(), texto);
        }
        #[cfg(windows)]
        {
            let cifrado = protect_secret(texto).unwrap();
            assert!(cifrado.starts_with("dpapi:"));
            assert_eq!(unprotect_secret(&cifrado).unwrap(), texto);
        }
    }

    #[test]
    fn formato_desconhecido_e_recusado() {
        assert!(unprotect_secret("abc").is_err());
    }
}
