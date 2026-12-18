//! Instâncias em abertura ou em execução. O launch ainda roda no núcleo Node, que avisa cada
//! início (`started`) e cada fim (`exited`) pelo canal de eventos. O Rust mantém o mesmo registro
//! para recusar remoção com o jogo aberto, sem depender do Node.

use serde_json::Value;
use std::collections::BTreeSet;
use std::sync::{Mutex, MutexGuard, OnceLock};

#[derive(Default)]
pub struct Runs {
    inner: Mutex<State>,
}

#[derive(Default)]
struct State {
    starting: BTreeSet<String>,
    running: BTreeSet<String>,
}

impl Runs {
    fn lock(&self) -> MutexGuard<'_, State> {
        self.inner.lock().unwrap_or_else(|e| e.into_inner())
    }

    /// Marca o início de um `play`. Recusa se a instância já está aberta ou abrindo.
    pub fn begin_start(&self, id: &str) -> Result<(), String> {
        let mut s = self.lock();
        if s.running.contains(id) {
            return Err("Esta instância já está aberta. Feche o Minecraft dela antes de jogar de novo.".into());
        }
        if s.starting.contains(id) {
            return Err("Esta instância já está abrindo. Aguarde a janela do jogo.".into());
        }
        s.starting.insert(id.to_string());
        Ok(())
    }

    /// Fim do pedido `play`, com ou sem sucesso. Se o jogo abriu, o evento `started` já a moveu.
    pub fn end_start(&self, id: &str) {
        self.lock().starting.remove(id);
    }

    /// Aplica um evento do núcleo: `started` marca como aberta, `exited` libera.
    pub fn apply_event(&self, event: &str, data: &Value) {
        let Some(id) = data.get("instanceId").and_then(Value::as_str) else {
            return;
        };
        let mut s = self.lock();
        match event {
            "started" => {
                s.starting.remove(id);
                s.running.insert(id.to_string());
            }
            "exited" => {
                s.running.remove(id);
            }
            _ => {}
        }
    }

    pub fn is_busy(&self, id: &str) -> bool {
        let s = self.lock();
        s.running.contains(id) || s.starting.contains(id)
    }

    /// Ids em execução e em abertura (mesma ordem do núcleo antigo: abertas primeiro).
    pub fn active(&self) -> Vec<String> {
        let s = self.lock();
        s.running.iter().chain(s.starting.iter()).cloned().collect()
    }

    /// Esquece tudo, usado quando o núcleo Node termina: nenhum jogo pode continuar marcado.
    pub fn clear(&self) {
        let mut s = self.lock();
        s.starting.clear();
        s.running.clear();
    }
}

pub fn global() -> &'static Runs {
    static RUNS: OnceLock<Runs> = OnceLock::new();
    RUNS.get_or_init(Runs::default)
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn fluxo_de_abertura_e_fim() {
        let r = Runs::default();
        r.begin_start("a").unwrap();
        assert!(r.is_busy("a"));
        r.apply_event("started", &json!({"instanceId": "a"}));
        assert_eq!(r.active(), vec!["a".to_string()]);
        r.apply_event("exited", &json!({"instanceId": "a", "code": 0}));
        assert!(!r.is_busy("a"));
    }

    #[test]
    fn recusa_jogar_de_novo_enquanto_abre_ou_esta_aberta() {
        let r = Runs::default();
        r.begin_start("a").unwrap();
        assert!(r.begin_start("a").unwrap_err().contains("já está abrindo"));
        r.apply_event("started", &json!({"instanceId": "a"}));
        assert!(r.begin_start("a").unwrap_err().contains("já está aberta"));
    }

    #[test]
    fn falha_no_inicio_libera_a_instancia() {
        let r = Runs::default();
        r.begin_start("a").unwrap();
        r.end_start("a");
        assert!(!r.is_busy("a"));
        r.begin_start("a").unwrap();
    }

    #[test]
    fn eventos_sem_id_ou_desconhecidos_sao_ignorados() {
        let r = Runs::default();
        r.apply_event("started", &json!({}));
        r.apply_event("log", &json!({"instanceId": "a"}));
        assert!(r.active().is_empty());
    }

    #[test]
    fn clear_esquece_tudo() {
        let r = Runs::default();
        r.begin_start("a").unwrap();
        r.apply_event("started", &json!({"instanceId": "a"}));
        r.clear();
        assert!(!r.is_busy("a"));
    }
}
