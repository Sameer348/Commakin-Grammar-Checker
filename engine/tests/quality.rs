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

#[test]
fn own_rules() {
    for (bad, good) in [
        ("Your the best.", "You're the best."), ("I read you're email.", "I read your email."),
        ("There going to the park.", "They're going to the park."), ("Lets meet at noon.", "Let's meet at noon."),
        ("I look forward to meet you.", "I look forward to meeting you."), ("She is senior than me.", "She is senior to me."),
        ("We discussed about the plan.", "We discussed the plan."), ("Please return back the book.", "Please return the book."),
        ("He explained me the rule.", "He explained to me the rule."), ("He suggested me to go.", "He suggested that I go."),
        ("One of my friend called.", "One of my friends called."), ("She is married with a doctor.", "She is married to a doctor."),
        ("I did a mistake.", "I made a mistake."), ("I have lived here since 5 years.", "I have lived here for 5 years."),
        ("Yesterday I go to the market.", "Yesterday I went to the market."), ("teh cat sat on teh mat.", "The cat sat on the mat."),
        ("My writting is better.", "My writing is better."),
    ] {
        assert_eq!(fixed(bad), good);
    }
}

#[test]
fn own_rules_do_not_overreach() {
    for s in [
        "Your car is outside.", "You're right about that.", "He lets go of the rope.", "I have been here since 2020.",
        "That happened five years ago.", "We look forward to the meeting.", "She is taller than me.",
        "Yesterday I went to the market.", "One of my friends called.", "He is married with two children.",
    ] {
        assert_eq!(fixed(s), s);
    }
    assert_eq!(fixed("Thanks yaar, see you soon."), "Thanks yaar, see you soon.");
}

/// The first suggestion is what "Fix all" uses, so it has to be the right one nearly every time.
#[test]
fn first_spelling_suggestion_is_right() {
    let pairs = [
        ("comming", "coming"), ("recieve", "receive"), ("beleive", "believe"), ("definately", "definitely"), ("seperate", "separate"),
        ("occured", "occurred"), ("untill", "until"), ("tommorow", "tomorrow"), ("tomorow", "tomorrow"), ("begining", "beginning"),
        ("goverment", "government"), ("enviroment", "environment"), ("neccessary", "necessary"), ("adress", "address"), ("busines", "business"),
        ("calender", "calendar"), ("collegue", "colleague"), ("commitee", "committee"), ("diffrent", "different"), ("embarass", "embarrass"),
        ("experiance", "experience"), ("familar", "familiar"), ("finaly", "finally"), ("foriegn", "foreign"), ("freind", "friend"),
        ("gaurd", "guard"), ("happend", "happened"), ("immediatly", "immediately"), ("independant", "independent"), ("intresting", "interesting"),
        ("knowlege", "knowledge"), ("libary", "library"), ("maintainance", "maintenance"), ("noticable", "noticeable"), ("oppurtunity", "opportunity"),
        ("payed", "paid"), ("posible", "possible"), ("prefered", "preferred"), ("probaly", "probably"), ("realy", "really"),
        ("refered", "referred"), ("remeber", "remember"), ("responce", "response"), ("sucess", "success"), ("suprise", "surprise"),
        ("thier", "their"), ("truely", "truly"), ("usefull", "useful"), ("wich", "which"), ("wierd", "weird"), ("writting", "writing"),
        ("yesturday", "yesterday"), ("beautifull", "beautiful"), ("becuase", "because"), ("brocken", "broken"), ("carefull", "careful"),
        ("convinient", "convenient"), ("exellent", "excellent"), ("greatful", "grateful"), ("studing", "studying"),
    ];
    let mut wrong = vec![];
    for (typed, right) in pairs {
        let r = check(&format!("They said {typed} again to everyone in the room today."), 0, "");
        let hit = r["issues"].as_array().unwrap().iter().find(|i| i["start"] == 10).cloned();
        let first = hit.as_ref().and_then(|i| i["fixes"][0].as_str()).unwrap_or("-").to_owned();
        if first != right { wrong.push(format!("{typed}: {first}, wanted {right} {}", hit.map(|i| i["fixes"].to_string()).unwrap_or_default())); }
    }
    println!("{} of {} right. Wrong: {wrong:#?}", pairs.len() - wrong.len(), pairs.len());
    assert!(wrong.len() * 10 <= pairs.len());
}

#[test]
fn crude_words_are_never_offered() {
    for s in ["I am comming home.", "This is shitt.", "He is sexi and I am hornny.", "What the fuk."] {
        let all = check(s, 0, "").to_string();
        for w in ["cumming", "\"shit\"", "\"sexy\"", "horny", "fuck"] { assert!(!all.contains(w), "{all}"); }
    }
}

/// None of these are in the misspelling table, so this measures the ranking itself.
#[test]
fn ranking_holds_on_other_words() {
    let pairs = [
        ("acheive", "achieve"), ("agian", "again"), ("alwyas", "always"), ("anwser", "answer"), ("availble", "available"), ("basicly", "basically"),
        ("bcoming", "becoming"), ("buisness", "business"), ("changable", "changeable"), ("comittee", "committee"), ("decsion", "decision"), ("discribe", "describe"),
        ("dificult", "difficult"), ("eigth", "eighth"), ("exersise", "exercise"), ("febuary", "february"), ("genarally", "generally"), ("garantee", "guarantee"),
        ("importent", "important"), ("langauge", "language"), ("medecine", "medicine"), ("naturaly", "naturally"), ("orginal", "original"), ("peopel", "people"),
        ("problm", "problem"), ("quikly", "quickly"), ("reciept", "receipt"), ("similer", "similar"), ("travling", "traveling"), ("wokring", "working"),
    ];
    let mut wrong = vec![];
    for (typed, right) in pairs {
        let r = check(&format!("They said {typed} again to everyone in the room today."), 0, "");
        let first = r["issues"].as_array().unwrap().iter().find(|i| i["start"] == 10).and_then(|i| i["fixes"][0].as_str().map(str::to_lowercase)).unwrap_or_default();
        if first != right { wrong.push(format!("{typed}: {first}, wanted {right}")); }
    }
    println!("unseen words: {} of {} right. Wrong: {wrong:?}", pairs.len() - wrong.len(), pairs.len());
    assert!(wrong.len() * 4 <= pairs.len());
}
