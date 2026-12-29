//! Thin bridge between the Harper grammar engine and the Android app. Nothing here touches the network or disk.
mod rules;

use std::panic::{AssertUnwindSafe, catch_unwind};
use std::sync::{Arc, Mutex};

use harper_core::linting::{LintGroup, LintKind, Linter, Suggestion};
use harper_core::parsers::PlainEnglish;
use harper_core::spell::{Dictionary, FstDictionary, MergedDictionary, MutableDictionary};
use harper_core::{Dialect, DictWordMetadata, Document, TokenKind, TokenStringExt, remove_overlaps};
use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use serde_json::{Value, json};

/// Building the rule set is slow, so it is kept until the dialect or the personal dictionary changes.
struct Checker {
    dialect: i32,
    words: String,
    dict: Arc<MergedDictionary>,
    rules: LintGroup,
}

static CHECKER: Mutex<Option<Checker>> = Mutex::new(None);

fn build(dialect: i32, words: &str) -> Checker {
    let mut own = MutableDictionary::new();
    own.extend_words(
        words
            .lines()
            .chain(rules::LOCAL_WORDS.split_whitespace())
            .filter(|w| !w.is_empty())
            .map(|w| (w.chars().collect::<Vec<char>>(), DictWordMetadata::default())),
    );
    let mut dict = MergedDictionary::new();
    dict.add_dictionary(FstDictionary::curated());
    dict.add_dictionary(Arc::new(own));
    let dict = Arc::new(dict);
    let variety = match dialect {
        1 => Dialect::British,
        2 => Dialect::Canadian,
        3 => Dialect::Australian,
        4 => Dialect::Indian,
        _ => Dialect::American,
    };
    Checker { dialect, words: words.to_owned(), rules: LintGroup::new_curated(dict.clone(), variety), dict }
}

/// Offsets in the result are UTF-16 units, which is what Kotlin strings and Android text fields use.
pub fn check(text: &str, dialect: i32, words: &str) -> Value {
    // A panic inside a rule poisons the lock; the checker is rebuilt in that case.
    let mut slot = CHECKER.lock().unwrap_or_else(|poisoned| {
        let mut slot = poisoned.into_inner();
        *slot = None;
        slot
    });
    CHECKER.clear_poison();
    if slot.as_ref().is_none_or(|c| c.dialect != dialect || c.words != words) {
        *slot = Some(build(dialect, words));
    }
    let checker = slot.as_mut().unwrap();
    let doc = Document::new(text, &PlainEnglish, checker.dict.as_ref());
    let mut lints = checker.rules.lint(&doc);
    let mut own = rules::lint(text);
    // One fix has to cover both problems when a flagged word also needs a capital.
    for o in &mut own {
        let capital = lints.iter().any(|l| l.lint_kind == LintKind::Capitalization && l.span.start == o.span.start);
        if let (true, Some(Suggestion::ReplaceWith(c))) = (capital, o.suggestions.first_mut()) {
            c[0] = c[0].to_ascii_uppercase();
        }
    }
    lints.retain(|l| !own.iter().any(|o| o.span.overlaps_with(l.span)));
    lints.extend(own);
    remove_overlaps(&mut lints);

    let source = doc.get_source();
    // People mix languages in chats. A sentence where most words are unknown is left alone instead of
    // being underlined from end to end.
    let (mut foreign, mut sentences) = (Vec::new(), 0);
    for sentence in doc.iter_sentences() {
        let words: Vec<_> = sentence.iter().filter(|t| matches!(t.kind, TokenKind::Word(_))).collect();
        if words.is_empty() {
            continue;
        }
        sentences += 1;
        let known = words.iter().filter(|t| checker.dict.contains_word(t.get_ch(source))).count();
        if known * 2 < words.len() {
            foreign.push(sentence[0].span.start..sentence[sentence.len() - 1].span.end);
        }
    }
    let english = sentences == 0 || foreign.len() < sentences;
    lints.retain(|l| !foreign.iter().any(|f| f.contains(&l.span.start)));

    let mut units = Vec::with_capacity(source.len() + 1);
    let mut at = 0;
    for c in source {
        units.push(at);
        at += c.len_utf16();
    }
    units.push(at);

    let issues: Vec<Value> = lints
        .iter()
        .filter(|l| l.span.start <= l.span.end && l.span.end <= source.len())
        .map(|l| {
            let original: String = source[l.span.start..l.span.end].iter().collect();
            let mut fixes: Vec<String> = Vec::new();
            for s in &l.suggestions {
                let fix = match s {
                    Suggestion::ReplaceWith(c) => c.iter().collect(),
                    Suggestion::InsertAfter(c) => original.clone() + &c.iter().collect::<String>(),
                    Suggestion::Remove => String::new(),
                };
                if fix != original && !fixes.contains(&fix) {
                    fixes.push(fix);
                }
            }
            json!({
                "start": units[l.span.start], "end": units[l.span.end],
                "kind": l.lint_kind.to_string_key(), "message": l.message, "fixes": fixes,
            })
        })
        .collect();
    json!({ "english": english, "issues": issues })
}

pub fn synonyms(word: &str) -> Vec<&'static str> {
    harper_thesaurus::thesaurus().get_synonyms_freq_sorted(&word.to_lowercase()).unwrap_or_default()
}

fn reply(env: &mut JNIEnv, work: impl FnOnce(&mut JNIEnv) -> Option<String>) -> jstring {
    // Unwinding into the JVM would kill the app, so any failure becomes null.
    let out = catch_unwind(AssertUnwindSafe(|| work(env))).ok().flatten();
    out.and_then(|s| env.new_string(s).ok()).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_commakin_grammarchecker_spellcheck_Native_check(
    mut env: JNIEnv, _: JClass, text: JString, dialect: jint, words: JString,
) -> jstring {
    reply(&mut env, |env| {
        let text: String = env.get_string(&text).ok()?.into();
        let words: String = env.get_string(&words).ok()?.into();
        Some(check(&text, dialect, &words).to_string())
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_commakin_grammarchecker_spellcheck_Native_synonyms(
    mut env: JNIEnv, _: JClass, word: JString,
) -> jstring {
    reply(&mut env, |env| {
        let word: String = env.get_string(&word).ok()?.into();
        Some(synonyms(&word).join("\n"))
    })
}
