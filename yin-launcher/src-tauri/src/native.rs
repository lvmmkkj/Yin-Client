//! Métodos do `rpc` que já rodam no Rust. Os demais continuam no núcleo TypeScript.
//!
//! Para portar um método: implemente aqui, adicione o nome em `handle` e apague a versão
//! do `src/host/main.ts` quando não houver mais chamadas a ela.

use crate::config;
use serde_json::{to_value, Value};

/// Responde ao método se ele já foi portado; `None` manda o pedido para o núcleo Node.
pub fn handle(method: &str, params: &Value) -> Option<Result<Value, String>> {
    let result = match method {
        "get_settings" => config::read_settings().and_then(|s| to_value(s).map_err(|e| e.to_string())),
        "save_settings" => {
            let raw = params.get("settings").cloned().unwrap_or(Value::Object(Default::default()));
            config::save_settings(&raw).and_then(|s| to_value(s).map_err(|e| e.to_string()))
        }
        "reset_settings" => config::reset_settings().and_then(|s| to_value(s).map_err(|e| e.to_string())),
        _ => return None,
    };
    Some(result)
}
