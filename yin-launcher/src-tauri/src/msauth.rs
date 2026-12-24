//! Login Microsoft → Xbox Live → XSTS → Minecraft Services, pela página de login (PKCE)
//! ou pelo código de dispositivo. Mesmo fluxo e mesmas mensagens das versões anteriores.
//!
//! client_id do app "Yin Client" registrado no Azure (contas Microsoft pessoais).

use crate::accounts::MicrosoftAccount;
use base64::{engine::general_purpose::URL_SAFE_NO_PAD, Engine as _};
use rand::RngCore;
use reqwest::{Client, Url};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::collections::HashMap;
use std::sync::OnceLock;
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;

pub const DEFAULT_CLIENT_ID: &str = "eeb3097a-6c5e-4437-9e3f-bb8499c51ac8";
const LOGIN: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0";
const SCOPE: &str = "XboxLive.signin offline_access";
const XBL_AUTH: &str = "https://user.auth.xboxlive.com/user/authenticate";
const XSTS_AUTH: &str = "https://xsts.auth.xboxlive.com/xsts/authorize";
const MC_LOGIN: &str = "https://api.minecraftservices.com/authentication/login_with_xbox";
const MC_PROFILE: &str = "https://api.minecraftservices.com/minecraft/profile";
const MC_ENTITLEMENTS: &str = "https://api.minecraftservices.com/entitlements/mcstore";
const LOGIN_TIMEOUT: Duration = Duration::from_secs(600);

/// Erro do fluxo, com o código do launcher e a mensagem em português para a interface.
#[derive(Debug, Clone)]
pub struct AuthError {
    /// Código interno (ex.: NO_XBOX_ACCOUNT). Só a mensagem chega à interface.
    #[allow(dead_code)]
    pub code: &'static str,
    pub message: String,
}

fn message_for(code: &str) -> &'static str {
    match code {
        "NO_XBOX_ACCOUNT" => "Esta conta Microsoft não tem perfil Xbox. Crie um em xbox.com e tente de novo.",
        "REGION_BLOCKED" => "O Xbox Live não está disponível na sua região.",
        "ADULT_VERIFICATION" => "A conta precisa de verificação de idade no Xbox antes de jogar.",
        "CHILD_ACCOUNT" => "Conta infantil: um responsável precisa aprovar o acesso no Xbox.",
        "NOT_OWNED" => "Esta conta Microsoft não possui o Minecraft Java Edition.",
        "TOKEN_EXPIRED" => "A sessão expirou. Entre com a conta Microsoft novamente.",
        "NETWORK" => "Não foi possível falar com os servidores da Microsoft. Verifique a conexão.",
        _ => "Erro desconhecido durante o login Microsoft.",
    }
}

fn err(code: &'static str) -> AuthError {
    AuthError { code, message: message_for(code).into() }
}

fn err_msg(code: &'static str, message: &str) -> AuthError {
    AuthError { code, message: message.into() }
}

/// XErr do XSTS → código do launcher.
fn xerr_code(xerr: &str) -> Option<&'static str> {
    match xerr {
        "2148916233" => Some("NO_XBOX_ACCOUNT"),
        "2148916235" => Some("REGION_BLOCKED"),
        "2148916236" | "2148916237" => Some("ADULT_VERIFICATION"),
        "2148916238" => Some("CHILD_ACCOUNT"),
        _ => None,
    }
}

/// Lê o número depois de `"XErr":` no corpo de erro do XSTS.
fn parse_xerr(body: &str) -> Option<String> {
    let at = body.find("\"XErr\"")? + "\"XErr\"".len();
    let rest = body[at..].trim_start().strip_prefix(':')?.trim_start();
    let digits: String = rest.chars().take_while(|c| c.is_ascii_digit()).collect();
    (!digits.is_empty()).then_some(digits)
}

fn now_ms() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_millis() as i64).unwrap_or(0)
}

fn http() -> &'static Client {
    static CLIENT: OnceLock<Client> = OnceLock::new();
    CLIENT.get_or_init(|| {
        Client::builder()
            .timeout(Duration::from_secs(30))
            .build()
            .unwrap_or_else(|_| Client::new())
    })
}

/// "0123abcd..." (32 hex) → formato com hífens.
pub fn format_uuid(raw: &str) -> String {
    let hex = raw.replace('-', "").to_lowercase();
    if hex.len() != 32 {
        return hex;
    }
    format!("{}-{}-{}-{}-{}", &hex[0..8], &hex[8..12], &hex[12..16], &hex[16..20], &hex[20..32])
}

fn random_b64(len: usize) -> String {
    let mut bytes = vec![0u8; len];
    rand::thread_rng().fill_bytes(&mut bytes);
    URL_SAFE_NO_PAD.encode(bytes)
}

#[derive(Debug, Clone)]
pub struct DeviceCodePrompt {
    pub user_code: String,
    pub verification_uri: String,
    pub device_code: String,
    pub interval_sec: u64,
    pub expires_at_ms: i64,
}

#[derive(Debug, Clone)]
pub struct MsTokens {
    pub access_token: String,
    pub refresh_token: String,
}

fn tokens_from(v: &Value) -> Option<MsTokens> {
    Some(MsTokens {
        access_token: v.get("access_token")?.as_str()?.to_string(),
        refresh_token: v.get("refresh_token")?.as_str()?.to_string(),
    })
}

/// Passo 1: pede o código de dispositivo ao usuário.
pub async fn start_device_code() -> Result<DeviceCodePrompt, AuthError> {
    let res = http()
        .post(format!("{LOGIN}/devicecode"))
        .form(&[("client_id", DEFAULT_CLIENT_ID), ("scope", SCOPE)])
        .send()
        .await
        .map_err(|_| err("NETWORK"))?;
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    let text = |k: &str| data.get(k).and_then(Value::as_str).map(str::to_string).ok_or(err("UNKNOWN"));
    Ok(DeviceCodePrompt {
        user_code: text("user_code")?,
        verification_uri: text("verification_uri")?,
        device_code: text("device_code")?,
        interval_sec: data.get("interval").and_then(Value::as_u64).unwrap_or(5),
        expires_at_ms: now_ms() + data.get("expires_in").and_then(Value::as_i64).unwrap_or(900) * 1000,
    })
}

/// Passo 2: espera o usuário confirmar o código e recebe os tokens Microsoft.
pub async fn poll_device_token(prompt: &DeviceCodePrompt) -> Result<MsTokens, AuthError> {
    let mut interval = prompt.interval_sec;
    while now_ms() < prompt.expires_at_ms {
        tokio::time::sleep(Duration::from_secs(interval)).await;
        let res = http()
            .post(format!("{LOGIN}/token"))
            .form(&[
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("client_id", DEFAULT_CLIENT_ID),
                ("device_code", prompt.device_code.as_str()),
            ])
            .send()
            .await
            .map_err(|_| err("NETWORK"))?;
        let ok = res.status().is_success();
        let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
        if ok {
            if let Some(tokens) = tokens_from(&data) {
                return Ok(tokens);
            }
        }
        match data.get("error").and_then(Value::as_str) {
            Some("authorization_pending") => continue,
            Some("slow_down") => {
                interval += 5;
                continue;
            }
            _ => return Err(err("UNKNOWN")),
        }
    }
    Err(err("TOKEN_EXPIRED"))
}

/// Login pela página da Microsoft: o launcher ouve em `http://localhost` numa porta livre.
pub struct BrowserLogin {
    /// Página de login da Microsoft, para abrir em uma janela.
    pub url: String,
    /// Tarefa que espera o redirecionamento e troca o código pelos tokens.
    pub task: tokio::task::JoinHandle<Result<MsTokens, AuthError>>,
}

fn reply_page(text: &str) -> String {
    format!(
        "<!doctype html><meta charset=\"utf-8\"><title>Yin Launcher</title><body style=\"margin:0;height:100vh;display:grid;place-items:center;background:#0b0b10;color:#f5f5f8;font:16px system-ui\">{text}"
    )
}

pub async fn start_browser_login() -> Result<BrowserLogin, AuthError> {
    let verifier = random_b64(32);
    let state = random_b64(16);
    let listener = TcpListener::bind("127.0.0.1:0").await.map_err(|_| err("UNKNOWN"))?;
    let port = listener.local_addr().map_err(|_| err("UNKNOWN"))?.port();
    let redirect = format!("http://localhost:{port}");
    let challenge = URL_SAFE_NO_PAD.encode(Sha256::digest(verifier.as_bytes()));
    let url = Url::parse_with_params(
        &format!("{LOGIN}/authorize"),
        &[
            ("client_id", DEFAULT_CLIENT_ID),
            ("response_type", "code"),
            ("redirect_uri", redirect.as_str()),
            ("scope", SCOPE),
            ("state", state.as_str()),
            ("code_challenge", challenge.as_str()),
            ("code_challenge_method", "S256"),
            ("prompt", "select_account"),
        ],
    )
    .map_err(|_| err("UNKNOWN"))?;

    let task = tokio::spawn(async move {
        let code = match tokio::time::timeout(LOGIN_TIMEOUT, wait_for_redirect(listener, &state)).await {
            Ok(result) => result?,
            Err(_) => return Err(err_msg("TOKEN_EXPIRED", "O tempo para entrar acabou. Tente de novo.")),
        };
        exchange_code(&code, &verifier, &redirect).await
    });
    Ok(BrowserLogin { url: url.to_string(), task })
}

/// Espera o pedido com o `state` certo; qualquer outro pedido recebe 404 e é ignorado.
async fn wait_for_redirect(listener: TcpListener, state: &str) -> Result<String, AuthError> {
    loop {
        let (mut stream, _) = listener.accept().await.map_err(|_| err("UNKNOWN"))?;
        let mut buf = vec![0u8; 8192];
        let n = match stream.read(&mut buf).await {
            Ok(n) => n,
            Err(_) => continue,
        };
        let head = String::from_utf8_lossy(&buf[..n]).to_string();
        let path = head.lines().next().unwrap_or("").split_whitespace().nth(1).unwrap_or("/").to_string();
        let query: HashMap<String, String> = Url::parse(&format!("http://localhost{path}"))
            .map(|u| u.query_pairs().into_owned().collect())
            .unwrap_or_default();
        if query.get("state").map(String::as_str) != Some(state) {
            let _ = stream.write_all(b"HTTP/1.1 404 Not Found\r\nConnection: close\r\nContent-Length: 0\r\n\r\n").await;
            continue;
        }
        let code = query.get("code").cloned();
        let body = reply_page(if code.is_some() { "Pronto! Volte ao launcher." } else { "Login cancelado." });
        let response = format!(
            "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\nContent-Length: {}\r\n\r\n{}",
            body.len(),
            body
        );
        let _ = stream.write_all(response.as_bytes()).await;
        let _ = stream.shutdown().await;
        return code.ok_or_else(|| err_msg("UNKNOWN", "O login foi cancelado."));
    }
}

async fn exchange_code(code: &str, verifier: &str, redirect: &str) -> Result<MsTokens, AuthError> {
    let res = http()
        .post(format!("{LOGIN}/token"))
        .form(&[
            ("grant_type", "authorization_code"),
            ("client_id", DEFAULT_CLIENT_ID),
            ("code", code),
            ("code_verifier", verifier),
            ("redirect_uri", redirect),
            ("scope", SCOPE),
        ])
        .send()
        .await
        .map_err(|_| err("NETWORK"))?;
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    tokens_from(&data).ok_or_else(|| err("UNKNOWN"))
}

/// Passos 3 a 7: Xbox → XSTS → Minecraft → perfil → posse do jogo.
/// Renova a conta se o token vence em menos de 5 minutos. Devolve a conta renovada (ou a mesma).
pub async fn refresh_if_needed(account: MicrosoftAccount) -> Result<MicrosoftAccount, AuthError> {
    if account.expires_at - now_ms() > 5 * 60 * 1000 {
        return Ok(account);
    }
    let res = http()
        .post(format!("{LOGIN}/token"))
        .form(&[
            ("grant_type", "refresh_token"),
            ("client_id", DEFAULT_CLIENT_ID),
            ("refresh_token", account.refresh_token.as_str()),
            ("scope", SCOPE),
        ])
        .send()
        .await
        .map_err(|_| err("NETWORK"))?;
    if !res.status().is_success() {
        return Err(err("TOKEN_EXPIRED"));
    }
    let value: Value = res.json().await.map_err(|_| err("NETWORK"))?;
    let tokens = tokens_from(&value).ok_or_else(|| err("TOKEN_EXPIRED"))?;
    complete_minecraft_login(&tokens.access_token, &tokens.refresh_token).await
}

pub async fn complete_minecraft_login(access_token: &str, refresh_token: &str) -> Result<MicrosoftAccount, AuthError> {
    let xbl = xbox_authenticate(access_token).await?;
    let (xsts_token, uhs) = xsts_authorize(&xbl).await?;

    let res = http()
        .post(MC_LOGIN)
        .json(&json!({ "identityToken": format!("XBL3.0 x={uhs};{xsts_token}") }))
        .send()
        .await
        .map_err(|_| err("UNKNOWN"))?;
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    let mc: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    let mc_token = mc.get("access_token").and_then(Value::as_str).ok_or_else(|| err("UNKNOWN"))?.to_string();
    let expires_in = mc.get("expires_in").and_then(Value::as_i64).unwrap_or(0);

    let owns_game = check_ownership(MC_ENTITLEMENTS, &mc_token).await?;
    let (uuid, username) = fetch_profile(&mc_token).await?;
    Ok(MicrosoftAccount {
        username,
        uuid,
        owns_game,
        expires_at: now_ms() + expires_in * 1000,
        access_token: mc_token,
        refresh_token: refresh_token.to_string(),
    })
}

async fn xbox_authenticate(ms_access: &str) -> Result<String, AuthError> {
    let res = http()
        .post(XBL_AUTH)
        .header("x-xbl-contract-version", "1")
        .json(&json!({
            "Properties": { "AuthMethod": "RPS", "SiteName": "user.auth.xboxlive.com", "RpsTicket": format!("d={ms_access}") },
            "RelyingParty": "http://auth.xboxlive.com",
            "TokenType": "JWT",
        }))
        .send()
        .await
        .map_err(|_| err("UNKNOWN"))?;
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    data.get("Token").and_then(Value::as_str).map(str::to_string).ok_or_else(|| err("UNKNOWN"))
}

/// Devolve (token, uhs). Erro do XSTS vira o motivo específico (XErr) quando for conhecido.
async fn xsts_authorize(xbl_token: &str) -> Result<(String, String), AuthError> {
    let res = http()
        .post(XSTS_AUTH)
        .json(&json!({
            "Properties": { "SandboxId": "RETAIL", "UserTokens": [xbl_token] },
            "RelyingParty": "rp://api.minecraftservices.com/",
            "TokenType": "JWT",
        }))
        .send()
        .await
        .map_err(|_| err("UNKNOWN"))?;
    if !res.status().is_success() {
        let body = res.text().await.unwrap_or_default();
        let code = parse_xerr(&body).as_deref().and_then(xerr_code).unwrap_or("UNKNOWN");
        return Err(err(code));
    }
    let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    let token = data.get("Token").and_then(Value::as_str).ok_or_else(|| err("UNKNOWN"))?.to_string();
    let uhs = data
        .pointer("/DisplayClaims/xui/0/uhs")
        .and_then(Value::as_str)
        .ok_or_else(|| err("UNKNOWN"))?
        .to_string();
    Ok((token, uhs))
}

/// Falha de rede ou resposta estranha conta como "não possui o jogo".
/// Falha de rede é erro, não "sem o jogo": o falso ficaria gravado até o token vencer.
async fn check_ownership(url: &str, mc_token: &str) -> Result<bool, AuthError> {
    let res = http().get(url).bearer_auth(mc_token).send().await.map_err(|_| err("NETWORK"))?;
    if !res.status().is_success() {
        return Err(err("NETWORK"));
    }
    let data: Value = res.json().await.map_err(|_| err("NETWORK"))?;
    Ok(data.get("items")
        .and_then(Value::as_array)
        .map(|items| {
            items.iter().any(|item| {
                matches!(item.get("name").and_then(Value::as_str), Some("product_minecraft" | "game_minecraft"))
            })
        })
        .unwrap_or(false))
}

/// As capas da Mojang da conta, com a textura já embutida para a tela desenhar.
pub async fn list_capes(mc_token: &str) -> Result<Vec<Value>, AuthError> {
    let res = http().get(MC_PROFILE).bearer_auth(mc_token).send().await.map_err(|_| err("NETWORK"))?;
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    let mut capes = Vec::new();
    for cape in data.get("capes").and_then(Value::as_array).into_iter().flatten() {
        let Some(id) = cape.get("id").and_then(Value::as_str) else { continue };
        let url = cape.get("url").and_then(Value::as_str).unwrap_or_default().replacen("http://", "https://", 1);
        let mut image = None;
        if url.starts_with("https://textures.minecraft.net/") {
            if let Ok(found) = http().get(&url).send().await {
                image = found.bytes().await.ok().map(|b| crate::skins::data_url(&b));
            }
        }
        capes.push(serde_json::json!({
            "id": id,
            "name": cape.get("alias").and_then(Value::as_str).unwrap_or("Capa"),
            "active": cape.get("state").and_then(Value::as_str) == Some("ACTIVE"),
            "url": image,
        }));
    }
    Ok(capes)
}

/// Veste uma capa da conta, ou tira a atual com `None`.
pub async fn set_cape(mc_token: &str, id: Option<&str>) -> Result<(), AuthError> {
    let address = format!("{MC_PROFILE}/capes/active");
    let request = match id {
        Some(id) => http().put(address).json(&serde_json::json!({ "capeId": id })),
        None => http().delete(address),
    };
    let res = request.bearer_auth(mc_token).send().await.map_err(|_| err("NETWORK"))?;
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    Ok(())
}

async fn fetch_profile(mc_token: &str) -> Result<(String, String), AuthError> {
    let res = http().get(MC_PROFILE).bearer_auth(mc_token).send().await.map_err(|_| err("NETWORK"))?;
    if res.status().as_u16() == 404 {
        return Err(err("NOT_OWNED"));
    }
    if !res.status().is_success() {
        return Err(err("UNKNOWN"));
    }
    let data: Value = res.json().await.map_err(|_| err("UNKNOWN"))?;
    let id = data.get("id").and_then(Value::as_str).ok_or_else(|| err("UNKNOWN"))?;
    let name = data.get("name").and_then(Value::as_str).ok_or_else(|| err("UNKNOWN"))?;
    Ok((format_uuid(id), name.to_string()))
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Servidor local que responde uma única vez com o que o teste mandar.
    async fn answering(status: &'static str, body: &'static str) -> String {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let url = format!("http://{}", listener.local_addr().unwrap());
        tokio::spawn(async move {
            let (mut stream, _) = listener.accept().await.unwrap();
            let _ = stream.read(&mut [0u8; 4096]).await;
            let reply = format!("HTTP/1.1 {status}\r\nConnection: close\r\nContent-Length: {}\r\n\r\n{body}", body.len());
            let _ = stream.write_all(reply.as_bytes()).await;
            let _ = stream.shutdown().await;
        });
        url
    }

    #[tokio::test]
    async fn falha_de_rede_na_posse_nao_vira_conta_sem_o_jogo() {
        for (status, body) in [("500 Internal Server Error", ""), ("200 OK", "<html>portal do wifi</html>")] {
            let url = answering(status, body).await;
            assert_eq!(check_ownership(&url, "t").await.unwrap_err().code, "NETWORK", "{status}");
        }
        assert_eq!(check_ownership("http://127.0.0.1:1", "t").await.unwrap_err().code, "NETWORK");
        let url = answering("200 OK", r#"{"items":[{"name":"game_minecraft"}]}"#).await;
        assert!(check_ownership(&url, "t").await.unwrap());
        let url = answering("200 OK", r#"{"items":[]}"#).await;
        assert!(!check_ownership(&url, "t").await.unwrap());
    }

    #[test]
    fn uuid_com_hifens_a_partir_do_id_da_api() {
        assert_eq!(format_uuid("0123ABCD0123ABCD0123ABCD0123ABCD"), "0123abcd-0123-abcd-0123-abcd0123abcd");
    }

    #[test]
    fn xerr_do_xsts_vira_motivo_conhecido() {
        let body = r#"{"Identity":"0","XErr":2148916233,"Message":"","Redirect":"https://x"}"#;
        let code = parse_xerr(body).as_deref().and_then(xerr_code);
        assert_eq!(code, Some("NO_XBOX_ACCOUNT"));
        assert_eq!(message_for("NO_XBOX_ACCOUNT"), "Esta conta Microsoft não tem perfil Xbox. Crie um em xbox.com e tente de novo.");
    }

    #[test]
    fn xerr_desconhecido_cai_em_erro_geral() {
        let code = parse_xerr(r#"{"XErr": 999}"#).as_deref().and_then(xerr_code).unwrap_or("UNKNOWN");
        assert_eq!(code, "UNKNOWN");
        assert_eq!(parse_xerr("sem nada"), None);
    }

    #[test]
    fn xerr_de_adulto_e_conta_infantil() {
        assert_eq!(xerr_code("2148916237"), Some("ADULT_VERIFICATION"));
        assert_eq!(xerr_code("2148916238"), Some("CHILD_ACCOUNT"));
        assert_eq!(xerr_code("2148916235"), Some("REGION_BLOCKED"));
    }

    #[test]
    fn pkce_gera_desafio_base64url_sem_padding() {
        let challenge = URL_SAFE_NO_PAD.encode(Sha256::digest(b"abc"));
        assert_eq!(challenge.len(), 43);
        assert!(!challenge.contains('='));
    }

    #[tokio::test]
    async fn token_valido_nao_renova() {
        let account = MicrosoftAccount {
            username: "Steve".into(),
            uuid: "u".into(),
            owns_game: true,
            expires_at: now_ms() + 60 * 60 * 1000,
            access_token: "a".into(),
            refresh_token: "r".into(),
        };
        let same = refresh_if_needed(account.clone()).await.unwrap();
        assert_eq!(same, account);
    }
}
