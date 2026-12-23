//! Armazenamento das contas: offline (`accounts.json`) e Microsoft (`accounts-microsoft.json`).
//!
//! O formato é o das versões anteriores do launcher. Os tokens Microsoft ficam cifrados no
//! campo `secret`.

use crate::auth;
use crate::config::{data_dir, read_json, write_json};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::sync::{Mutex, MutexGuard, OnceLock};

/// Conta offline: só o nick e o UUID derivado dele.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct OfflineAccount {
    pub kind: String,
    pub username: String,
    pub uuid: String,
}

/// Conta Microsoft com os tokens em memória (nunca vão para a interface).
#[derive(Debug, Clone, PartialEq)]
pub struct MicrosoftAccount {
    pub username: String,
    pub uuid: String,
    pub owns_game: bool,
    pub expires_at: i64,
    pub access_token: String,
    pub refresh_token: String,
}

/// Registro em disco: dados públicos e os tokens cifrados em `secret`.
#[derive(Debug, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredMsAccount {
    kind: String,
    username: String,
    uuid: String,
    owns_game: bool,
    expires_at: i64,
    secret: String,
}

fn offline_file() -> std::path::PathBuf {
    data_dir().join("accounts.json")
}

fn microsoft_file() -> std::path::PathBuf {
    data_dir().join("accounts-microsoft.json")
}

/// Trava as leituras-modificações-gravações, uma de cada vez.
fn lock() -> MutexGuard<'static, ()> {
    static LOCK: OnceLock<Mutex<()>> = OnceLock::new();
    LOCK.get_or_init(|| Mutex::new(())).lock().unwrap_or_else(|e| e.into_inner())
}

pub fn read_offline() -> Result<Vec<OfflineAccount>, String> {
    match read_json(&offline_file())? {
        Some(value) => serde_json::from_value(value).map_err(|e| e.to_string()),
        None => Ok(Vec::new()),
    }
}

fn write_offline(list: &[OfflineAccount]) -> Result<(), String> {
    write_json(&offline_file(), &list)
}

/// Lê só os dados públicos das contas Microsoft (sem decifrar nada).
fn read_microsoft_records() -> Result<Vec<Value>, String> {
    match read_json(&microsoft_file())? {
        Some(Value::Array(items)) => Ok(items),
        Some(_) => Err("accounts-microsoft.json não é uma lista.".into()),
        None => Ok(Vec::new()),
    }
}

/// Dados públicos de cada conta Microsoft, para a lista de contas.
pub fn list_microsoft_meta() -> Result<Vec<Value>, String> {
    let mut out = Vec::new();
    for r in read_microsoft_records()? {
        out.push(json!({
            "kind": "microsoft",
            "username": r.get("username").and_then(Value::as_str).unwrap_or(""),
            "uuid": r.get("uuid").and_then(Value::as_str).unwrap_or(""),
            "ownsGame": r.get("ownsGame").and_then(Value::as_bool) != Some(false),
        }));
    }
    Ok(out)
}

/// Lista de contas na ordem do launcher: Microsoft primeiro, depois offline.
pub fn list_all() -> Result<Vec<Value>, String> {
    let mut out = list_microsoft_meta()?;
    for a in read_offline()? {
        out.push(json!({ "kind": "offline", "username": a.username, "uuid": a.uuid, "ownsGame": true }));
    }
    Ok(out)
}

/// Lê as contas Microsoft com os tokens decifrados. Registros antigos com token em texto são aceitos.
pub fn read_microsoft() -> Result<Vec<MicrosoftAccount>, String> {
    let mut accounts = Vec::new();
    for r in read_microsoft_records()? {
        if let Some(secret) = r.get("secret").and_then(Value::as_str) {
            // Segredo de outro PC ou usuário: pula só esta conta, que pede login de novo.
            let Ok(plain) = auth::unprotect_secret(secret) else { continue };
            let Ok(tokens) = serde_json::from_str::<Value>(&plain) else { continue };
            accounts.push(MicrosoftAccount {
                username: text_field(&r, "username"),
                uuid: text_field(&r, "uuid"),
                owns_game: r.get("ownsGame").and_then(Value::as_bool) != Some(false),
                expires_at: r.get("expiresAt").and_then(Value::as_i64).unwrap_or(0),
                access_token: text_field(&tokens, "accessToken"),
                refresh_token: text_field(&tokens, "refreshToken"),
            });
        } else if let Some(access) = r.get("accessToken").and_then(Value::as_str) {
            accounts.push(MicrosoftAccount {
                username: text_field(&r, "username"),
                uuid: text_field(&r, "uuid"),
                owns_game: r.get("ownsGame").and_then(Value::as_bool) != Some(false),
                expires_at: r.get("expiresAt").and_then(Value::as_i64).unwrap_or(0),
                access_token: access.to_string(),
                refresh_token: text_field(&r, "refreshToken"),
            });
        }
    }
    Ok(accounts)
}

fn text_field(v: &Value, key: &str) -> String {
    v.get(key).and_then(Value::as_str).unwrap_or("").to_string()
}

/// Cifra os tokens de uma conta no formato gravado.
fn record(a: &MicrosoftAccount) -> Result<Value, String> {
    let plain = json!({ "accessToken": a.access_token, "refreshToken": a.refresh_token }).to_string();
    serde_json::to_value(StoredMsAccount {
        kind: "microsoft".into(),
        username: a.username.clone(),
        uuid: a.uuid.clone(),
        owns_game: a.owns_game,
        expires_at: a.expires_at,
        secret: auth::protect_secret(&plain)?,
    })
    .map_err(|e| e.to_string())
}

/// Grava ou troca uma conta Microsoft (pelo UUID), com a fila de gravação travada. As outras ficam
/// como estão no arquivo, mesmo as que este computador não consegue decifrar.
pub fn upsert_microsoft(account: MicrosoftAccount) -> Result<(), String> {
    let _guard = lock();
    let mut records = read_microsoft_records()?;
    let new = record(&account)?;
    match records.iter().position(|r| r.get("uuid").and_then(Value::as_str) == Some(account.uuid.as_str())) {
        Some(i) => records[i] = new,
        None => records.push(new),
    }
    write_json(&microsoft_file(), &records)
}

/// Remove a conta (offline ou Microsoft) pelo uuid.
pub fn remove(uuid: &str) -> Result<(), String> {
    let _guard = lock();
    let mut offline = read_offline()?;
    offline.retain(|a| a.uuid != uuid);
    write_offline(&offline)?;
    // Sem decifrar: um token ilegível não pode impedir a remoção da conta.
    let mut records = read_microsoft_records()?;
    let before = records.len();
    records.retain(|r| r.get("uuid").and_then(Value::as_str) != Some(uuid));
    if records.len() != before {
        write_json(&microsoft_file(), &records)?;
    }
    Ok(())
}

/// Troca o nick de uma conta offline. O UUID muda junto, porque é derivado do nick.
pub fn rename_offline(uuid: &str, username: &str) -> Result<OfflineAccount, String> {
    if let Some(error) = auth::validate_offline_username(username) {
        return Err(error.to_string());
    }
    let renamed = OfflineAccount { kind: "offline".into(), username: username.to_string(), uuid: auth::offline_uuid(username) };
    let _guard = lock();
    let mut list = read_offline()?;
    let index = list.iter().position(|a| a.uuid == uuid).ok_or("Conta offline não encontrada.")?;
    if list.iter().enumerate().any(|(i, a)| i != index && a.uuid == renamed.uuid) {
        return Err("Já existe uma conta offline com esse nick.".into());
    }
    list[index] = renamed.clone();
    write_offline(&list)?;
    Ok(renamed)
}

/// Adiciona uma conta offline já validada. Recusa nick repetido (mesmo UUID).
pub fn add_offline(username: &str) -> Result<OfflineAccount, String> {
    if let Some(error) = auth::validate_offline_username(username) {
        return Err(error.to_string());
    }
    let account = OfflineAccount {
        kind: "offline".into(),
        username: username.to_string(),
        uuid: auth::offline_uuid(username),
    };
    let _guard = lock();
    let mut list = read_offline()?;
    if list.iter().any(|a| a.uuid == account.uuid) {
        return Err("Essa conta offline já existe.".into());
    }
    list.push(account.clone());
    write_offline(&list)?;
    Ok(account)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn conta_offline_tem_uuid_derivado_do_nick() {
        // Valida o nick e o UUID sem tocar no disco: mesma regra de add_offline.
        assert!(auth::validate_offline_username("Notch").is_none());
        assert_eq!(auth::offline_uuid("Notch"), "b50ad385-829d-3141-a216-7e7d7539ba7f");
    }

    #[test]
    fn nick_invalido_nao_vira_conta() {
        assert_eq!(add_offline("x y").unwrap_err(), "O nome deve ter de 3 a 16 caracteres: letras, números ou _.");
    }
}
