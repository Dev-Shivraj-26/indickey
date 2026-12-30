//! Indic keyboard engine: रोमन→देवनागरी + सुझाव + सीखने वाला शब्दकोश। JNI के ज़रिए Kotlin से जुड़ता है।

pub mod lexicon;
pub mod translit;

use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use lexicon::UserDict;
use std::sync::{Mutex, OnceLock};
use translit::{transliterate, Config, Scheme};

fn user() -> &'static Mutex<UserDict> {
    static U: OnceLock<Mutex<UserDict>> = OnceLock::new();
    U.get_or_init(|| Mutex::new(UserDict::new()))
}

/// सुझाव: [सीखे हुए] + [शब्दावली] + [नियम-आधारित] + [स्वर-दीर्घ रूप] + [अनुस्वार उलटा] + [मूल रोमन]
pub fn candidates(roman: &str, cfg: &Config, ud: &UserDict) -> Vec<String> {
    let mut out: Vec<String> = Vec::new();
    let mut push = |s: String| {
        if !s.is_empty() && !out.contains(&s) { out.push(s); }
    };
    let key = roman.to_lowercase();
    for s in ud.top(&key) { push(s); }
    if cfg.scheme == Scheme::Hinglish {
        if let Some(w) = lexicon::lookup(&key) { push(w.to_string()); }
    }
    push(transliterate(roman, cfg));
    if cfg.scheme == Scheme::Hinglish {
        let cs: Vec<char> = key.chars().collect();
        if cs.len() >= 2 {
            let last = cs[cs.len() - 1];
            let prev = cs[cs.len() - 2];
            if matches!(last, 'a' | 'i' | 'u') && prev != last {
                push(transliterate(&format!("{}{}", roman, last), cfg));
            }
        }
    }
    let mut flipped = *cfg;
    flipped.anusvara = !cfg.anusvara;
    push(transliterate(roman, &flipped));
    // मूल रोमन हमेशा आख़िर में (अंग्रेज़ी शब्द रखने के लिए)
    out.retain(|s| s != roman);
    out.truncate(5);
    out.push(roman.to_string());
    out
}

fn jstr(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|j| j.into()).unwrap_or_default()
}

fn ret(env: &mut JNIEnv, s: String) -> jstring {
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_NativeEngine_transliterate<'l>(
    mut env: JNIEnv<'l>, _class: JClass<'l>, input: JString<'l>, scheme: jint, flags: jint,
) -> jstring {
    let s = jstr(&mut env, &input);
    ret(&mut env, transliterate(&s, &Config::from_jni(scheme, flags)))
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_NativeEngine_candidates<'l>(
    mut env: JNIEnv<'l>, _class: JClass<'l>, input: JString<'l>, scheme: jint, flags: jint,
) -> jstring {
    let s = jstr(&mut env, &input);
    let cfg = Config::from_jni(scheme, flags);
    let res = match user().lock() {
        Ok(ud) => candidates(&s, &cfg, &ud),
        Err(_) => vec![transliterate(&s, &cfg)],
    };
    ret(&mut env, res.join("\n"))
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_NativeEngine_learn<'l>(
    mut env: JNIEnv<'l>, _class: JClass<'l>, roman: JString<'l>, chosen: JString<'l>,
) {
    let r = jstr(&mut env, &roman);
    let c = jstr(&mut env, &chosen);
    if let Ok(mut ud) = user().lock() { ud.learn(&r, &c); }
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_NativeEngine_loadUserDict<'l>(
    mut env: JNIEnv<'l>, _class: JClass<'l>, path: JString<'l>,
) {
    let p = jstr(&mut env, &path);
    if let Ok(text) = std::fs::read_to_string(&p) {
        if let Ok(mut ud) = user().lock() { *ud = UserDict::from_tsv(&text); }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_example_indickeyboard_NativeEngine_saveUserDict<'l>(
    mut env: JNIEnv<'l>, _class: JClass<'l>, path: JString<'l>,
) {
    let p = jstr(&mut env, &path);
    if let Ok(ud) = user().lock() { let _ = std::fs::write(&p, ud.to_tsv()); }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn candidates_lexicon_and_variants() {
        let cfg = Config::hinglish();
        let ud = UserDict::new();
        assert_eq!(candidates("hindi", &cfg, &ud)[0], "हिंदी");
        assert_eq!(candidates("kya", &cfg, &ud)[0], "क्या");
        let g = candidates("ganga", &cfg, &ud);
        assert!(g.contains(&"गंगा".to_string()));
        assert_eq!(g.last().unwrap(), "ganga");
    }

    #[test]
    fn learning_wins() {
        let cfg = Config::hinglish();
        let mut ud = UserDict::new();
        ud.learn("kitab", "किताब");
        ud.learn("kitab", "किताब");
        assert_eq!(candidates("kitab", &cfg, &ud)[0], "किताब");
        let back = UserDict::from_tsv(&ud.to_tsv());
        assert_eq!(back.top("kitab"), vec!["किताब".to_string()]);
    }
}
