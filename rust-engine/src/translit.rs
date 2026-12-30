//! रोमन → देवनागरी ट्रांसलिटरेशन इंजन।
//!
//! दो स्कीम:
//!  * Hinglish: बोलचाल की रोमन (schwa-deletion: "kitaab" → किताब, अंत में हलंत नहीं)।
//!    कैपिटल अक्षर शब्द के बीच में मूर्धन्य (T, Th, D, Dh, N) देता है; शब्द की शुरुआत में कैपिटल को छोटा माना जाता है।
//!  * Itrans: संस्कृत/वैदिक के लिए सटीक (case-sensitive, "jagat" → जगत्, "saMskRRita" → संस्कृत)।
//!
//! खास चिह्न: `_` = अक्षर-सीमा (हलंत नहीं लगेगा), `^` = ज़बरदस्ती हलंत।

use std::collections::HashMap;
use std::sync::OnceLock;

const VIRAMA: char = '\u{094D}';

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Scheme {
    Hinglish,
    Itrans,
}

impl Scheme {
    pub fn from_i32(v: i32) -> Scheme {
        if v == 1 { Scheme::Itrans } else { Scheme::Hinglish }
    }
}

#[derive(Clone, Copy, Debug)]
pub struct Config {
    pub scheme: Scheme,
    /// n/m + व्यंजन-समूह → अनुस्वार (हिंदी: "hindii" → हिंदी)
    pub anusvara: bool,
    /// 0-9 → ०-९
    pub native_digits: bool,
}

impl Config {
    pub fn hinglish() -> Self {
        Config { scheme: Scheme::Hinglish, anusvara: true, native_digits: false }
    }
    pub fn itrans() -> Self {
        Config { scheme: Scheme::Itrans, anusvara: false, native_digits: false }
    }
    /// flags: bit0 = anusvara, bit1 = native digits
    pub fn from_jni(scheme: i32, flags: i32) -> Self {
        Config {
            scheme: Scheme::from_i32(scheme),
            anusvara: flags & 1 != 0,
            native_digits: flags & 2 != 0,
        }
    }
}

#[derive(Clone, Copy)]
enum Tok {
    Vowel(&'static str, &'static str), // (स्वतंत्र, मात्रा)
    Cons(&'static str),
    Mark(&'static str),
    Lit(&'static str),
}

const VOWELS: &[(&str, &str, &str)] = &[
    ("RRI", "ॠ", "ॄ"), ("RRi", "ऋ", "ृ"), ("LLI", "ॡ", "ॣ"), ("LLi", "ऌ", "ॢ"), ("Ri", "ऋ", "ृ"),
    ("aa", "आ", "ा"), ("A", "आ", "ा"), ("a", "अ", ""),
    ("ii", "ई", "ी"), ("ee", "ई", "ी"),
    ("I", "ई", "ी"), ("i", "इ", "ि"),
    ("uu", "ऊ", "ू"), ("oo", "ऊ", "ू"), ("U", "ऊ", "ू"), ("u", "उ", "ु"),
    ("ai", "ऐ", "ै"), ("au", "औ", "ौ"), ("e", "ए", "े"), ("o", "ओ", "ो"),
];

const CONSONANTS: &[(&str, &str)] = &[
    ("kSh", "क्ष"), ("ksh", "क्ष"), ("j~n", "ज्ञ"), ("GY", "ज्ञ"), ("gy", "ज्ञ"), ("jn", "ज्ञ"), ("x", "क्स"),
    ("kh", "ख"), ("k", "क"), ("gh", "घ"), ("g", "ग"),
    ("chh", "छ"), ("Ch", "छ"), ("ch", "च"), ("c", "च"),
    ("jh", "झ"), ("j", "ज"), ("z", "ज\u{093C}"), ("q", "क\u{093C}"), ("f", "फ\u{093C}"),
    ("Th", "ठ"), ("T", "ट"), ("Dh", "ढ"), ("D", "ड"), ("N", "ण"), ("Rh", "ढ\u{093C}"), ("R", "ड\u{093C}"),
    ("th", "थ"), ("t", "त"), ("dh", "ध"), ("d", "द"), ("n", "न"),
    ("ph", "फ"), ("p", "प"), ("bh", "भ"), ("b", "ब"), ("m", "म"),
    ("y", "य"), ("r", "र"), ("L", "ळ"), ("l", "ल"), ("v", "व"), ("w", "व"),
    ("Sh", "ष"), ("sh", "श"), ("s", "स"), ("h", "ह"),
    ("~N", "ङ"), ("N^", "ङ"), ("~n", "ञ"), ("JN", "ञ"),
];

const MARKS: &[(&str, &str)] = &[("M", "ं"), ("H", "ः"), (".N", "ँ")];
const LITERALS: &[(&str, &str)] = &[("OM", "ॐ"), ("||", "॥"), ("|", "।"), (".a", "ऽ")];

const NASAL_N_NEXT: &[&str] = &[
    "k", "kh", "g", "gh", "ch", "chh", "j", "jh", "T", "Th", "D", "Dh", "t", "th", "d", "dh", "s", "sh", "Sh",
];
const NASAL_M_NEXT: &[&str] = &["p", "ph", "b", "bh"];

fn table() -> &'static HashMap<&'static str, Tok> {
    static T: OnceLock<HashMap<&'static str, Tok>> = OnceLock::new();
    T.get_or_init(|| {
        let mut m = HashMap::new();
        for (k, i, mt) in VOWELS {
            m.insert(*k, Tok::Vowel(*i, *mt));
        }
        for (k, s) in CONSONANTS { m.insert(*k, Tok::Cons(*s)); }
        for (k, s) in MARKS { m.insert(*k, Tok::Mark(*s)); }
        for (k, s) in LITERALS { m.insert(*k, Tok::Lit(*s)); }
        m
    })
}

fn lookup(ch: &[char], i: usize, hinglish: bool, word_start: bool) -> Option<(Tok, usize, String)> {
    let t = table();
    for len in (1..=3usize).rev() {
        if i + len > ch.len() { continue; }
        let s: String = ch[i..i + len].iter().collect();
        let mut cands: Vec<String> = Vec::with_capacity(3);
        if hinglish {
            if word_start {
                let mut it = s.chars();
                if let Some(f) = it.next() {
                    let mut x: String = f.to_lowercase().collect();
                    x.extend(it);
                    cands.push(x);
                }
            }
            cands.push(s.clone());
            cands.push(s.to_lowercase());
        } else {
            cands.push(s.clone());
        }
        for c in cands {
            if let Some(tok) = t.get(c.as_str()) {
                return Some((*tok, len, c));
            }
        }
    }
    None
}

fn native_digit(c: char) -> char {
    char::from_u32('०' as u32 + (c as u32 - '0' as u32)).unwrap_or(c)
}

pub fn transliterate(input: &str, cfg: &Config) -> String {
    let hinglish = cfg.scheme == Scheme::Hinglish;
    let ch: Vec<char> = input.chars().collect();
    let mut out = String::with_capacity(input.len() * 3);
    let mut pending = false; // पिछला व्यंजन अभी बिना स्वर के है
    let mut cons_start = 0usize;
    let mut cons_key = String::new();
    let mut word_start = true;
    let mut i = 0usize;

    // Itrans में बिना स्वर का व्यंजन शब्द के अंत में हलंत पाता है
    let flush = |out: &mut String, pending: &mut bool| {
        if *pending && !hinglish { out.push(VIRAMA); }
        *pending = false;
    };

    while i < ch.len() {
        let c = ch[i];
        if c == '_' { pending = false; i += 1; continue; }
        if c == '^' {
            if pending { out.push(VIRAMA); pending = false; }
            i += 1;
            continue;
        }
        if let Some((tok, len, key)) = lookup(&ch, i, hinglish, word_start) {
            match tok {
                Tok::Cons(s) => {
                    let lk = key.to_lowercase();
                    if pending {
                        let nasal = cfg.anusvara
                            && ((cons_key == "n" && NASAL_N_NEXT.iter().any(|n| *n == lk))
                                || (cons_key == "m" && NASAL_M_NEXT.iter().any(|n| *n == lk)));
                        if nasal {
                            out.truncate(cons_start);
                            out.push('ं');
                        } else {
                            out.push(VIRAMA);
                        }
                    }
                    cons_start = out.len();
                    out.push_str(s);
                    pending = true;
                    cons_key = lk;
                }
                Tok::Vowel(indep, matra) => {
                    if pending { out.push_str(matra); pending = false; } else { out.push_str(indep); }
                }
                Tok::Mark(m) => { pending = false; out.push_str(m); }
                Tok::Lit(l) => { flush(&mut out, &mut pending); out.push_str(l); }
            }
            i += len;
            word_start = false;
            continue;
        }
        flush(&mut out, &mut pending);
        if cfg.native_digits && c.is_ascii_digit() { out.push(native_digit(c)); } else { out.push(c); }
        word_start = !c.is_alphanumeric();
        i += 1;
    }
    flush(&mut out, &mut pending);
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn h(s: &str) -> String { transliterate(s, &Config::hinglish()) }
    fn it(s: &str) -> String { transliterate(s, &Config::itrans()) }

    #[test]
    fn hinglish_basic() {
        assert_eq!(h("namaste"), "नमस्ते");
        assert_eq!(h("hindii"), "हिंदी");
        assert_eq!(h("kitaab"), "किताब");
        assert_eq!(h("bhaarat"), "भारत");
        assert_eq!(h("dhanyavaad"), "धन्यवाद");
        assert_eq!(h("Dhanyavaad"), "धन्यवाद");
        assert_eq!(h("kshatriya"), "क्षत्रिय");
        assert_eq!(h("meraa"), "मेरा");
        assert_eq!(h("gangaa"), "गंगा");
        assert_eq!(h("gyaan"), "ज्ञान");
        assert_eq!(h("thiik"), "थीक");
        assert_eq!(h("kaThin"), "कठिन");
        assert_eq!(h("kaMsa"), "कंस");
    }

    #[test]
    fn itrans_sanskrit() {
        assert_eq!(it("saMskRRita"), "संस्कृत");
        assert_eq!(it("kRRiShNa"), "कृष्ण");
        assert_eq!(it("rAma"), "राम");
        assert_eq!(it("jagat"), "जगत्");
        assert_eq!(it("OM"), "ॐ");
    }

    #[test]
    fn digits_and_punct() {
        let mut c = Config::hinglish();
        c.native_digits = true;
        assert_eq!(transliterate("tiin 3", &c), "तीन ३");
        assert_eq!(h("ram|"), "रम।");
    }
}
