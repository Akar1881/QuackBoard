use std::collections::HashMap;

/// Fast in-memory suggestion & learning engine for Kurdish Sorani (`ckb`) and English (`en`).
pub struct DictionaryEngine {
    en_words: Vec<(&'static str, u32)>,
    ckb_words: Vec<(&'static str, u32)>,
    user_en: HashMap<String, u32>,
    user_ckb: HashMap<String, u32>,
}

impl DictionaryEngine {
    pub fn new() -> Self {
        Self {
            en_words: EN_CORE_WORDS
                .iter()
                .enumerate()
                .map(|(i, &w)| (w, 10_000u32.saturating_sub(i as u32 * 10)))
                .collect(),
            ckb_words: CKB_CORE_WORDS
                .iter()
                .enumerate()
                .map(|(i, &w)| (w, 10_000u32.saturating_sub(i as u32 * 10)))
                .collect(),
            user_en: HashMap::new(),
            user_ckb: HashMap::new(),
        }
    }

    pub fn learn_word(&mut self, word: &str, lang: &str) {
        let trimmed = word.trim();
        if trimmed.chars().count() < 2 || trimmed.chars().count() > 40 {
            return;
        }
        let map = if lang == "ckb" {
            &mut self.user_ckb
        } else {
            &mut self.user_en
        };
        let key = if lang == "ckb" {
            trimmed.to_string()
        } else {
            trimmed.to_lowercase()
        };
        let count = map.entry(key).or_insert(0);
        *count = count.saturating_add(1);
    }

    pub fn suggest(&self, prefix: &str, lang: &str, max_results: usize) -> Vec<String> {
        let trimmed = prefix.trim();
        if trimmed.is_empty() || max_results == 0 {
            return Vec::new();
        }

        let is_ckb = lang == "ckb";
        let query = if is_ckb {
            trimmed.to_string()
        } else {
            trimmed.to_lowercase()
        };
        let preserve_cap = !is_ckb
            && trimmed
                .chars()
                .next()
                .map(|c| c.is_uppercase())
                .unwrap_or(false);

        let mut scored: Vec<(String, u32)> = Vec::with_capacity(16);

        let user_map = if is_ckb { &self.user_ckb } else { &self.user_en };
        for (word, &freq) in user_map {
            if word.starts_with(&query) {
                let boost = 20_000u32.saturating_add(freq.saturating_mul(500));
                scored.push((format_case(word, preserve_cap), boost));
            }
        }

        let base_list = if is_ckb { &self.ckb_words } else { &self.en_words };
        for &(word, score) in base_list {
            if word.starts_with(&query) {
                let candidate = format_case(word, preserve_cap);
                if !scored.iter().any(|(w, _)| w == &candidate) {
                    let exact_bonus = if word == query { 5000 } else { 0 };
                    scored.push((candidate, score.saturating_add(exact_bonus)));
                }
            }
        }

        // If fewer than max_results, do a lightweight edit-distance-1 fallback for typo tolerance
        if scored.len() < max_results && query.chars().count() >= 3 {
            for &(word, score) in base_list {
                if is_edit_distance_one(&query, word) {
                    let candidate = format_case(word, preserve_cap);
                    if !scored.iter().any(|(w, _)| w == &candidate) {
                        scored.push((candidate, score / 3));
                    }
                }
            }
        }

        scored.sort_by(|a, b| b.1.cmp(&a.1).then_with(|| a.0.len().cmp(&b.0.len())));
        scored.into_iter().take(max_results).map(|(w, _)| w).collect()
    }
}

fn format_case(word: &str, capitalize_first: bool) -> String {
    if !capitalize_first {
        return word.to_string();
    }
    let mut chars = word.chars();
    match chars.next() {
        None => String::new(),
        Some(first) => first.to_uppercase().collect::<String>() + chars.as_str(),
    }
}

fn is_edit_distance_one(a: &str, b: &str) -> bool {
    let ac: Vec<char> = a.chars().collect();
    let bc: Vec<char> = b.chars().collect();
    let la = ac.len();
    let lb = bc.len();
    if la.abs_diff(lb) > 1 {
        return false;
    }
    let (mut i, mut j, mut edits) = (0, 0, 0);
    while i < la && j < lb {
        if ac[i] == bc[j] {
            i += 1;
            j += 1;
        } else {
            edits += 1;
            if edits > 1 {
                return false;
            }
            if la > lb {
                i += 1;
            } else if lb > la {
                j += 1;
            } else {
                i += 1;
                j += 1;
            }
        }
    }
    if i < la || j < lb {
        edits += 1;
    }
    edits == 1
}

/// High-frequency Kurdish Sorani (Central Kurdish) dictionary
const CKB_CORE_WORDS: &[&str] = &[
    "سڵاو", "چۆنی", "چۆنیت", "باشم", "باشە", "باشترین", "سوپاس", "زۆر", "زۆرباشە",
    "کوردستان", "کوردی", "کورد", "هەولێر", "سلێمانی", "دهۆک", "کەرکووک", "هەڵەبجە",
    "بەڵێ", "نەخێر", "نا", "بەڕاستی", "بێگومان", "تکایە", "ببورە", "خۆشحاڵم",
    "خۆشم", "خۆشەویست", "خۆشەویستی", "هاوڕێ", "هاوڕێم", "برا", "برام", "خوشک",
    "دایک", "باوک", "ماڵ", "ماڵەوە", "کار", "کارکردن", "قوتابخانە", "زانکۆ",
    "کتێب", "قەڵەم", "مۆبایل", "کۆمپیوتەر", "ئینتەرنێت", "تەختەکلیل", "ئەپڵیکەیشن",
    "ئەمڕۆ", "دوێنێ", "سبەی", "ئێستا", "دواتر", "کاتژمێر", "ڕۆژ", "شەو", "بەیانی",
    "ئێوارە", "هەفتە", "مانگ", "ساڵ", "کات", "دەقیقە", "چرکە",
    "بەیانیت", "شەوت", "ئێوارەت", "ڕۆژت", "بەخێربێیت", "بەخێربێن", "بەخێر",
    "من", "تۆ", "ئەو", "ئێمە", "ئێوە", "ئەوان", "ئەمە", "ئەوە", "ئەمانە", "ئەوانە",
    "لە", "بۆ", "بە", "لەگەڵ", "لەسەر", "لەژێر", "لەناو", "لەلای", "پێش", "پاش",
    "دوای", "بەرلە", "هەتا", "تاکو", "بەڵام", "بەلام", "چونکە", "ئەگەر", "کاتێک",
    "کە", "وە", "یان", "هیچ", "هەموو", "هەندێک", "کەمێک", "زۆربەی", "تەنها",
    "چییە", "چی", "کێ", "کوێ", "لەکوێ", "کەی", "بۆچی", "چەند", "کام",
    "دەبێت", "نابێت", "دەکەم", "دەکەیت", "دەکات", "دەکەین", "دەکەن", "کرد", "کردم",
    "دەچم", "دەچیت", "دەچێت", "چووم", "هاتم", "دێم", "دێت", "وەرە", "بڕۆ",
    "دەڵێم", "دەڵێت", "وتم", "وتی", "بڵێ", "دەزانم", "نازانم", "دەبینم", "بینیم",
    "دەوێت", "دەمەوێت", "نامەوێت", "پێویستە", "پێویستم", "دەتوانم", "ناتوانم",
    "هەیە", "نییە", "هەمە", "نیمە", "بوو", "بووم", "بووە", "نەبوو", "دەبم",
    "نووسین", "خوێندن", "خوێندنەوە", "گوێگرتن", "قسەکردن", "گەڕان", "ناردن",
    "وەرگرتن", "کڕین", "فرۆشتن", "خواردن", "خواردنەوە", "خەوتن", "هەستان",
    "ئاو", "نان", "چا", "قاوە", "شیر", "میوە", "سێو", "هەنار", "ترێ",
    "شار", "گوند", "شەقام", "بازاڕ", "دووکان", "نەخۆشخانە", "فڕۆکەخانە",
    "ئۆتۆمبێل", "پاس", "شەمەندەفەر", "فڕۆکە", "ڕێگا", "گەشت",
    "جوان", "ناشرین", "گەورە", "بچووک", "درێژ", "کورت", "نوێ", "کۆن",
    "گەرم", "سارد", "خێرا", "هێواش", "ئاسان", "قورس", "گرنگ", "ڕاست", "هەڵە",
    "سپی", "ڕەش", "سوور", "شین", "سەوز", "زەرد", "پرتەقاڵی", "مۆر", "پەمەیی",
    "یەک", "دوو", "سێ", "چوار", "پێنج", "شەش", "حەوت", "هەشت", "نۆ", "دە",
    "سەد", "هەزار", "ملیۆن", "یەکەم", "دووەم", "سێیەم",
    "دڵ", "دڵخۆش", "دڵتەنگ", "خەیاڵ", "هیوا", "ژیان", "ئازادی", "ئاشتی",
    "سەرکەوتوو", "سەرکەوتن", "پیرۆزە", "پیرۆزبایی", "جەژن", "نەورۆز",
    "تەندروستی", "تەندروست", "سەلامەت", "سەلامەتی", "خوا", "خوات", "لەگەڵت",
    "بەداخەوە", "بەخۆشحاڵیەوە", "بەدڵنیاییەوە", "سەرچاو", "بەسەرچاو",
    "ئیشەڵڵا", "ماشەڵڵا", "دەستخۆش", "دەستەکانت", "خۆش", "ماندوو", "نەبیت",
    "کێشە", "چارەسەر", "پرسیار", "وەڵام", "پەیام", "نامە", "پەیوەندی",
    "وێنە", "ڤیدیۆ", "دەنگ", "مۆسیقا", "گۆرانی", "فیلم", "یاری", "وەرزش",
    "تۆپی", "پێ", "کەشوهەوا", "باران", "بەفر", "خۆر", "با", "هەور",
    "گوڵ", "دار", "چیا", "دەریا", "ڕووبار", "ئاسمان", "ئەستێرە", "مانگەشەو",
    "پەنجەرە", "دەرگا", "ژوور", "مێز", "کورسی", "جێگا", "چێشتخانە",
    "پارە", "دینار", "دۆلار", "نرخ", "هەرزان", "گران", "بانک", "حیساب",
    "پاسۆرد", "وشەی", "نهێنی", "ناونیشان", "ژمارە", "ئیمەیڵ", "لینک",
    "ڕێکخستن", "ڕێکخستنەکان", "زانیاری", "تایبەت", "گشتی", "ئاسایش",
];

/// High-frequency English dictionary
const EN_CORE_WORDS: &[&str] = &[
    "the", "be", "to", "of", "and", "a", "in", "that", "have", "i",
    "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
    "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
    "or", "an", "will", "my", "one", "all", "would", "there", "their", "what",
    "so", "up", "out", "if", "about", "who", "get", "which", "go", "me",
    "when", "make", "can", "like", "time", "no", "just", "him", "know", "take",
    "people", "into", "year", "your", "good", "some", "could", "them", "see", "other",
    "than", "then", "now", "look", "only", "come", "its", "over", "think", "also",
    "back", "after", "use", "two", "how", "our", "work", "first", "well", "way",
    "even", "new", "want", "because", "any", "these", "give", "day", "most", "us",
    "hello", "hi", "hey", "thanks", "thank", "please", "sorry", "okay", "ok", "yes",
    "yeah", "yep", "nope", "sure", "great", "awesome", "nice", "cool", "amazing", "perfect",
    "morning", "afternoon", "evening", "night", "today", "tomorrow", "yesterday", "week", "month", "always",
    "never", "sometimes", "maybe", "probably", "definitely", "actually", "really", "very", "much", "more",
    "still", "already", "again", "here", "where", "why", "before", "while", "during", "until",
    "without", "between", "through", "under", "around", "against", "something", "nothing", "everything", "anything",
    "someone", "anyone", "everyone", "nobody", "friend", "friends", "family", "home", "house", "school",
    "college", "university", "office", "phone", "mobile", "laptop", "computer", "keyboard", "screen", "internet",
    "message", "email", "call", "text", "send", "sent", "reply", "share", "copy", "paste",
    "delete", "save", "open", "close", "start", "stop", "play", "pause", "search", "find",
    "help", "need", "needs", "needed", "working", "works", "worked", "making", "made", "going",
    "went", "gone", "coming", "came", "getting", "got", "doing", "done", "saying", "said",
    "thinking", "thought", "knowing", "knew", "seeing", "saw", "seen", "taking", "took", "taken",
    "giving", "gave", "given", "looking", "looked", "trying", "tried", "asking", "asked", "telling",
    "told", "feeling", "felt", "leaving", "left", "putting", "keeping", "kept", "letting", "beginning",
    "happy", "glad", "excited", "tired", "busy", "ready", "free", "late", "early", "soon",
    "fast", "quick", "slow", "easy", "hard", "simple", "clean", "smooth", "smart", "better",
    "best", "worse", "worst", "right", "wrong", "true", "false", "real", "full", "empty",
    "android", "app", "update", "version", "release", "beta", "test", "build", "code", "rust",
    "github", "project", "feature", "settings", "clipboard", "emoji", "theme", "language", "kurdish", "english",
    "love", "hope", "wish", "miss", "wait", "waiting", "check", "checking", "watch", "watching",
    "listen", "music", "video", "photo", "picture", "movie", "game", "food", "water", "coffee",
    "dinner", "lunch", "breakfast", "weather", "rain", "sunny", "cold", "warm", "hot", "beautiful",
    "world", "life", "place", "city", "country", "travel", "trip", "drive", "walk", "run",
    "money", "price", "order", "payment", "account", "password", "login", "profile", "number", "address",
    "question", "answer", "problem", "solution", "idea", "plan", "meeting", "schedule", "reminder", "note",
    "quackboard", "sorani", "autofill", "suggestion", "gesture", "swipe", "spacebar", "backspace", "shift", "enter",
];

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn suggests_english_prefix() {
        let engine = DictionaryEngine::new();
        let res = engine.suggest("hel", "en", 3);
        assert!(res.iter().any(|w| w == "hello"));
        assert!(res.iter().any(|w| w == "help"));
    }

    #[test]
    fn suggests_kurdish_sorani_prefix() {
        let engine = DictionaryEngine::new();
        let res = engine.suggest("سڵ", "ckb", 3);
        assert_eq!(res.first().map(|s| s.as_str()), Some("سڵاو"));
    }

    #[test]
    fn learns_and_prioritizes_user_word() {
        let mut engine = DictionaryEngine::new();
        engine.learn_word("quacktastic", "en");
        let res = engine.suggest("quack", "en", 3);
        assert_eq!(res.first().map(|s| s.as_str()), Some("quacktastic"));
    }
}
