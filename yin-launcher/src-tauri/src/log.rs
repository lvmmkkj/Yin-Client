//! Log persistente do launcher: uma linha por evento em `logs/launcher-AAAA-MM-DD.log`, na pasta
//! de dados. Guarda 7 dias; o que é mais antigo é apagado ao abrir o launcher.
//! Horários em UTC, no formato `AAAA-MM-DD HH:MM:SS`.

use std::fs::{self, OpenOptions};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

/// Dias de log guardados.
pub const KEEP_DAYS: i64 = 7;
const PREFIX: &str = "launcher-";
const SUFFIX: &str = ".log";

fn now_secs() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_secs() as i64).unwrap_or(0)
}

/// Data civil (ano, mês, dia) a partir de dias desde 1970-01-01 (algoritmo de H. Hinnant).
fn civil_from_days(days: i64) -> (i64, i64, i64) {
    let z = days + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = z - era * 146_097;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let day = doy - (153 * mp + 2) / 5 + 1;
    let month = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = yoe + era * 400 + i64::from(month <= 2);
    (year, month, day)
}

/// `AAAA-MM-DD HH:MM:SS` em UTC para um instante em segundos desde 1970.
pub fn format_time(secs: i64) -> String {
    let days = secs.div_euclid(86_400);
    let rest = secs.rem_euclid(86_400);
    let (y, m, d) = civil_from_days(days);
    format!("{y:04}-{m:02}-{d:02} {:02}:{:02}:{:02}", rest / 3600, rest % 3600 / 60, rest % 60)
}

fn log_dir() -> PathBuf {
    crate::config::data_dir().join("logs")
}

fn file_for(dir: &Path, secs: i64) -> PathBuf {
    let stamp = format_time(secs);
    dir.join(format!("{PREFIX}{}{SUFFIX}", &stamp[..10]))
}

/// Acrescenta uma linha `horário [origem] texto` ao log do dia. Falha de gravação não interrompe nada.
pub fn append_at(dir: &Path, secs: i64, source: &str, text: &str) {
    let _ = fs::create_dir_all(dir);
    if let Ok(mut file) = OpenOptions::new().create(true).append(true).open(file_for(dir, secs)) {
        let clean = text.replace(['\r', '\n'], " ");
        let _ = writeln!(file, "{} [{source}] {clean}", format_time(secs));
    }
}

/// Apaga os logs de dias anteriores à janela de `KEEP_DAYS` a partir de `now`.
pub fn prune_at(dir: &Path, now: i64) -> usize {
    let cutoff = format_time(now - KEEP_DAYS * 86_400);
    let cutoff_day = &cutoff[..10];
    let Ok(entries) = fs::read_dir(dir) else {
        return 0;
    };
    let mut removed = 0;
    for entry in entries.flatten() {
        let name = entry.file_name().to_string_lossy().into_owned();
        let Some(day) = name.strip_prefix(PREFIX).and_then(|r| r.strip_suffix(SUFFIX)) else {
            continue;
        };
        // Datas AAAA-MM-DD ordenam como texto; só arquivo com data válida entra.
        let valid = day.len() == 10 && day.bytes().enumerate().all(|(i, b)| if i == 4 || i == 7 { b == b'-' } else { b.is_ascii_digit() });
        if valid && day < cutoff_day && fs::remove_file(entry.path()).is_ok() {
            removed += 1;
        }
    }
    removed
}

/// Grava no log de hoje.
pub fn append(source: &str, text: &str) {
    append_at(&log_dir(), now_secs(), source, text);
}

/// Limpa logs antigos. Chamado ao abrir o launcher.
pub fn prune() -> usize {
    prune_at(&log_dir(), now_secs())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_dir() -> PathBuf {
        std::env::temp_dir().join(format!("yin-log-{}", rand::random::<u64>()))
    }

    #[test]
    fn formata_datas_conhecidas() {
        assert_eq!(format_time(0), "1970-01-01 00:00:00");
        assert_eq!(format_time(951_782_400), "2000-02-29 00:00:00");
        assert_eq!(format_time(1_767_225_600), "2026-01-01 00:00:00");
        assert_eq!(format_time(1_767_225_600 - 1), "2025-12-31 23:59:59");
    }

    #[test]
    fn grava_uma_linha_por_evento_sem_quebras() {
        let dir = temp_dir();
        let now = 1_767_225_600 + 3_723; // 2026-01-01 01:02:03
        append_at(&dir, now, "erro", "linha 1\nlinha 2");
        let text = fs::read_to_string(dir.join("launcher-2026-01-01.log")).unwrap();
        assert_eq!(text, "2026-01-01 01:02:03 [erro] linha 1 linha 2\n");
        fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn apaga_so_o_que_passou_da_janela() {
        let dir = temp_dir();
        fs::create_dir_all(&dir).unwrap();
        let today = 1_767_225_600;
        for name in ["launcher-2025-12-20.log", "launcher-2025-12-26.log", "launcher-2026-01-01.log", "outro.txt", "launcher-lixo.log"] {
            fs::write(dir.join(name), "x").unwrap();
        }
        // Janela: 7 dias antes de hoje = 2025-12-25. Dia 25 ainda está dentro; dia 20 sai.
        let removed = prune_at(&dir, today);
        assert_eq!(removed, 1);
        assert!(!dir.join("launcher-2025-12-20.log").exists());
        assert!(dir.join("launcher-2025-12-26.log").exists());
        assert!(dir.join("launcher-2026-01-01.log").exists());
        assert!(dir.join("outro.txt").exists());
        assert!(dir.join("launcher-lixo.log").exists());
        fs::remove_dir_all(&dir).ok();
    }
}
