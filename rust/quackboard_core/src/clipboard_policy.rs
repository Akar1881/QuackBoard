/// Clipboard auto-reset policies:
/// 0 = Manual reset only (Never auto-reset)
/// 1 = On device reboot
/// 2 = Every day (calendar day boundary in local offset)
/// 3 = Every month (calendar month boundary in local offset)
/// 4 = Every year (calendar year boundary in local offset)
pub const POLICY_NEVER: i32 = 0;
pub const POLICY_ON_REBOOT: i32 = 1;
pub const POLICY_DAILY: i32 = 2;
pub const POLICY_MONTHLY: i32 = 3;
pub const POLICY_YEARLY: i32 = 4;

/// Returns `true` if the clipboard should be cleared according to the user's policy.
///
/// - `last_reset_epoch_sec`: UTC epoch seconds when clipboard was last reset/initialized.
/// - `now_epoch_sec`: current UTC epoch seconds.
/// - `tz_offset_sec`: local timezone offset from UTC in seconds.
/// - `last_boot_epoch_sec`: estimated UTC epoch second of the boot when clipboard was last active.
/// - `current_boot_epoch_sec`: estimated UTC epoch second of the current boot (`now - elapsedRealtime/1000`).
pub fn should_reset_clipboard(
    policy: i32,
    last_reset_epoch_sec: i64,
    now_epoch_sec: i64,
    tz_offset_sec: i64,
    last_boot_epoch_sec: i64,
    current_boot_epoch_sec: i64,
) -> bool {
    if last_reset_epoch_sec <= 0 || now_epoch_sec <= last_reset_epoch_sec {
        return false;
    }

    match policy {
        POLICY_NEVER => false,
        POLICY_ON_REBOOT => {
            if last_boot_epoch_sec <= 0 || current_boot_epoch_sec <= 0 {
                return false;
            }
            // Allow 10s jitter for NTP clock drift
            (current_boot_epoch_sec - last_boot_epoch_sec).abs() > 10
        }
        POLICY_DAILY => {
            let (y1, m1, d1) = civil_from_days((last_reset_epoch_sec + tz_offset_sec).div_euclid(86_400));
            let (y2, m2, d2) = civil_from_days((now_epoch_sec + tz_offset_sec).div_euclid(86_400));
            (y1, m1, d1) != (y2, m2, d2)
        }
        POLICY_MONTHLY => {
            let (y1, m1, _) = civil_from_days((last_reset_epoch_sec + tz_offset_sec).div_euclid(86_400));
            let (y2, m2, _) = civil_from_days((now_epoch_sec + tz_offset_sec).div_euclid(86_400));
            (y1, m1) != (y2, m2)
        }
        POLICY_YEARLY => {
            let (y1, _, _) = civil_from_days((last_reset_epoch_sec + tz_offset_sec).div_euclid(86_400));
            let (y2, _, _) = civil_from_days((now_epoch_sec + tz_offset_sec).div_euclid(86_400));
            y1 != y2
        }
        _ => false,
    }
}

/// Howard Hinnant's civil-from-days algorithm: converts days since 1970-01-01 to (year, month, day).
fn civil_from_days(z: i64) -> (i64, u32, u32) {
    let z = z + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64; // [0, 146096]
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365; // [0, 399]
    let y = yoe as i64 + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100); // [0, 365]
    let mp = (5 * doy + 2) / 153; // [0, 11]
    let d = doy - (153 * mp + 2) / 5 + 1; // [1, 31]
    let m = if mp < 10 { mp + 3 } else { mp - 9 }; // [1, 12]
    let year = y + if m <= 2 { 1 } else { 0 };
    (year, m as u32, d as u32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn never_policy_does_not_reset() {
        assert!(!should_reset_clipboard(POLICY_NEVER, 1_700_000_000, 1_900_000_000, 0, 100, 500));
    }

    #[test]
    fn reboot_policy_detects_new_boot() {
        assert!(!should_reset_clipboard(POLICY_ON_REBOOT, 1_700_000_000, 1_700_001_000, 0, 1_699_990_000, 1_699_990_002));
        assert!(should_reset_clipboard(POLICY_ON_REBOOT, 1_700_000_000, 1_700_001_000, 0, 1_699_990_000, 1_700_000_500));
    }

    #[test]
    fn daily_monthly_yearly_boundaries() {
        // 2026-12-31 23:00:00 UTC -> 1798758000
        let dec31 = 1_798_758_000i64;
        let jan01 = dec31 + 7200; // 2027-01-01 01:00:00 UTC
        assert!(should_reset_clipboard(POLICY_DAILY, dec31, jan01, 0, 0, 0));
        assert!(should_reset_clipboard(POLICY_MONTHLY, dec31, jan01, 0, 0, 0));
        assert!(should_reset_clipboard(POLICY_YEARLY, dec31, jan01, 0, 0, 0));

        // Same day 1 hour earlier
        let same_day = dec31 - 3600;
        assert!(!should_reset_clipboard(POLICY_DAILY, same_day, dec31, 0, 0, 0));
    }
}
