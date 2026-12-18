//! Perfil do Fabric Loader pela API oficial (meta.fabricmc.net). O perfil herda da versão
//! vanilla (`inheritsFrom`). Fica salvo em versions/<id>/<id>.json, então só usa rede na primeira vez.
//! Porta de `fabric.ts`.

use crate::versions::VersionJson;
use crate::yin::encode_uri_component;
use std::path::Path;

pub const FABRIC_META_URL: &str = "https://meta.fabricmc.net/v2";

pub async fn load_profile(data_dir: &Path, minecraft_version: &str, loader_version: &str) -> Result<VersionJson, String> {
    let id = format!("fabric-loader-{loader_version}-{minecraft_version}");
    let file = data_dir.join("versions").join(&id).join(format!("{id}.json"));
    if let Ok(raw) = std::fs::read(&file) {
        return serde_json::from_slice(&raw).map_err(|e| format!("Perfil do Fabric salvo está inválido: {e}"));
    }
    let url = format!(
        "{FABRIC_META_URL}/versions/loader/{}/{}/profile/json",
        encode_uri_component(minecraft_version),
        encode_uri_component(loader_version)
    );
    let client = reqwest::Client::builder().timeout(std::time::Duration::from_secs(30)).build().map_err(|e| e.to_string())?;
    let res = client
        .get(&url)
        .header("User-Agent", "YinLauncher/0.1.0")
        .header("Accept", "application/json")
        .send()
        .await
        .map_err(|e| format!("Não foi possível baixar o perfil do Fabric: {e}"))?;
    if !res.status().is_success() {
        return Err(format!("Perfil do Fabric respondeu {}.", res.status()));
    }
    let text = res.text().await.map_err(|e| e.to_string())?;
    let json: VersionJson = serde_json::from_str(&text).map_err(|e| format!("Perfil do Fabric inválido: {e}"))?;
    if let Some(dir) = file.parent() {
        std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    }
    std::fs::write(&file, text).map_err(|e| e.to_string())?;
    Ok(json)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn perfil_salvo_nao_precisa_de_rede() {
        let root = std::env::temp_dir().join(format!("yin-fabric-{}", rand::random::<u64>()));
        let id = "fabric-loader-0.20.1-1.20.1";
        let dir = root.join("versions").join(id);
        std::fs::create_dir_all(&dir).unwrap();
        std::fs::write(
            dir.join(format!("{id}.json")),
            r#"{"id":"fabric-loader-0.20.1-1.20.1","inheritsFrom":"1.20.1","mainClass":"net.fabricmc.Loader","libraries":[]}"#,
        )
        .unwrap();
        let rt = tokio::runtime::Builder::new_current_thread().enable_all().build().unwrap();
        let json = rt.block_on(load_profile(&root, "1.20.1", "0.20.1")).unwrap();
        assert_eq!(json.inherits_from.as_deref(), Some("1.20.1"));
        std::fs::remove_dir_all(&root).ok();
    }
}
