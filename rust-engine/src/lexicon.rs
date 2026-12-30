//! सामान्य शब्दों की शब्दावली + उपयोगकर्ता का सीखा हुआ शब्दकोश।

use std::collections::HashMap;

/// (रोमन, देवनागरी)। स्पष्ट शब्द जिन्हें नियम-आधारित इंजन अकेले सही नहीं लिख सकता
/// (जैसे "kya" → क्या, जहाँ अंतिम 'a' असल में 'आ' है)।
pub static WORDS: &[(&str, &str)] = &[
    ("kya", "क्या"), ("hai", "है"), ("hain", "हैं"), ("hoon", "हूँ"), ("hu", "हूँ"), ("ho", "हो"),
    ("main", "मैं"), ("mai", "मैं"), ("mein", "में"), ("hum", "हम"), ("tum", "तुम"), ("aap", "आप"),
    ("mera", "मेरा"), ("meri", "मेरी"), ("mere", "मेरे"), ("tera", "तेरा"), ("teri", "तेरी"),
    ("tumhara", "तुम्हारा"), ("tumhari", "तुम्हारी"), ("humara", "हमारा"), ("hamara", "हमारा"),
    ("nahi", "नहीं"), ("nahin", "नहीं"), ("kyun", "क्यों"), ("kyu", "क्यों"), ("kab", "कब"),
    ("kahan", "कहाँ"), ("kaun", "कौन"), ("kaise", "कैसे"), ("kaisa", "कैसा"), ("kaisi", "कैसी"),
    ("aur", "और"), ("ya", "या"), ("par", "पर"), ("se", "से"), ("ko", "को"), ("ka", "का"),
    ("ki", "की"), ("ke", "के"), ("ne", "ने"), ("tha", "था"), ("thi", "थी"), ("the", "थे"),
    ("raha", "रहा"), ("rahi", "रही"), ("rahe", "रहे"), ("kar", "कर"), ("karo", "करो"),
    ("karna", "करना"), ("kiya", "किया"), ("gaya", "गया"), ("gayi", "गई"), ("aaya", "आया"),
    ("yeh", "यह"), ("yah", "यह"), ("ye", "ये"), ("woh", "वह"), ("vah", "वह"), ("wo", "वो"),
    ("is", "इस"), ("us", "उस"), ("liye", "लिए"), ("lekin", "लेकिन"), ("magar", "मगर"),
    ("phir", "फिर"), ("abhi", "अभी"), ("ab", "अब"), ("jab", "जब"), ("tab", "तब"),
    ("kal", "कल"), ("aaj", "आज"), ("subah", "सुबह"), ("raat", "रात"), ("din", "दिन"),
    ("bahut", "बहुत"), ("sab", "सब"), ("kuch", "कुछ"), ("accha", "अच्छा"), ("achha", "अच्छा"),
    ("acha", "अच्छा"), ("theek", "ठीक"), ("thik", "ठीक"), ("hindi", "हिंदी"), ("bharat", "भारत"),
    ("namaste", "नमस्ते"), ("namaskar", "नमस्कार"), ("dhanyavad", "धन्यवाद"), ("shukriya", "शुक्रिया"),
    ("sanskrit", "संस्कृत"), ("ghar", "घर"), ("pyaar", "प्यार"), ("pyar", "प्यार"), ("dost", "दोस्त"),
    ("paani", "पानी"), ("khana", "खाना"), ("chai", "चाय"), ("bhai", "भाई"), ("behen", "बहन"),
    ("maa", "माँ"), ("papa", "पापा"), ("ram", "राम"), ("om", "ॐ"),
];

pub fn lookup(key: &str) -> Option<&'static str> {
    WORDS.iter().find(|(r, _)| *r == key).map(|(_, d)| *d)
}

#[derive(Default)]
pub struct UserDict {
    map: HashMap<String, HashMap<String, u32>>,
}

impl UserDict {
    pub fn new() -> Self { Self::default() }

    pub fn learn(&mut self, roman: &str, chosen: &str) {
        if roman.is_empty() || chosen.is_empty() { return; }
        *self.map.entry(roman.to_string()).or_default().entry(chosen.to_string()).or_insert(0) += 1;
    }

    /// अधिकतम बार चुने गए शब्द पहले
    pub fn top(&self, roman: &str) -> Vec<String> {
        let mut v: Vec<(&String, &u32)> = match self.map.get(roman) {
            Some(m) => m.iter().collect(),
            None => return Vec::new(),
        };
        v.sort_by(|a, b| b.1.cmp(a.1).then(a.0.cmp(b.0)));
        v.into_iter().map(|(s, _)| s.clone()).take(3).collect()
    }

    pub fn to_tsv(&self) -> String {
        let mut out = String::new();
        for (r, m) in &self.map {
            for (d, n) in m {
                out.push_str(&format!("{}\t{}\t{}\n", r, d, n));
            }
        }
        out
    }

    pub fn from_tsv(s: &str) -> Self {
        let mut u = UserDict::new();
        for line in s.lines() {
            let mut it = line.split('\t');
            if let (Some(r), Some(d), Some(n)) = (it.next(), it.next(), it.next()) {
                if let Ok(n) = n.parse::<u32>() {
                    *u.map.entry(r.to_string()).or_default().entry(d.to_string()).or_insert(0) += n;
                }
            }
        }
        u
    }
}
