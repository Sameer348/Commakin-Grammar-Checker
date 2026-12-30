//! Extra rules for mistakes Harper misses, many of them common in South Asian English.
//! Group 1 of each pattern is the text that gets underlined and replaced.
use std::sync::LazyLock;

use harper_core::Span;
use harper_core::linting::{Lint, LintKind, Suggestion};
use regex::{Captures, Regex};

type Fix = fn(&Captures) -> Option<String>;

/// Everyday words that English dictionaries lack but chats here are full of.
pub const LOCAL_WORDS: &str = "yaar acha achha haan ji bhai baji beta jaan inshallah mashallah alhamdulillah \
subhanallah jazakallah assalamualaikum salam eid ramadan ramzan iftar sehri biryani roti chai rupees lakh crore \
kurta shalwar kameez dupatta mehndi rickshaw okay hmm haha";

/// Frequent misspellings whose right answer is not the nearest word, so the engine alone ranks them badly.
const MISSPELLINGS: &str = "definately definitely definatly definitely defiantely definitely untill until adress address \
adresses addresses happend happened suprise surprise suprised surprised wich which brocken broken studing studying \
recomend recommend reccomend recommend tommorrow tomorrow seperatly separately apparantly apparently \
arguement argument beggining beginning completly completely concious conscious dissapoint disappoint \
dissapointed disappointed grammer grammar gratefull grateful hieght height \
occassion occasion occurence occurrence peice piece persue pursue posession possession prefferred preferred \
publically publicly questionaire questionnaire rember remember restaraunt restaurant rythm rhythm shedule schedule \
sincerly sincerely speach speech strenght strength succesful successful tounge tongue unfortunatly unfortunately \
vegtable vegetable wether whether whereever wherever wonderfull wonderful";

pub fn known_misspelling(typed: &str) -> Option<String> {
    let lower = typed.to_lowercase();
    let mut pairs = MISSPELLINGS.split_whitespace();
    while let (Some(wrong), Some(right)) = (pairs.next(), pairs.next()) {
        if wrong == lower {
            let mut out = right.to_owned();
            if typed.starts_with(char::is_uppercase) {
                out[..1].make_ascii_uppercase();
            }
            return Some(out);
        }
    }
    None
}

fn ing(verb: &str) -> String {
    match verb {
        "get" => "getting".into(),
        "see" => "seeing".into(),
        v if v.ends_with('e') => format!("{}ing", &v[..v.len() - 1]),
        v => format!("{v}ing"),
    }
}

fn past(verb: &str) -> Option<&'static str> {
    Some(match verb {
        "go" | "goes" => "went",
        "come" | "comes" => "came",
        "see" | "sees" => "saw",
        "eat" | "eats" => "ate",
        "buy" | "buys" => "bought",
        "meet" | "meets" => "met",
        "do" | "does" => "did",
        "have" | "has" => "had",
        "get" | "gets" => "got",
        "give" | "gives" => "gave",
        "take" | "takes" => "took",
        "am" | "is" => "was",
        "are" => "were",
        _ => return None,
    })
}

static RULES: LazyLock<Vec<(Regex, LintKind, &'static str, Fix)>> = LazyLock::new(|| {
    use LintKind::*;
    let rules: Vec<(&str, LintKind, &str, Fix)> = vec![
        (r"\b(your)\s+(?:the|a|an|welcome|going to|not|so|very|too)\b", WordChoice,
            "“Your” shows that something belongs to you. Here you mean “you are”.", |_| Some("you're".into())),
        (r"\b(you[’']re)\s+(?:e-?mail|name|phone|number|address|house|car|message|letter|account|order|password|family|mother|father|brother|sister|friend|friends|team|job|office|report|help|reply)\b", WordChoice,
            "“You’re” means “you are”. To show that something belongs to someone, use “your”.", |_| Some("your".into())),
        (r"(?:^|[.!?,\n]\s*|\b(?:think|know|because|if|when|hope|sure)\s+)(there)\s+(?:going|coming|trying|getting|leaving|doing|waiting|working|playing)\b", WordChoice,
            "“There” points to a place. Here you mean “they are”.", |_| Some("they're".into())),
        (r"(?:^|[.!?,\n]\s*|\b(?:ok|okay|so|and|then)\s+)(lets)\s+(?:go|meet|see|do|get|make|talk|start|try|eat|have|play|watch|discuss|begin|finish|move|take|call|plan|wait|work|be|not)\b", Punctuation,
            "When you suggest doing something together, write “let’s”, short for “let us”.", |_| Some("let's".into())),
        (r"\blook(?:s|ing|ed)? forward to (meet|see|hear|work|speak|talk|receive|join|visit|get|discuss|help|learn|have)\b", Grammar,
            "After “look forward to”, use the -ing form.", |c| Some(ing(&c[1].to_lowercase()))),
        (r"\b(?:senior|junior|superior|inferior)\s+(than)\b", Usage,
            "Senior, junior, superior and inferior are followed by “to”, not “than”.", |_| Some("to".into())),
        (r"\b(discuss(?:ed|es|ing)?\s+about)\b", Usage,
            "“Discuss” already means “talk about”, so it does not need “about”.", |c| c[1].split_whitespace().next().map(Into::into)),
        (r"\b((?:return|revert|reply|repeat)(?:ed|s|ing)?\s+(?:back|again))\b", Redundancy,
            "The verb already carries this meaning, so the second word can go.",
            |c| { let mut w = c[1].split_whitespace(); let (v, x) = (w.next()?, w.next()?);
                  (v.to_lowercase().starts_with("repeat") == x.eq_ignore_ascii_case("again")).then(|| v.to_owned()) }),
        (r"\b(cope\s+up\s+with)\b", Usage, "The phrase is “cope with”.", |_| Some("cope with".into())),
        (r"\b(explain(?:ed|s)?\s+(?:me|him|her|us|them))\b", Usage,
            "You explain something “to” a person.", |c| c[1].split_once(char::is_whitespace).map(|(v, o)| format!("{v} to {}", o.trim()))),
        (r"\bsuggest(?:ed|s)?\s+((?:me|him|her|us|them|you)\s+to)\s+[a-z]+\b", Grammar,
            "“Suggest” is not followed by a person and “to”. Say “suggested that I…”.",
            |c| Some(format!("that {}", match c[1].split_whitespace().next()?.to_lowercase().as_str() {
                "me" => "I", "him" => "he", "her" => "she", "us" => "we", "them" => "they", _ => "you" }))),
        (r"\bone of (?:my|the|our|his|her|their|your) (friend|teacher|student|brother|sister|cousin|colleague|customer|client|reason|problem|book|car|member|employee)\b", Agreement,
            "“One of” is followed by a plural, because it picks one from a group.", |c| Some(format!("{}s", &c[1]))),
        (r"\bmarried\s+(with)\s+(?:a|an|my|his|her|the|him|me)\b", Usage, "You are married “to” someone.", |_| Some("to".into())),
        (r"\b((?:do|did|does|doing|done)\s+(?:a|the|many|some|this)\s+mistakes?)\b", Usage,
            "Mistakes are made, not done.",
            |c| { let (v, rest) = c[1].split_once(char::is_whitespace)?;
                  Some(format!("{} {rest}", match v.to_lowercase().as_str() { "do" => "make", "does" => "makes", "doing" => "making", _ => "made" })) }),
        (r"\b(since)\s+(?:\d+|two|three|four|five|six|seven|eight|nine|ten|many|several|a few)\s+(?:years|months|weeks|days|hours|minutes)\b(\s+ago\b)?", Usage,
            "Use “for” with a length of time and “since” with a starting point, such as “since 2020”.",
            |c| c.get(2).is_none().then(|| "for".into())),
        (r"\byesterday,?\s+(?:i|we|he|she|they|you|it)\s+(go|goes|come|comes|see|sees|eat|eats|buy|buys|meet|meets|do|does|have|has|get|gets|give|gives|take|takes|am|is|are)\b", Grammar,
            "“Yesterday” needs a verb in the past.", |c| past(&c[1].to_lowercase()).map(Into::into)),
        (r"\b(teh|hte)\b", Typo, "The letters of “the” are swapped.", |_| Some("the".into())),
        (r"\b(writting)\b", Spelling, "“Writing” has one t.", |_| Some("writing".into())),
        (r"\b(oftenly)\b", Spelling, "“Often” is already an adverb.", |_| Some("often".into())),
    ];
    rules
        .into_iter()
        .map(|(p, k, m, f)| (Regex::new(&format!("(?i){p}")).expect("valid pattern"), k, m, f))
        .collect()
});

pub fn lint(text: &str) -> Vec<Lint> {
    let mut found = Vec::new();
    for (pattern, kind, message, fix) in RULES.iter() {
        for c in pattern.captures_iter(text) {
            let (Some(target), Some(fix)) = (c.get(1), fix(&c)) else { continue };
            let mut fix: Vec<char> = fix.chars().collect();
            if target.as_str().starts_with(char::is_uppercase) {
                fix[0] = fix[0].to_ascii_uppercase();
            }
            let start = text[..target.start()].chars().count();
            found.push(Lint {
                span: Span::new(start, start + target.as_str().chars().count()),
                lint_kind: *kind,
                suggestions: vec![Suggestion::ReplaceWith(fix)],
                message: (*message).to_owned(),
                priority: 10,
            });
        }
    }
    found
}
