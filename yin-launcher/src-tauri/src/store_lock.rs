//! Trava entre processos para `instances.json`: duas janelas do launcher podem gravar o mesmo arquivo.
//! Cria `<arquivo>.lock` com exclusividade; uma trava com mais de 30 s é de processo que caiu e é removida.
//! Compatível com `src/core/fileLock.ts`, que usa o mesmo nome e a mesma regra.

use std::fs::{self, OpenOptions};
use std::io::ErrorKind;
use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};

const STALE_AFTER: Duration = Duration::from_secs(30);
const WAIT_UP_TO: Duration = Duration::from_secs(10);

pub struct StoreLock(PathBuf);

impl StoreLock {
    pub fn acquire(file: &Path) -> Result<StoreLock, String> {
        let path = PathBuf::from(format!("{}.lock", file.display()));
        let deadline = Instant::now() + WAIT_UP_TO;
        loop {
            match OpenOptions::new().write(true).create_new(true).open(&path) {
                Ok(_) => return Ok(StoreLock(path)),
                Err(e) if e.kind() == ErrorKind::AlreadyExists => {
                    let stale = fs::metadata(&path)
                        .and_then(|m| m.modified())
                        .ok()
                        .and_then(|t| t.elapsed().ok())
                        .is_some_and(|age| age > STALE_AFTER);
                    if stale {
                        let _ = fs::remove_file(&path);
                        continue;
                    }
                    if Instant::now() >= deadline {
                        return Err("Outro processo está gravando as instâncias. Tente de novo.".into());
                    }
                    std::thread::sleep(Duration::from_millis(25));
                }
                Err(e) => return Err(e.to_string()),
            }
        }
    }
}

impl Drop for StoreLock {
    fn drop(&mut self) {
        let _ = fs::remove_file(&self.0);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn segunda_trava_espera_e_a_primeira_libera() {
        let dir = std::env::temp_dir().join(format!("yin-lock-{}", rand::random::<u64>()));
        fs::create_dir_all(&dir).unwrap();
        let file = dir.join("instances.json");
        let first = StoreLock::acquire(&file).unwrap();
        assert!(dir.join("instances.json.lock").exists());
        drop(first);
        assert!(!dir.join("instances.json.lock").exists());
        let _second = StoreLock::acquire(&file).unwrap();
        fs::remove_dir_all(&dir).ok();
    }
}
