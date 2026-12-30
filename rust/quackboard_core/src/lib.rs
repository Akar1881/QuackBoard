mod clipboard_policy;
mod dictionary;
mod gesture;
mod undo;

use std::sync::{Mutex, OnceLock};

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

use dictionary::DictionaryEngine;
use undo::UndoStack;

struct EngineState {
    dictionary: DictionaryEngine,
    undo_stack: UndoStack,
}

static ENGINE: OnceLock<Mutex<EngineState>> = OnceLock::new();

fn state() -> &'static Mutex<EngineState> {
    ENGINE.get_or_init(|| {
        Mutex::new(EngineState {
            dictionary: DictionaryEngine::new(),
            undo_stack: UndoStack::new(),
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeInit(
    _env: JNIEnv,
    _class: JClass,
) {
    let _ = state();
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeSuggest<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    prefix: JString<'local>,
    prev_word: JString<'local>,
    lang: JString<'local>,
    max_results: jint,
) -> jstring {
    let prefix_str: String = match env.get_string(&prefix) {
        Ok(s) => s.into(),
        Err(_) => String::new(),
    };
    let prev_str: String = match env.get_string(&prev_word) {
        Ok(s) => s.into(),
        Err(_) => String::new(),
    };
    let lang_str: String = match env.get_string(&lang) {
        Ok(s) => s.into(),
        Err(_) => "en".to_string(),
    };

    let joined = if let Ok(guard) = state().lock() {
        let items = guard.dictionary.suggest_with_context(
            &prefix_str,
            &prev_str,
            &lang_str,
            max_results.max(0) as usize,
        );
        items.join("\n")
    } else {
        String::new()
    };

    env.new_string(joined)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeAutoCorrect<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    word: JString<'local>,
    lang: JString<'local>,
) -> jstring {
    let word_str: String = match env.get_string(&word) {
        Ok(s) => s.into(),
        Err(_) => String::new(),
    };
    let lang_str: String = match env.get_string(&lang) {
        Ok(s) => s.into(),
        Err(_) => "en".to_string(),
    };

    let corrected = if let Ok(guard) = state().lock() {
        guard.dictionary.auto_correct(&word_str, &lang_str).unwrap_or_default()
    } else {
        String::new()
    };

    env.new_string(corrected)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeToneEmoji<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    word: JString<'local>,
    lang: JString<'local>,
) -> jstring {
    let word_str: String = match env.get_string(&word) {
        Ok(s) => s.into(),
        Err(_) => String::new(),
    };
    let lang_str: String = match env.get_string(&lang) {
        Ok(s) => s.into(),
        Err(_) => "en".to_string(),
    };

    let emoji = if let Ok(guard) = state().lock() {
        guard.dictionary.tone_emoji(&word_str, &lang_str).unwrap_or("")
    } else {
        ""
    };

    env.new_string(emoji)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeNextWord<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    prev_word: JString<'local>,
    lang: JString<'local>,
    max_results: jint,
) -> jstring {
    let word_str: String = match env.get_string(&prev_word) {
        Ok(s) => s.into(),
        Err(_) => String::new(),
    };
    let lang_str: String = match env.get_string(&lang) {
        Ok(s) => s.into(),
        Err(_) => "en".to_string(),
    };

    let joined = if let Ok(guard) = state().lock() {
        guard
            .dictionary
            .next_word(&word_str, &lang_str, max_results.max(0) as usize)
            .join("\n")
    } else {
        String::new()
    };

    env.new_string(joined)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeLearnWord<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    word: JString<'local>,
    lang: JString<'local>,
) {
    let word_str: String = match env.get_string(&word) {
        Ok(s) => s.into(),
        Err(_) => return,
    };
    let lang_str: String = match env.get_string(&lang) {
        Ok(s) => s.into(),
        Err(_) => "en".to_string(),
    };

    if let Ok(mut guard) = state().lock() {
        guard.dictionary.learn_word(&word_str, &lang_str);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativePushUndo<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    text: JString<'local>,
) {
    let text_str: String = match env.get_string(&text) {
        Ok(s) => s.into(),
        Err(_) => return,
    };
    if let Ok(mut guard) = state().lock() {
        guard.undo_stack.push(text_str);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativePopUndo<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let popped = if let Ok(mut guard) = state().lock() {
        guard.undo_stack.pop().unwrap_or_default()
    } else {
        String::new()
    };
    env.new_string(popped)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeClearUndo(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Ok(mut guard) = state().lock() {
        guard.undo_stack.clear();
    }
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeClassifyGesture(
    _env: JNIEnv,
    _class: JClass,
    dx_dp: jfloat,
    dy_dp: jfloat,
    duration_ms: jlong,
    start_zone: jint,
) -> jint {
    gesture::classify_gesture(dx_dp, dy_dp, duration_ms, start_zone)
}

#[no_mangle]
pub extern "system" fn Java_com_quackboard_ime_NativeEngine_nativeShouldResetClipboard(
    _env: JNIEnv,
    _class: JClass,
    policy: jint,
    last_reset_epoch_sec: jlong,
    now_epoch_sec: jlong,
    tz_offset_sec: jlong,
    last_boot_epoch_sec: jlong,
    current_boot_epoch_sec: jlong,
) -> jboolean {
    let reset = clipboard_policy::should_reset_clipboard(
        policy,
        last_reset_epoch_sec,
        now_epoch_sec,
        tz_offset_sec,
        last_boot_epoch_sec,
        current_boot_epoch_sec,
    );
    if reset { JNI_TRUE } else { JNI_FALSE }
}
