//! Regras de SO, arquitetura e recursos do manifesto do Minecraft (formato Mojang).
//!
//! A regra padrão é "disallow": uma regra `allow` libera e `disallow` bloqueia, na ordem em
//! que aparecem. Sem regras, o item vale sempre.

use serde::Deserialize;
use std::collections::HashMap;

#[derive(Debug, Clone, Deserialize)]
pub struct Rule {
    pub action: String,
    #[serde(default)]
    pub os: Option<OsRule>,
    #[serde(default)]
    pub features: Option<HashMap<String, bool>>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct OsRule {
    pub name: Option<String>,
    pub arch: Option<String>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct Context {
    pub os_name: &'static str,
    pub arch: &'static str,
    pub features: HashMap<String, bool>,
}

/// Contexto do sistema em que o launcher roda.
pub fn current_context() -> Context {
    let os_name = if cfg!(windows) {
        "windows"
    } else if cfg!(target_os = "macos") {
        "osx"
    } else {
        "linux"
    };
    let arch = if cfg!(target_arch = "x86_64") {
        "x64"
    } else if cfg!(target_arch = "aarch64") {
        "arm64"
    } else {
        "x86"
    };
    Context { os_name, arch, features: HashMap::new() }
}

/// Avalia as regras na ordem. A última que bate decide; sem regras, vale.
pub fn evaluate(rules: Option<&[Rule]>, ctx: &Context) -> bool {
    let Some(rules) = rules.filter(|r| !r.is_empty()) else {
        return true;
    };
    let mut allowed = false;
    for rule in rules {
        if matches(rule, ctx) {
            allowed = rule.action == "allow";
        }
    }
    allowed
}

fn matches(rule: &Rule, ctx: &Context) -> bool {
    if let Some(os) = &rule.os {
        if os.name.as_deref().is_some_and(|name| name != ctx.os_name) {
            return false;
        }
        if os.arch.as_deref().is_some_and(|arch| arch != ctx.arch) {
            return false;
        }
    }
    if let Some(features) = &rule.features {
        for (feature, wanted) in features {
            let has = ctx.features.get(feature).copied() == Some(true);
            if has != *wanted {
                return false;
            }
        }
    }
    true
}

#[cfg(test)]
mod tests {
    use super::*;

    fn rules(json: &str) -> Vec<Rule> {
        serde_json::from_str(json).unwrap()
    }

    fn ctx(os: &'static str) -> Context {
        Context { os_name: os, arch: "x64", features: HashMap::new() }
    }

    #[test]
    fn sem_regras_vale_sempre() {
        assert!(evaluate(None, &ctx("linux")));
        assert!(evaluate(Some(&[]), &ctx("linux")));
    }

    #[test]
    fn allow_so_para_windows() {
        let r = rules(r#"[{"action":"allow","os":{"name":"windows"}}]"#);
        assert!(evaluate(Some(&r), &ctx("windows")));
        assert!(!evaluate(Some(&r), &ctx("linux")));
    }

    #[test]
    fn ultima_regra_que_bate_decide() {
        let r = rules(r#"[{"action":"allow"},{"action":"disallow","os":{"name":"osx"}}]"#);
        assert!(evaluate(Some(&r), &ctx("windows")));
        assert!(!evaluate(Some(&r), &ctx("osx")));
    }

    #[test]
    fn regra_de_recurso_so_vale_quando_o_recurso_existe() {
        let r = rules(r#"[{"action":"allow","features":{"is_demo_user":true}}]"#);
        assert!(!evaluate(Some(&r), &ctx("windows")));
        let mut with = ctx("windows");
        with.features.insert("is_demo_user".into(), true);
        assert!(evaluate(Some(&r), &with));
    }

    #[test]
    fn arquitetura_diferente_bloqueia() {
        let r = rules(r#"[{"action":"allow","os":{"arch":"arm64"}}]"#);
        assert!(!evaluate(Some(&r), &ctx("windows")));
    }

    #[test]
    fn contexto_atual_tem_nome_de_sistema_conhecido() {
        let c = current_context();
        assert!(["windows", "osx", "linux"].contains(&c.os_name));
        assert!(["x86", "x64", "arm64"].contains(&c.arch));
    }
}
