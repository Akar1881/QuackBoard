/// Gesture zones reported by the Android Canvas view
pub const ZONE_ALPHA: i32 = 0;
pub const ZONE_SPACEBAR: i32 = 1;
pub const ZONE_BACKSPACE: i32 = 2;
pub const ZONE_GLOBE: i32 = 3;

/// Classified gesture actions returned to Android
pub const ACTION_NONE: i32 = 0;
pub const ACTION_SPACE_SWIPE_LEFT: i32 = 1;
pub const ACTION_SPACE_SWIPE_RIGHT: i32 = 2;
pub const ACTION_SPACE_SWIPE_UP_EDIT_MENU: i32 = 3;
pub const ACTION_BACKSPACE_DELETE_WORD: i32 = 4;
pub const ACTION_KEY_SWIPE_UP_SECONDARY: i32 = 5;
pub const ACTION_KEYBOARD_SWIPE_DOWN_HIDE: i32 = 6;
pub const ACTION_GLOBE_SWIPE_UP_MENU: i32 = 7;

/// Low-latency gesture classifier tuned for 120Hz touch input.
/// `dx` and `dy` are in density-independent pixels (dp).
pub fn classify_gesture(dx_dp: f32, dy_dp: f32, duration_ms: i64, start_zone: i32) -> i32 {
    let abs_x = dx_dp.abs();
    let abs_y = dy_dp.abs();

    // Reject very slow drags unless on spacebar/backspace
    if duration_ms > 900 && start_zone == ZONE_ALPHA {
        return ACTION_NONE;
    }

    match start_zone {
        ZONE_SPACEBAR => {
            if abs_y > 38.0 && dy_dp < 0.0 && abs_y > abs_x * 1.25 {
                return ACTION_SPACE_SWIPE_UP_EDIT_MENU;
            }
            if abs_x > 36.0 && abs_x > abs_y * 1.2 {
                return if dx_dp > 0.0 {
                    ACTION_SPACE_SWIPE_RIGHT
                } else {
                    ACTION_SPACE_SWIPE_LEFT
                };
            }
            ACTION_NONE
        }
        ZONE_BACKSPACE => {
            if dx_dp < -34.0 && abs_x > abs_y * 1.15 {
                ACTION_BACKSPACE_DELETE_WORD
            } else {
                ACTION_NONE
            }
        }
        ZONE_GLOBE => {
            if dy_dp < -34.0 && abs_y > abs_x * 1.2 {
                ACTION_GLOBE_SWIPE_UP_MENU
            } else {
                ACTION_NONE
            }
        }
        _ => {
            // Swipe down across keyboard -> hide keyboard
            if dy_dp > 95.0 && abs_y > abs_x * 1.5 && duration_ms < 500 {
                return ACTION_KEYBOARD_SWIPE_DOWN_HIDE;
            }
            // Swipe up on a single key -> insert secondary/superscript character
            if dy_dp < -32.0 && abs_y > abs_x * 1.35 && duration_ms < 450 {
                return ACTION_KEY_SWIPE_UP_SECONDARY;
            }
            ACTION_NONE
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_spacebar_swipes() {
        assert_eq!(classify_gesture(50.0, 2.0, 120, ZONE_SPACEBAR), ACTION_SPACE_SWIPE_RIGHT);
        assert_eq!(classify_gesture(-50.0, 2.0, 120, ZONE_SPACEBAR), ACTION_SPACE_SWIPE_LEFT);
        assert_eq!(classify_gesture(0.0, -55.0, 150, ZONE_SPACEBAR), ACTION_SPACE_SWIPE_UP_EDIT_MENU);
    }

    #[test]
    fn detects_backspace_word_delete() {
        assert_eq!(classify_gesture(-45.0, 5.0, 110, ZONE_BACKSPACE), ACTION_BACKSPACE_DELETE_WORD);
    }

    #[test]
    fn detects_key_swipe_up_and_hide_down() {
        assert_eq!(classify_gesture(2.0, -40.0, 100, ZONE_ALPHA), ACTION_KEY_SWIPE_UP_SECONDARY);
        assert_eq!(classify_gesture(5.0, 120.0, 180, ZONE_ALPHA), ACTION_KEYBOARD_SWIPE_DOWN_HIDE);
    }
}
