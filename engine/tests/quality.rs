use commakin::{check, synonyms};

/// Applies the first fix of every issue, from the end so earlier offsets stay valid.
fn fixed(text: &str) -> String {
    let result = check(text, 0, "");
    let mut units: Vec<u16> = text.encode_utf16().collect();
    let mut issues = result["issues"].as_array().unwrap().clone();
    issues.sort_by_key(|i| std::cmp::Reverse(i["start"].as_u64()));
    for i in issues {
        if let Some(fix) = i["fixes"].get(0).and_then(|f| f.as_str()) {
            let (a, b) = (i["start"].as_u64().unwrap() as usize, i["end"].as_u64().unwrap() as usize);
            units.splice(a..b, fix.encode_utf16());
        }
    }
    String::from_utf16(&units).unwrap()
}

/// Prints every sample so the log shows real engine quality, not only pass or fail.
#[test]
fn report() {
    for s in [
        "She dont like apples.", "He go to school every day.", "I has a car.", "There going to the park.",
        "Your the best.", "Its a nice day.", "I could of done it.", "This is an test.", "teh cat sat on teh mat",
        "I recieved you're email yesterday.", "She is more better than him.", "We was happy.", "i am here",
        "The team are is ready.", "I look forward to meet you.", "He did not went home.", "Me and him went out.",
        "Yesterday I go to market.", "I am agree with you.", "She have two childs.", "Lets meet tomorow at 5pm.",
        "He is good in english.", "I didn't saw him.", "The informations are wrong.", "This is alot of work.",
        "I want to improve my writting skills.", "He suggested me to go.", "She is senior than me.",
        "kal main ghar ja raha hoon tum kab aoge", "Thanks yaar, see you kal.", "Meet me at the office at noon.",
    ] {
        let r = check(s, 0, "");
        println!("{:<45} | en={} | {} | {}", s, r["english"], fixed(s),
            r["issues"].as_array().unwrap().iter().map(|i| format!("{}:{}", i["kind"], i["fixes"])).collect::<Vec<_>>().join(" "));
    }
}

#[test]
fn fixes_common_mistakes() {
    assert_eq!(fixed("This is an test."), "This is a test.");
    assert_eq!(fixed("I could of done it."), "I could have done it.");
}

#[test]
fn clean_text_has_no_issues() {
    for s in ["Meet me at the office at noon.", "Thank you for your help with the report."] {
        assert_eq!(check(s, 0, "")["issues"].as_array().unwrap().len(), 0, "{s}");
    }
}

#[test]
fn offsets_are_utf16() {
    let r = check("😀 This is an test.", 0, "");
    assert_eq!(r["issues"][0]["start"], 11, "{r}");
}

#[test]
fn dialect_and_personal_words() {
    let flagged = |t: &str, d, w: &str| !check(t, d, w)["issues"].as_array().unwrap().is_empty();
    assert!(flagged("The colour is nice.", 0, ""));
    assert!(!flagged("The colour is nice.", 1, ""));
    assert!(flagged("We met Zubairwala today.", 0, ""));
    assert!(!flagged("We met Zubairwala today.", 0, "Zubairwala"));
}

#[test]
fn odd_input_is_safe() {
    for s in ["", " ", "\n\n", "😀😀", "a", "...", "\u{0}", "ہیلو دنیا", "http://a.b/c?d=e"] {
        check(s, 0, "");
    }
    check(&"This is an test. ".repeat(600), 0, "");
}

#[test]
fn finds_synonyms() {
    assert!(synonyms("Happy").len() > 3);
    assert!(synonyms("zzzzqq").is_empty());
}

#[test]
fn repeat_checks_are_quick() {
    check("Warm up.", 0, "");
    let t = std::time::Instant::now();
    check(&"She said that the results was good and we should of waited. ".repeat(20), 0, "");
    println!("1200 chars took {:?} (unoptimised unless --release)", t.elapsed());
}

#[test]
fn other_languages_are_left_alone() {
    let r = check("kal main ghar ja raha hoon tum kab aoge", 0, "");
    assert_eq!(r["english"], false, "{r}");
    assert_eq!(r["issues"].as_array().unwrap().len(), 0, "{r}");
    let mixed = check("This is an test. Acha phir milte hain kal subah.", 0, "");
    assert_eq!(mixed["english"], true);
    assert_eq!(mixed["issues"].as_array().unwrap().len(), 1, "{mixed}");
    assert_eq!(check("teh cat sat on teh mat", 0, "")["english"], true);
}
