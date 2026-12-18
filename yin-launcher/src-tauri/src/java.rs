//! Java: versão exigida pela versão do Minecraft, detecção dos runtimes instalados e escolha.
//! Porta de `java.ts`. O download do Temurin continua no Node por enquanto.

use std::path::PathBuf;
use std::process::Command;

#[derive(Debug, Clone, PartialEq)]
pub struct Runtime {
    pub path: PathBuf,
    pub major: u32,
}

#[cfg(windows)]
const EXE: &str = "java.exe";
#[cfg(not(windows))]
const EXE: &str = "java";

/// Java recomendado por faixa de versão (usado quando o JSON não traz `javaVersion`).
pub fn required_major(minecraft_version: &str) -> u32 {
    let v = minecraft_version.trim();
    if let Some(snap) = snapshot_year(v) {
        return match snap {
            y if y >= 26 => 25,
            y if y >= 24 => 21,
            y if y >= 22 => 17,
            y if y >= 20 => 16,
            _ => 8,
        };
    }
    let parts: Vec<u32> = v.split('.').map(|p| p.parse().unwrap_or(0)).collect();
    let (major, minor, patch) = (parts.first().copied().unwrap_or(0), parts.get(1).copied().unwrap_or(0), parts.get(2).copied().unwrap_or(0));
    if major >= 26 {
        25
    } else if minor >= 21 || (minor == 20 && patch >= 5) {
        21
    } else if minor >= 18 {
        17
    } else if minor == 17 {
        16
    } else {
        8
    }
}

/// Ano de um snapshot no formato `24w14a` (o número antes do `w`).
fn snapshot_year(v: &str) -> Option<u32> {
    let (year, rest) = v.split_once('w')?;
    if year.len() != 2 || !year.chars().all(|c| c.is_ascii_digit()) {
        return None;
    }
    let letters = rest.get(..2)?;
    let tail = rest.get(2..)?;
    if !letters.chars().all(|c| c.is_ascii_digit()) || tail.len() != 1 || !tail.chars().all(|c| c.is_ascii_lowercase()) {
        return None;
    }
    year.parse().ok()
}

/// Versão maior a partir da saída de `java -version` (1.8.0_402 → 8, 17.0.2 → 17).
pub fn parse_major(output: &str) -> Option<u32> {
    let start = output.find("version \"")? + "version \"".len();
    let rest = &output[start..];
    let end = rest.find('"')?;
    let version = &rest[..end];
    let mut parts = version.split(['.', '_', '-', '+']);
    let first: u32 = parts.next()?.parse().ok()?;
    if first == 1 {
        parts.next()?.parse().ok()
    } else {
        Some(first)
    }
}

/// Escolhe o runtime. A versão exata sempre vence. Acima do Java 17, uma mais nova também serve.
/// Versões antigas (Java 8) exigem a exata.
pub fn pick(runtimes: &[Runtime], required: u32) -> Option<Runtime> {
    if let Some(exact) = runtimes.iter().find(|r| r.major == required) {
        return Some(exact.clone());
    }
    if required < 17 {
        return None;
    }
    runtimes.iter().filter(|r| r.major > required).min_by_key(|r| r.major).cloned()
}

/// Caminhos candidatos: JAVA_HOME, PATH e as pastas padrão de instalação (Windows, macOS e Linux).
pub fn candidate_paths() -> Vec<PathBuf> {
    let mut found: Vec<PathBuf> = Vec::new();
    let mut add = |p: PathBuf| {
        if p.is_file() && !found.contains(&p) {
            found.push(p);
        }
    };
    if let Ok(home) = std::env::var("JAVA_HOME") {
        add(PathBuf::from(home).join("bin").join(EXE));
    }
    if let Ok(path) = std::env::var("PATH") {
        for dir in std::env::split_paths(&path) {
            add(dir.join(EXE));
        }
    }
    let roots: Vec<PathBuf> = if cfg!(windows) {
        let pf = std::env::var("ProgramFiles").unwrap_or_else(|_| "C:\\Program Files".into());
        ["Java", "Eclipse Adoptium", "Microsoft"].iter().map(|d| PathBuf::from(&pf).join(d)).collect()
    } else if cfg!(target_os = "macos") {
        vec![PathBuf::from("/Library/Java/JavaVirtualMachines")]
    } else {
        vec![PathBuf::from("/usr/lib/jvm")]
    };
    for root in roots {
        let Ok(entries) = std::fs::read_dir(&root) else {
            continue;
        };
        for entry in entries.flatten() {
            let dir = entry.path();
            add(dir.join("bin").join(EXE));
            add(dir.join("Contents").join("Home").join("bin").join(EXE));
        }
    }
    found
}

/// Roda `java -version` em um caminho e lê a versão maior. Falha vira `None`.
fn probe(path: &PathBuf) -> Option<Runtime> {
    let mut cmd = Command::new(path);
    cmd.arg("-version");
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        cmd.creation_flags(0x0800_0000); // CREATE_NO_WINDOW
    }
    let out = cmd.output().ok()?;
    let text = format!("{}\n{}", String::from_utf8_lossy(&out.stdout), String::from_utf8_lossy(&out.stderr));
    parse_major(&text).map(|major| Runtime { path: path.clone(), major })
}

/// Detecta os runtimes instalados, sem repetir o mesmo binário, ordenados pela versão.
pub fn detect() -> Vec<Runtime> {
    let mut runtimes: Vec<Runtime> = candidate_paths().iter().filter_map(probe).collect();
    runtimes.sort_by_key(|r| r.major);
    runtimes
}

#[cfg(test)]
mod tests {
    use super::*;

    fn rt(major: u32) -> Runtime {
        Runtime { path: PathBuf::from(format!("java{major}")), major }
    }

    #[test]
    fn le_versao_do_java_version() {
        assert_eq!(parse_major("java version \"1.8.0_402\"\n"), Some(8));
        assert_eq!(parse_major("openjdk version \"17.0.2\" 2022-01-18"), Some(17));
        assert_eq!(parse_major("openjdk version \"21\" 2023-09-19"), Some(21));
        assert_eq!(parse_major("nada"), None);
    }

    #[test]
    fn exigencia_por_versao_do_minecraft() {
        assert_eq!(required_major("1.8.9"), 8);
        assert_eq!(required_major("1.16.5"), 8);
        assert_eq!(required_major("1.17.1"), 16);
        assert_eq!(required_major("1.18.2"), 17);
        assert_eq!(required_major("1.20.1"), 17);
        assert_eq!(required_major("1.20.5"), 21);
        assert_eq!(required_major("1.21.4"), 21);
        assert_eq!(required_major("26.1"), 25);
        assert_eq!(required_major("24w14a"), 21);
        assert_eq!(required_major("20w01a"), 16);
        assert_eq!(required_major("19w01a"), 8);
    }

    #[test]
    fn escolhe_exata_ou_mais_nova_so_acima_do_17() {
        let runtimes = vec![rt(8), rt(21), rt(24)];
        assert_eq!(pick(&runtimes, 21).unwrap().major, 21);
        assert_eq!(pick(&runtimes, 17).unwrap().major, 21, "Java 17+ aceita a mais nova");
        assert!(pick(&runtimes, 16).is_none(), "abaixo do 17 só vale a exata");
        assert_eq!(pick(&[rt(17), rt(21)], 8), None, "Java 8 exige a versão exata");
        assert_eq!(pick(&[rt(21)], 8), None);
    }
}
