//! Roman -> Devanagari transliteration.
//!
//! Two modes:
//!  * `Hinglish`: how people actually type Hindi in Roman ("kaise ho" -> "कैसे हो").
//!    Medial `a` is inherent, word-final `a` is long (ा), `n`/`m` before a stop becomes
//!    anusvara (ं), a small dictionary fixes very common irregular words.
//!  * `Strict`: ITRANS-like, case sensitive, for Sanskrit and Vedic text
//!    ("rAma", "saMskRRitam", "agni^mILe"). Final consonants get a virama.

use crate::words::WORDS;
use std::collections::HashMap;

const HAL: &str = "\u{094d}";
const STOPS: &str = "कखगघचछजझटठडढतथदधपफबभ";

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Mode {
    Hinglish,
    Strict,
}

#[derive(Clone, Copy, Debug)]
pub struct Opts {
    /// Hinglish: word-final `a` becomes ा (kya -> क्या).
    pub final_long: bool,
    /// Hinglish: `n`/`m` before a stop becomes ं (hindi -> हिंदी).
    pub anusvara: bool,
    /// Hinglish: t/d/th/dh produce retroflex ट/ड/ठ/ढ (tamatar -> टमाटर).
    pub retro: bool,
    /// Use the built-in word list.
    pub use_dict: bool,
    /// Convert ASCII digits to Devanagari digits.
    pub digits: bool,
}

impl Default for Opts {
    fn default() -> Self {
        Opts { final_long: true, anusvara: true, retro: false, use_dict: true, digits: false }
    }
}

#[derive(Clone, Debug, PartialEq)]
enum Tok {
    Cons(&'static str),
    Vow(&'static str),
    Sym(&'static str),
    Raw(char),
}

const HING_V: &[(&str, &str)] = &[
    ("aa", "aa"), ("ai", "ai"), ("au", "au"), ("ee", "ii"), ("ii", "ii"), ("oo", "uu"), ("uu", "uu"),
    ("a", "a"), ("i", "i"), ("u", "u"), ("e", "e"), ("o", "o"),
];

const HING_C: &[(&str, &str)] = &[
    ("ksh", "क्ष"), ("chh", "छ"), ("shh", "ष"), ("kh", "ख"), ("gh", "घ"), ("ch", "च"), ("jh", "झ"),
    ("Th", "ठ"), ("Dh", "ढ"), ("th", "थ"), ("dh", "ध"), ("ph", "फ"), ("bh", "भ"), ("sh", "श"),
    ("gy", "ज्ञ"), ("k", "क"), ("g", "ग"), ("c", "क"), ("j", "ज"), ("T", "ट"), ("D", "ड"), ("N", "ण"),
    ("t", "त"), ("d", "द"), ("n", "न"), ("p", "प"), ("f", "फ़"), ("b", "ब"), ("m", "म"), ("y", "य"),
    ("r", "र"), ("l", "ल"), ("v", "व"), ("w", "व"), ("s", "स"), ("h", "ह"), ("z", "ज़"), ("q", "क़"),
    ("x", "क्स"), ("R", "ड़"),
];

const STRICT_V: &[(&str, &str)] = &[
    ("RRi", "RRi"), ("RRI", "RRI"), ("LLi", "LLi"), ("LLI", "LLI"), ("aa", "aa"), ("ai", "ai"), ("au", "au"),
    ("ee", "ii"), ("ii", "ii"), ("oo", "uu"), ("uu", "uu"), ("A", "aa"), ("I", "ii"), ("U", "uu"),
    ("a", "a"), ("i", "i"), ("u", "u"), ("e", "e"), ("o", "o"),
];

const STRICT_C: &[(&str, &str)] = &[
    ("ksh", "क्ष"), ("chh", "छ"), ("Ch", "छ"), ("~N", "ङ"), ("~n", "ञ"), ("kh", "ख"), ("gh", "घ"), ("ch", "च"),
    ("jh", "झ"), ("Th", "ठ"), ("Dh", "ढ"), ("th", "थ"), ("dh", "ध"), ("ph", "फ"), ("bh", "भ"), ("sh", "श"),
    ("Sh", "ष"), ("jn", "ज्ञ"), ("GY", "ज्ञ"), ("k", "क"), ("g", "ग"), ("j", "ज"), ("T", "ट"), ("D", "ड"),
    ("N", "ण"), ("t", "त"), ("d", "द"), ("n", "न"), ("p", "प"), ("b", "ब"), ("m", "म"), ("y", "य"),
    ("r", "र"), ("l", "ल"), ("v", "व"), ("w", "व"), ("s", "स"), ("h", "ह"), ("L", "ळ"), ("x", "क्ष"),
    ("c", "च"), ("q", "क़"), ("f", "फ़"), ("z", "ज़"),
];

/// Strict-mode symbols and Vedic accent marks (checked before vowels/consonants).
const STRICT_SPECIAL: &[(&str, &str)] = &[
    (".N", "\u{0901}"), (".h", HAL), (".a", "ऽ"), ("AUM", "ॐ"), ("OM", "ॐ"),
    ("^^^", "\u{1CDB}"), ("'''", "\u{1CDB}"), ("^^", "\u{1CDA}"), ("''", "\u{1CDA}"),
    ("^", "\u{0951}"), ("'", "\u{0951}"), ("_", "\u{0952}"), ("`", "\u{0952}"),
];

fn matra(v: &str) -> &'static str {
    match v {
        "aa" => "ा", "i" => "ि", "ii" => "ी", "u" => "ु", "uu" => "ू", "e" => "े", "ai" => "ै",
        "o" => "ो", "au" => "ौ", "RRi" => "ृ", "RRI" => "ॄ", "LLi" => "ॢ", "LLI" => "ॣ",
        _ => "",
    }
}

fn indep(v: &str) -> &'static str {
    match v {
        "a" => "अ", "aa" => "आ", "i" => "इ", "ii" => "ई", "u" => "उ", "uu" => "ऊ", "e" => "ए",
        "ai" => "ऐ", "o" => "ओ", "au" => "औ", "RRi" => "ऋ", "RRI" => "ॠ", "LLi" => "ऌ", "LLI" => "ॡ",
        _ => "",
    }
}

fn retro_of(roman: &str, default: &'static str) -> &'static str {
    match roman {
        "t" => "ट",
        "d" => "ड",
        "th" => "ठ",
        "dh" => "ढ",
        _ => default,
    }
}

fn tokenize(w: &str, mode: Mode, o: &Opts) -> Vec<Tok> {
    let (vt, ct) = if mode == Mode::Hinglish { (HING_V, HING_C) } else { (STRICT_V, STRICT_C) };
    let b = w.as_bytes();
    let n = b.len();
    let mut i = 0;
    let mut toks: Vec<Tok> = Vec::new();
    while i < n {
        let rest = &w[i..];
        let mut sp: Option<(usize, &'static str)> = None;
        if mode == Mode::Strict {
            for (r, out) in STRICT_SPECIAL {
                if rest.starts_with(r) {
                    sp = Some((r.len(), *out));
                    break;
                }
            }
        } else if b[i] == b'~' {
            sp = Some((1, "\u{0901}"));
        }
        if sp.is_none() && i > 0 && (b[i] == b'M' || b[i] == b'H') {
            sp = Some((1, if b[i] == b'M' { "ं" } else { "ः" }));
        }
        if sp.is_none() && mode == Mode::Hinglish && i == 0 && w == "om" {
            sp = Some((2, "ॐ"));
        }
        if let Some((len, out)) = sp {
            toks.push(Tok::Sym(out));
            i += len;
            continue;
        }
        let mut hit: Option<(Tok, usize)> = None;
        for (r, v) in vt {
            if rest.starts_with(r) {
                hit = Some((Tok::Vow(*v), r.len()));
                break;
            }
        }
        if hit.is_none() {
            for (r, d) in ct {
                if rest.starts_with(r) {
                    let dev: &'static str =
                        if o.retro && mode == Mode::Hinglish { retro_of(r, *d) } else { *d };
                    hit = Some((Tok::Cons(dev), r.len()));
                    break;
                }
            }
        }
        match hit {
            Some((t, len)) => {
                toks.push(t);
                i += len;
            }
            None => {
                // `w` is ASCII-only here, so byte == char.
                toks.push(Tok::Raw(b[i] as char));
                i += 1;
            }
        }
    }
    toks
}

fn render(toks: &[Tok], mode: Mode, o: &Opts) -> String {
    let mut out = String::new();
    let mut pend = false; // last emitted thing is a bare consonant
    let mut vow_before = false; // we are right after a vowel / inherent a
    let n = toks.len();
    for (idx, t) in toks.iter().enumerate() {
        let last = idx + 1 == n;
        match t {
            Tok::Cons(v) => {
                if mode == Mode::Hinglish && o.anusvara && (*v == "न" || *v == "म") && vow_before && !pend {
                    if let Some(Tok::Cons(nv)) = toks.get(idx + 1) {
                        if let Some(c) = nv.chars().next() {
                            if STOPS.contains(c) {
                                out.push_str("ं");
                                vow_before = true;
                                pend = false;
                                continue;
                            }
                        }
                    }
                }
                if pend {
                    out.push_str(HAL);
                }
                out.push_str(v);
                pend = true;
                vow_before = false;
            }
            Tok::Vow(v) => {
                if pend {
                    if *v == "a" {
                        if mode == Mode::Hinglish && last && o.final_long {
                            out.push_str("ा");
                        }
                    } else {
                        out.push_str(matra(v));
                    }
                    pend = false;
                } else if *v == "a" && mode == Mode::Hinglish && last && idx > 0 {
                    out.push_str("आ");
                } else {
                    out.push_str(indep(v));
                }
                vow_before = true;
            }
            Tok::Sym(s) => {
                out.push_str(s);
                pend = false;
                vow_before = true;
            }
            Tok::Raw(c) => {
                out.push(*c);
                pend = false;
                vow_before = false;
            }
        }
    }
    if mode == Mode::Strict && pend {
        out.push_str(HAL);
    }
    out
}

fn is_word_char(c: char, mode: Mode) -> bool {
    c.is_ascii_alphabetic() || (mode == Mode::Strict && matches!(c, '~' | '.' | '_' | '^' | '\'' | '`'))
}

fn dict_lookup(w: &str) -> Option<&'static str> {
    WORDS.binary_search_by(|(k, _)| (*k).cmp(w)).ok().map(|i| WORDS[i].1)
}

fn to_dev_digit(c: char) -> char {
    match c {
        '0'..='9' => char::from_u32('०' as u32 + (c as u32 - '0' as u32)).unwrap_or(c),
        _ => c,
    }
}

pub fn transliterate_with(
    input: &str,
    mode: Mode,
    o: &Opts,
    user: Option<&HashMap<String, String>>,
) -> String {
    let cs: Vec<char> = input.chars().collect();
    let n = cs.len();
    let mut res = String::new();
    let mut i = 0;
    while i < n {
        let c = cs[i];
        let starts_word = is_word_char(c, mode)
            && !(matches!(c, '.' | '_' | '^' | '~' | '\'' | '`') && !(i + 1 < n && is_word_char(cs[i + 1], mode)));
        if starts_word {
            let mut j = i;
            while j < n && is_word_char(cs[j], mode) {
                j += 1;
            }
            let w: String = cs[i..j].iter().collect();
            if mode == Mode::Hinglish {
                let low = w.to_lowercase();
                if let Some(v) = user.and_then(|u| u.get(&low)) {
                    res.push_str(v);
                } else if let (true, false, Some(v)) = (o.use_dict, o.retro, dict_lookup(&low)) {
                    res.push_str(v);
                } else {
                    // Keep only interior T D N M H R capitals (retroflex / anusvara markers).
                    let ww: String = w
                        .chars()
                        .enumerate()
                        .map(|(k, ch)| {
                            if k > 0 && matches!(ch, 'T' | 'D' | 'N' | 'M' | 'H' | 'R') {
                                ch
                            } else {
                                ch.to_ascii_lowercase()
                            }
                        })
                        .collect();
                    res.push_str(&render(&tokenize(&ww, mode, o), mode, o));
                }
            } else {
                res.push_str(&render(&tokenize(&w, mode, o), mode, o));
            }
            i = j;
        } else {
            if c == '|' {
                if i + 1 < n && cs[i + 1] == '|' {
                    res.push('॥');
                    i += 2;
                    continue;
                }
                res.push('।');
            } else if o.digits {
                res.push(to_dev_digit(c));
            } else {
                res.push(c);
            }
            i += 1;
        }
    }
    res
}

pub fn transliterate(input: &str, mode: Mode, o: &Opts) -> String {
    transliterate_with(input, mode, o, None)
}

/// Primary transliteration first, then alternatives, then the raw text last.
pub fn candidates_with(
    input: &str,
    mode: Mode,
    digits: bool,
    user: Option<&HashMap<String, String>>,
) -> Vec<String> {
    let base = Opts { digits, ..Opts::default() };
    let mut out: Vec<String> = Vec::new();
    let mut add = |s: String| {
        if !s.is_empty() && !out.contains(&s) {
            out.push(s);
        }
    };
    add(transliterate_with(input, mode, &base, user));
    if mode == Mode::Hinglish {
        let nodict = Opts { use_dict: false, ..base };
        add(transliterate_with(input, mode, &nodict, user));
        add(transliterate_with(input, mode, &Opts { final_long: false, ..nodict }, user));
        add(transliterate_with(input, mode, &Opts { anusvara: false, ..nodict }, user));
        add(transliterate_with(input, mode, &Opts { retro: true, ..base }, user));
        add(transliterate_with(input, mode, &Opts { retro: true, final_long: false, ..base }, user));
    }
    out.truncate(4);
    if !out.iter().any(|s| s == input) {
        out.push(input.to_string());
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn h(s: &str) -> String {
        transliterate(s, Mode::Hinglish, &Opts::default())
    }
    fn st(s: &str) -> String {
        transliterate(s, Mode::Strict, &Opts::default())
    }

    #[test]
    fn word_table_is_sorted_and_unique() {
        for w in WORDS.windows(2) {
            assert!(w[0].0 < w[1].0, "unsorted or duplicate: {} {}", w[0].0, w[1].0);
        }
    }

    #[test]
    fn hinglish_words() {
        let cases = [
            ("namaste", "नमस्ते"), ("hindi", "हिंदी"), ("kaise", "कैसे"), ("kya", "क्या"),
            ("bachcha", "बच्चा"), ("dhanyavaad", "धन्यवाद"), ("prem", "प्रेम"), ("sampark", "संपर्क"),
            ("shaanti", "शांति"), ("mera", "मेरा"), ("kiya", "किया"), ("hua", "हुआ"), ("aap", "आप"),
            ("chandra", "चंद्रा"), ("sundar", "सुंदर"), ("ghar", "घर"), ("kitaab", "किताब"),
            ("gyaan", "ज्ञान"), ("kshama", "क्षमा"), ("pyaar", "प्यार"), ("ghanTa", "घंटा"),
            ("mohabbat", "मोहब्बत"), ("Tum", "तुम"), ("om", "ॐ"), ("hoon", "हूँ"),
            ("vidyaalay", "विद्यालय"), ("bhaarat", "भारत"),
        ];
        for (a, b) in cases {
            assert_eq!(h(a), b, "input {}", a);
        }
    }

    #[test]
    fn hinglish_sentences() {
        assert_eq!(h("main ghar ja raha hu"), "मैं घर जा रहा हूँ");
        assert_eq!(h("Aap kaise hain?"), "आप कैसे हैं?");
        assert_eq!(h("tum kahan ho"), "तुम कहाँ हो");
        assert_eq!(h("kal 12:30 baje"), "कल 12:30 बजे");
        assert_eq!(h("namaskaar|"), "नमस्कार।");
    }

    #[test]
    fn devanagari_digits() {
        let o = Opts { digits: true, ..Opts::default() };
        assert_eq!(transliterate("kal 12:30 baje", Mode::Hinglish, &o), "कल १२:३० बजे");
    }

    #[test]
    fn strict_sanskrit_and_vedic() {
        assert_eq!(st("rAma"), "राम");
        assert_eq!(st("rAm"), "राम्");
        assert_eq!(st("dharmakShetre"), "धर्मक्षेत्रे");
        assert_eq!(st("saMskRRitam"), "संस्कृतम्");
        assert_eq!(st("agnimILe"), "अग्निमीळे");
        assert_eq!(st("OM"), "ॐ");
        assert_eq!(st("shAntiH"), "शान्तिः");
        assert_eq!(st("tat savitur vareNyam"), "तत् सवितुर् वरेण्यम्");
        assert_eq!(st("OM bhUrbhuvaH svaH||"), "ॐ भूर्भुवः स्वः॥");
        assert_eq!(st("agni^mILe"), "अग्नि\u{0951}मीळे");
    }

    #[test]
    fn candidates_offer_alternatives() {
        let c = candidates_with("tamaatar", Mode::Hinglish, false, None);
        assert_eq!(c[0], "तमातर");
        assert!(c.contains(&"टमाटर".to_string()));
        assert_eq!(c.last().unwrap(), "tamaatar");
        let c = candidates_with("chandra", Mode::Hinglish, false, None);
        assert!(c.contains(&"चंद्र".to_string()));
    }
}
