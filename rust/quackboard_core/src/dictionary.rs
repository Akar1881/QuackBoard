use std::collections::HashMap;

/// Fast in-memory context-aware suggestion, safe auto-correct, next-word, and learning engine
/// for Kurdish Sorani (`ckb`) and English (`en`).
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
                .map(|(i, &w)| (w, 12_000u32.saturating_sub(i as u32 * 5)))
                .collect(),
            ckb_words: CKB_CORE_WORDS
                .iter()
                .enumerate()
                .map(|(i, &w)| (w, 12_000u32.saturating_sub(i as u32 * 5)))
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

    /// Safe auto-correction on Space/punctuation:
    /// ONLY corrects explicit, high-confidence contractions & unambiguous typos
    /// (e.g. `im` -> `I'm`, `dont` -> `don't`, `teh` -> `the`, `سلاو` -> `سڵاو`).
    /// NEVER hijacks valid or unknown words via blind edit-distance (e.g. never turns `must` into `just`).
    pub fn auto_correct(&self, word: &str, lang: &str) -> Option<String> {
        let trimmed = word.trim();
        if trimmed.is_empty() {
            return None;
        }

        if lang == "ckb" {
            for &(from, to) in CKB_AUTOCORRECT {
                if trimmed == from {
                    return Some(to.to_string());
                }
            }
            if trimmed.contains('ك') || trimmed.contains('ي') {
                let normalized = trimmed.replace('ك', "ک").replace('ي', "ی");
                if normalized != trimmed {
                    return Some(normalized);
                }
            }
            return None;
        }

        let lower = trimmed.to_lowercase();
        let all_caps = trimmed.len() > 1 && trimmed.chars().all(|c| !c.is_alphabetic() || c.is_uppercase());
        let first_upper = trimmed.chars().next().map(|c| c.is_uppercase()).unwrap_or(false);

        for &(from, to) in EN_AUTOCORRECT {
            if lower == from {
                if all_caps {
                    return Some(to.to_uppercase());
                }
                if first_upper && !to.starts_with('I') {
                    return Some(format_case(to, true));
                }
                return Some(to.to_string());
            }
        }
        None
    }

    /// Returns the 3 closest, context-aware suggestions for the current word being typed.
    /// Uses `prev_word` for grammar/plural agreement (e.g. `ten` + `year` -> `years`).
    pub fn suggest_with_context(
        &self,
        prefix: &str,
        prev_word: &str,
        lang: &str,
        max_results: usize,
    ) -> Vec<String> {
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
        let expect_plural = !is_ckb && is_plural_determiner(prev_word);

        let mut scored: Vec<(String, u32)> = Vec::with_capacity(20);

        // 1. Explicit contraction/typo match (e.g. `im` -> `I'm`)
        if let Some(correction) = self.auto_correct(trimmed, lang) {
            scored.push((correction, 60_000));
        }

        // 2. Grammar/context plural boost (e.g. "ten" + "year" -> "years", "five" + "day" -> "days")
        if expect_plural && query.len() >= 2 {
            let plural_s = format!("{query}s");
            let plural_es = format!("{query}es");
            for &(word, _) in &self.en_words {
                let wl = word.to_lowercase();
                if wl == plural_s || wl == plural_es {
                    let cand = format_case(word, preserve_cap);
                    if !scored.iter().any(|(w, _)| w.eq_ignore_ascii_case(&cand)) {
                        scored.push((cand, 55_000));
                    }
                }
            }
        }

        // 3. User-learned words starting with query
        let user_map = if is_ckb { &self.user_ckb } else { &self.user_en };
        for (word, &freq) in user_map {
            if word.starts_with(&query) {
                let candidate = format_case(word, preserve_cap);
                if !scored.iter().any(|(w, _)| w == &candidate) {
                    let boost = 30_000u32.saturating_add(freq.saturating_mul(500));
                    scored.push((candidate, boost));
                }
            }
        }

        // 4. Core dictionary prefix matches (prioritizing exact & shortest/closest completions)
        let base_list = if is_ckb { &self.ckb_words } else { &self.en_words };
        for &(word, base_score) in base_list {
            let matches = if is_ckb {
                word.starts_with(&query)
            } else {
                word.to_lowercase().starts_with(&query)
            };
            if matches {
                let candidate = if !is_ckb && (word == "I" || word.starts_with("I'")) {
                    word.to_string()
                } else {
                    format_case(word, preserve_cap)
                };
                if !scored.iter().any(|(w, _)| w == &candidate) {
                    let extra_len = word.chars().count().saturating_sub(query.chars().count()) as u32;
                    let exact_bonus = if extra_len == 0 { 10_000 } else { 0 };
                    let closeness_bonus = 4_000u32.saturating_sub(extra_len.saturating_mul(600));
                    let plural_bonus = if expect_plural && word.ends_with('s') { 8_000 } else { 0 };
                    let total = base_score
                        .saturating_add(exact_bonus)
                        .saturating_add(closeness_bonus)
                        .saturating_add(plural_bonus);
                    scored.push((candidate, total));
                }
            }
        }

        // 5. Optional typo suggestions ONLY if fewer than max_results prefix matches exist
        if scored.len() < max_results && query.chars().count() >= 3 {
            for &(word, score) in base_list {
                let cmp_word = if is_ckb { word.to_string() } else { word.to_lowercase() };
                if is_edit_distance_one(&query, &cmp_word) {
                    let candidate = format_case(word, preserve_cap);
                    if !scored.iter().any(|(w, _)| w == &candidate) {
                        scored.push((candidate, score / 4));
                    }
                }
            }
        }

        scored.sort_by(|a, b| b.1.cmp(&a.1).then_with(|| a.0.len().cmp(&b.0.len())));
        scored.into_iter().take(max_results).map(|(w, _)| w).collect()
    }

    /// Gboard-style next-word suggestions shown right after a space.
    pub fn next_word(&self, prev_word: &str, lang: &str, max_results: usize) -> Vec<String> {
        let trimmed = prev_word.trim();
        if trimmed.is_empty() || max_results == 0 {
            return Vec::new();
        }
        if lang == "ckb" {
            for &(w, nexts) in CKB_BIGRAMS {
                if trimmed == w {
                    return nexts.iter().take(max_results).map(|&s| s.to_string()).collect();
                }
            }
            return Vec::new();
        }
        let lower = trimmed.to_lowercase();
        for &(w, nexts) in EN_BIGRAMS {
            if lower == w {
                return nexts.iter().take(max_results).map(|&s| s.to_string()).collect();
            }
        }
        Vec::new()
    }
}

fn is_plural_determiner(prev_word: &str) -> bool {
    let p = prev_word.trim().to_lowercase();
    if p.is_empty() {
        return false;
    }
    if let Ok(n) = p.parse::<i64>() {
        return n != 1 && n != -1;
    }
    matches!(
        p.as_str(),
        "two" | "three" | "four" | "five" | "six" | "seven" | "eight" | "nine" | "ten"
            | "eleven" | "twelve" | "fifteen" | "twenty" | "thirty" | "fifty" | "hundred"
            | "many" | "few" | "several" | "multiple" | "couple" | "both" | "these" | "those"
    )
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

/// Unambiguous English contractions & typos ONLY (never hijacks valid words like `must`)
const EN_AUTOCORRECT: &[(&str, &str)] = &[
    ("i", "I"),
    ("im", "I'm"),
    ("ive", "I've"),
    ("id", "I'd"),
    ("ill", "I'll"),
    ("dont", "don't"),
    ("cant", "can't"),
    ("wont", "won't"),
    ("didnt", "didn't"),
    ("doesnt", "doesn't"),
    ("isnt", "isn't"),
    ("arent", "aren't"),
    ("wasnt", "wasn't"),
    ("werent", "weren't"),
    ("hasnt", "hasn't"),
    ("havent", "haven't"),
    ("hadnt", "hadn't"),
    ("wouldnt", "wouldn't"),
    ("couldnt", "couldn't"),
    ("shouldnt", "shouldn't"),
    ("youre", "you're"),
    ("youve", "you've"),
    ("youll", "you'll"),
    ("youd", "you'd"),
    ("hes", "he's"),
    ("shes", "she's"),
    ("theyre", "they're"),
    ("theyve", "they've"),
    ("theyll", "they'll"),
    ("weve", "we've"),
    ("thats", "that's"),
    ("whats", "what's"),
    ("whos", "who's"),
    ("wheres", "where's"),
    ("heres", "here's"),
    ("theres", "there's"),
    ("lets", "let's"),
    ("aint", "ain't"),
    ("teh", "the"),
    ("taht", "that"),
    ("waht", "what"),
    ("becuase", "because"),
    ("recieve", "receive"),
    ("definately", "definitely"),
    ("seperate", "separate"),
    ("thier", "their"),
    ("freind", "friend"),
    ("tommorow", "tomorrow"),
    ("wierd", "weird"),
    ("untill", "until"),
    ("occured", "occurred"),
    ("alot", "a lot"),
];

const CKB_AUTOCORRECT: &[(&str, &str)] = &[
    ("سلاو", "سڵاو"),
    ("چوني", "چۆنی"),
    ("چونیت", "چۆنیت"),
    ("باشه", "باشە"),
    ("زور", "زۆر"),
    ("كوردستان", "کوردستان"),
    ("كوردی", "کوردی"),
    ("كورد", "کورد"),
    ("بەلی", "بەڵێ"),
    ("نەخیر", "نەخێر"),
    ("هەولیر", "هەولێر"),
    ("سلیمانی", "سلێمانی"),
    ("دهوك", "دهۆک"),
    ("كەركووك", "کەرکووک"),
    ("ئەمرو", "ئەمڕۆ"),
    ("روژ", "ڕۆژ"),
    ("خوشم", "خۆشم"),
    ("خوشەویست", "خۆشەویست"),
    ("هاوری", "هاوڕێ"),
];

const EN_BIGRAMS: &[(&str, &[&str])] = &[
    ("i'm", &["good", "here", "not"]),
    ("i", &["am", "think", "want"]),
    ("how", &["are", "much", "about"]),
    ("are", &["you", "we", "they"]),
    ("thank", &["you", "god", "goodness"]),
    ("good", &["morning", "night", "job"]),
    ("see", &["you", "if", "what"]),
    ("what", &["are", "is", "do"]),
    ("where", &["are", "is", "did"]),
    ("can", &["you", "I", "we"]),
    ("must", &["be", "have", "do"]),
    ("years", &["old", "ago", "later"]),
    ("ten", &["years", "days", "minutes"]),
    ("do", &["you", "not", "it"]),
    ("don't", &["know", "worry", "think"]),
    ("let's", &["go", "do", "see"]),
    ("that's", &["great", "good", "true"]),
    ("it's", &["okay", "good", "not"]),
];

const CKB_BIGRAMS: &[(&str, &[&str])] = &[
    ("سڵاو", &["چۆنی", "برام", "هاوڕێ"]),
    ("چۆنی", &["باشی", "برام", "هاوڕێ"]),
    ("زۆر", &["سوپاس", "باشە", "جوانە"]),
    ("بەیانیت", &["باش", "خۆش", "پیرۆز"]),
    ("شەوت", &["شاد", "باش", "خۆش"]),
    ("سوپاس", &["بۆ", "زۆر", "برام"]),
    ("من", &["باشم", "لە", "دەمەوێت"]),
    ("تۆ", &["چۆنی", "باشی", "لەکوێی"]),
    ("دەست", &["خۆش", "ت", "کانت"]),
];

/// High-frequency Kurdish Sorani (Central Kurdish) dictionary
const CKB_CORE_WORDS: &[&str] = &[
    "سڵاو", "چۆنی", "چۆنیت", "باشم", "باشی", "باشە", "باشترین", "سوپاس", "زۆر", "زۆرباشە",
    "کوردستان", "کوردی", "کورد", "هەولێر", "سلێمانی", "دهۆک", "کەرکووک", "هەڵەبجە",
    "بەڵێ", "نەخێر", "نا", "بەڕاستی", "بێگومان", "تکایە", "ببورە", "خۆشحاڵم",
    "خۆشم", "خۆشەویست", "خۆشەویستی", "هاوڕێ", "هاوڕێم", "برا", "برام", "خوشک",
    "دایک", "باوک", "ماڵ", "ماڵەوە", "کار", "کارکردن", "قوتابخانە", "زانکۆ",
    "کتێب", "قەڵەم", "مۆبایل", "کۆمپیوتەر", "ئینتەرنێت", "تەختەکلیل", "ئەپڵیکەیشن",
    "ئەمڕۆ", "دوێنێ", "سبەی", "ئێستا", "دواتر", "کاتژمێر", "ڕۆژ", "شەو", "بەیانی",
    "ئێوارە", "هەفتە", "مانگ", "ساڵ", "کات", "دەقیقە", "چرکە",
    "بەیانیت", "شەوت", "ئێوارەت", "ڕۆژت", "بەخێربێیت", "بەخێربێن", "بەخێر", "شاد",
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
    "جوان", "جوانە", "ناشرین", "گەورە", "بچووک", "درێژ", "کورت", "نوێ", "کۆن",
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

/// Expanded English everyday dictionary (~600+ words including modals, numbers, plurals, tenses)
const EN_CORE_WORDS: &[&str] = &[
    "the", "be", "to", "of", "and", "a", "in", "that", "have", "I",
    "I'm", "I've", "I'll", "I'd", "don't", "can't", "won't", "didn't", "doesn't", "isn't",
    "aren't", "wasn't", "weren't", "hasn't", "haven't", "wouldn't", "couldn't", "shouldn't",
    "you're", "you've", "you'll", "they're", "we're", "he's", "she's", "it's", "that's", "what's", "let's",
    "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
    "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
    "or", "an", "will", "my", "one", "all", "would", "there", "their", "what",
    "so", "up", "out", "if", "about", "who", "get", "which", "go", "me",
    "when", "make", "can", "like", "time", "times", "no", "just", "must", "should", "could", "might", "may", "shall",
    "him", "know", "take", "people", "into", "year", "years", "yearly", "your", "good",
    "some", "them", "see", "other", "others", "than", "then", "now", "look", "only",
    "come", "its", "over", "think", "also", "back", "after", "use", "used", "using",
    "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
    "fifteen", "twenty", "thirty", "fifty", "hundred", "thousand", "million", "billion",
    "how", "our", "work", "first", "second", "third", "well", "way", "ways", "even",
    "new", "want", "wants", "wanted", "because", "any", "these", "those", "give", "day", "days",
    "most", "us", "am", "is", "are", "was", "were", "been", "being", "has", "had", "does", "did",
    "month", "months", "week", "weeks", "hour", "hours", "minute", "minutes", "seconds", "ago", "old", "older", "oldest",
    "important", "imagine", "image", "images", "immediately", "improve", "impossible", "impact", "import",
    "hello", "hi", "hey", "thanks", "thank", "please", "sorry", "okay", "ok", "yes",
    "yeah", "yep", "nope", "sure", "great", "awesome", "nice", "cool", "amazing", "perfect",
    "morning", "afternoon", "evening", "night", "nights", "today", "tomorrow", "yesterday", "always",
    "never", "sometimes", "often", "usually", "maybe", "probably", "definitely", "actually", "really", "very",
    "much", "more", "many", "few", "several", "both", "every", "each", "either", "neither",
    "still", "already", "again", "here", "where", "why", "before", "while", "during", "until",
    "without", "between", "through", "under", "around", "against", "something", "nothing", "everything", "anything",
    "someone", "anyone", "everyone", "nobody", "somebody", "anybody", "everybody",
    "thing", "things", "stuff", "part", "parts", "point", "points", "fact", "facts", "reason", "reasons",
    "friend", "friends", "family", "mother", "father", "mom", "dad", "brother", "sister", "son", "daughter",
    "home", "house", "houses", "room", "rooms", "school", "college", "university", "office", "class",
    "phone", "phones", "mobile", "laptop", "computer", "keyboard", "screen", "internet", "wifi", "battery",
    "message", "messages", "email", "emails", "call", "calls", "called", "text", "texts", "send", "sent", "sending",
    "reply", "share", "copy", "paste", "delete", "save", "saved", "open", "close", "closed",
    "start", "started", "starting", "stop", "stopped", "finish", "finished", "play", "played", "playing",
    "pause", "search", "find", "found", "help", "helped", "helping", "need", "needs", "needed",
    "working", "works", "worked", "making", "made", "going", "went", "gone", "coming", "came",
    "getting", "got", "doing", "done", "saying", "said", "thinking", "thought", "knowing", "knew",
    "seeing", "saw", "seen", "taking", "took", "taken", "giving", "gave", "given", "looking", "looked",
    "trying", "tried", "try", "asking", "asked", "ask", "telling", "told", "tell", "feeling", "felt", "feel",
    "leaving", "left", "leave", "putting", "put", "keeping", "kept", "keep", "letting", "let",
    "begin", "began", "beginning", "believe", "understand", "understood", "remember", "forget", "forgot",
    "change", "changed", "changing", "follow", "learn", "learned", "learning", "teach", "study", "read", "reading",
    "write", "writing", "wrote", "written", "speak", "spoke", "talk", "talking", "talked", "hear", "heard",
    "eat", "eating", "ate", "drink", "drinking", "sleep", "sleeping", "slept", "wake", "buy", "bought",
    "sell", "sold", "pay", "paid", "spend", "spent", "move", "moved", "stay", "stayed", "live", "lived", "living",
    "build", "built", "create", "created", "fix", "fixed", "fixing", "break", "broke", "broken",
    "happy", "glad", "excited", "tired", "busy", "ready", "free", "late", "early", "soon",
    "fast", "quick", "quickly", "slow", "slowly", "easy", "easily", "hard", "simple", "clean", "smooth", "smart",
    "better", "best", "worse", "worst", "right", "wrong", "true", "false", "real", "really", "full", "empty",
    "big", "bigger", "biggest", "small", "smaller", "large", "huge", "little", "long", "longer", "short", "high", "low",
    "young", "strong", "weak", "safe", "loud", "quiet", "same", "different", "special", "normal", "possible",
    "android", "app", "apps", "update", "updated", "version", "release", "beta", "test", "testing", "build", "code", "rust",
    "github", "project", "feature", "features", "settings", "clipboard", "emoji", "emojis", "theme", "language", "kurdish", "english",
    "love", "loved", "loving", "hate", "hope", "wish", "miss", "missed", "wait", "waiting", "check", "checking",
    "watch", "watching", "listen", "listening", "music", "video", "videos", "photo", "photos", "picture", "pictures",
    "movie", "movies", "game", "games", "food", "water", "coffee", "tea", "dinner", "lunch", "breakfast",
    "weather", "rain", "sunny", "cold", "warm", "hot", "beautiful", "pretty", "funny", "serious", "interesting",
    "world", "life", "place", "places", "city", "cities", "country", "countries", "travel", "trip", "drive", "walk", "run",
    "money", "price", "order", "payment", "account", "password", "login", "profile", "number", "numbers", "address",
    "question", "questions", "answer", "answers", "problem", "problems", "solution", "idea", "ideas", "plan", "plans",
    "meeting", "schedule", "reminder", "note", "notes", "word", "words", "letter", "letters", "sentence",
    "quackboard", "sorani", "autofill", "suggestion", "suggestions", "gesture", "gestures", "swipe", "spacebar", "backspace", "shift", "enter",
];

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn autocorrects_only_unambiguous_contractions_and_never_hijacks_must() {
        let engine = DictionaryEngine::new();
        assert_eq!(engine.auto_correct("im", "en").as_deref(), Some("I'm"));
        assert_eq!(engine.auto_correct("dont", "en").as_deref(), Some("don't"));
        assert_eq!(engine.auto_correct("i", "en").as_deref(), Some("I"));
        assert_eq!(engine.auto_correct("سلاو", "ckb").as_deref(), Some("سڵاو"));
        // Must NEVER turn "must" into "just" or hijack unknown words!
        assert_eq!(engine.auto_correct("must", "en"), None);
        assert_eq!(engine.auto_correct("dust", "en"), None);
    }

    #[test]
    fn suggests_plural_years_after_ten() {
        let engine = DictionaryEngine::new();
        let res = engine.suggest_with_context("year", "ten", "en", 3);
        assert_eq!(res.first().map(|s| s.as_str()), Some("years"));
        assert!(res.iter().any(|w| w == "year"));
    }

    #[test]
    fn suggests_im_as_top_candidate() {
        let engine = DictionaryEngine::new();
        let res = engine.suggest_with_context("im", "", "en", 3);
        assert_eq!(res.first().map(|s| s.as_str()), Some("I'm"));
        assert!(res.len() >= 2);
    }

    #[test]
    fn predicts_next_words() {
        let engine = DictionaryEngine::new();
        assert_eq!(engine.next_word("I'm", "en", 3), vec!["good", "here", "not"]);
        assert_eq!(engine.next_word("سڵاو", "ckb", 3), vec!["چۆنی", "برام", "هاوڕێ"]);
    }

    #[test]
    fn suggests_kurdish_sorani_prefix() {
        let engine = DictionaryEngine::new();
        let res = engine.suggest_with_context("سڵ", "", "ckb", 3);
        assert_eq!(res.first().map(|s| s.as_str()), Some("سڵاو"));
    }

    #[test]
    fn learns_and_prioritizes_user_word() {
        let mut engine = DictionaryEngine::new();
        engine.learn_word("quacktastic", "en");
        let res = engine.suggest_with_context("quack", "", "en", 3);
        assert_eq!(res.first().map(|s| s.as_str()), Some("quacktastic"));
    }
}
