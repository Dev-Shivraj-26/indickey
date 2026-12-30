//! Indic keyboard engine: Roman -> Devanagari transliteration + JNI bridge.

mod translit;
mod words;

pub use translit::{candidates_with, transliterate, transliterate_with, Mode, Opts};

use std::collections::HashMap;
use std::sync::{Mutex, OnceLock};

use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;

const FLAG_STRICT: i32 = 1;
const FLAG_DIGITS: i32 = 2;
const MAX_USER_ENTRIES: usize = 5000;

static USER: OnceLock<Mutex<HashMap<String, String>>> = OnceLock::new();

fn user() -> std::sync::MutexGuard<'static, HashMap<String, String>> {
    USER.get_or_init(|| Mutex::new(HashMap::new()))
        .lock()
        .unwrap_or_else(|e| e.into_inner())
}

fn decode(flags: i32) -> (Mode, bool) {
    let mode = if flags & FLAG_STRICT != 0 { Mode::Strict } else { Mode::Hinglish };
    (mode, flags & FLAG_DIGITS != 0)
}

fn learn_into(user: &mut HashMap<String, String>, roman: &str, chosen: &str) {
    let key = roman.to_lowercase();
    if key.is_empty() || chosen.is_empty() || key == chosen {
        return;
    }
    if !user.contains_key(&key) && user.len() >= MAX_USER_ENTRIES {
        return;
    }
    user.insert(key, chosen.to_string());
}

/// Remember that the user prefers `chosen` for the Roman word `roman`.
pub fn learn(roman: &str, chosen: &str) {
    learn_into(&mut user(), roman, chosen);
}

pub fn export_user() -> String {
    let u = user();
    let mut lines: Vec<String> = u.iter().map(|(k, v)| format!("{}\t{}", k, v)).collect();
    lines.sort();
    lines.join("\n")
}

pub fn import_user(data: &str) {
    let mut u = user();
    for line in data.lines() {
        if let Some((k, v)) = line.split_once('\t') {
            if !k.is_empty() && !v.is_empty() {
                u.insert(k.to_string(), v.to_string());
            }
        }
    }
}

pub fn translit_flags(input: &str, flags: i32) -> String {
    let (mode, digits) = decode(flags);
    let o = Opts { digits, ..Opts::default() };
    let u = user();
    transliterate_with(input, mode, &o, Some(&*u))
}

pub fn candidates_flags(input: &str, flags: i32) -> Vec<String> {
    let (mode, digits) = decode(flags);
    let u = user();
    candidates_with(input, mode, digits, Some(&*u))
}

fn jstr(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|j| j.into()).unwrap_or_default()
}

fn ret(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_Engine_nTransliterate(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
    flags: jint,
) -> jstring {
    let s = jstr(&mut env, &input);
    let out = translit_flags(&s, flags);
    ret(&mut env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_Engine_nCandidates(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
    flags: jint,
) -> jstring {
    let s = jstr(&mut env, &input);
    let out = candidates_flags(&s, flags).join("\n");
    ret(&mut env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_Engine_nLearn(
    mut env: JNIEnv,
    _class: JClass,
    roman: JString,
    chosen: JString,
) {
    let r = jstr(&mut env, &roman);
    let c = jstr(&mut env, &chosen);
    learn(&r, &c);
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_Engine_nExport(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = export_user();
    ret(&mut env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_Engine_nImport(
    mut env: JNIEnv,
    _class: JClass,
    data: JString,
) {
    let d = jstr(&mut env, &data);
    import_user(&d);
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn learned_word_wins() {
        learn("tamatar", "टमाटर");
        assert_eq!(translit_flags("tamatar", 0), "टमाटर");
        assert!(export_user().contains("tamatar\tटमाटर"));
    }

    #[test]
    fn flags_select_mode_and_digits() {
        assert_eq!(translit_flags("rAm", FLAG_STRICT), "राम्");
        assert_eq!(translit_flags("kal 5 baje", FLAG_DIGITS), "कल ५ बजे");
    }

    #[test]
    fn learning_at_capacity_preserves_existing_entries() {
        let mut entries = HashMap::new();
        for i in 0..MAX_USER_ENTRIES {
            entries.insert(format!("word{i}"), format!("शब्द{i}"));
        }

        learn_into(&mut entries, "existing", "मौजूदा");
        learn_into(&mut entries, "word0", "बदला");

        assert_eq!(entries.len(), MAX_USER_ENTRIES);
        assert_eq!(entries.get("word0").map(String::as_str), Some("बदला"));
        assert!(!entries.contains_key("existing"));
    }
}
