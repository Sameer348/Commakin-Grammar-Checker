package com.commakin.grammarchecker.spellcheck

enum class Style(val label: String, val hint: String) {
    SHORTER("Shorter", "Cuts words that add nothing"),
    FORMAL("Formal", "For work, school and offices"),
    FRIENDLY("Friendly", "Relaxed, like talking"),
    CONFIDENT("Confident", "Removes hedging and apologies"),
}

private class Swap(from: String, val to: String) {
    val pattern = Regex("(?<![\\p{L}\\p{N}'’-])" + from.replace("'", "['’]").replace(" ", "\\s+") + "(?![\\p{L}\\p{N}'’-])", RegexOption.IGNORE_CASE)
}

private fun swaps(table: String) = table.trimIndent().lines().filter { it.isNotBlank() }.map { line ->
    val (from, to) = line.split(">").map { it.trim() }
    Swap(from, to)
}

private val WORDY = swaps("""
    in order to > to
    due to the fact that > because
    in spite of the fact that > although
    at this point in time > now
    at the present time > now
    in the event that > if
    for the purpose of > for
    with regard to > about
    with regards to > about
    in regard to > about
    in the near future > soon
    a large number of > many
    a number of > several
    the majority of > most
    has the ability to > can
    have the ability to > can
    is able to > can
    are able to > can
    in the process of >
    until such time as > until
    prior to > before
    subsequent to > after
    on a daily basis > daily
    on a regular basis > regularly
    in addition to this > also
    make a decision > decide
    made a decision > decided
    come to an agreement > agree
    give consideration to > consider
    each and every > every
    first and foremost > first
    as a matter of fact > in fact
    it is important to note that >
    please note that >
    needless to say >
    i would like to > I want to
    i just wanted to > I wanted to
    basically >
    actually >
    literally >
    really >
    very >
    just >
    quite >
""")

private val EXPAND = swaps("""
    can't > cannot
    won't > will not
    shan't > shall not
    don't > do not
    doesn't > does not
    didn't > did not
    isn't > is not
    aren't > are not
    wasn't > was not
    weren't > were not
    haven't > have not
    hasn't > has not
    hadn't > had not
    wouldn't > would not
    couldn't > could not
    shouldn't > should not
    mustn't > must not
    i'm > I am
    i've > I have
    i'll > I will
    you're > you are
    you've > you have
    you'll > you will
    we're > we are
    we've > we have
    we'll > we will
    they're > they are
    they've > they have
    they'll > they will
    let's > let us
    gonna > going to
    wanna > want to
    gotta > have to
    kinda > somewhat
    yeah > yes
    yep > yes
    nope > no
    ok > all right
    okay > all right
    hey > hello
    hi > hello
    thanks a lot > thank you very much
    thanks > thank you
    asap > as soon as possible
    pls > please
    plz > please
    u > you
    ur > your
    btw > by the way
    fyi > for your information
    kids > children
    a lot of > many
    lots of > many
    get in touch with > contact
    find out > learn
    sort out > resolve
    look into > investigate
    set up > arrange
    put off > postpone
    talk about > discuss
""")

private val RELAX = swaps("""
    cannot > can't
    will not > won't
    do not > don't
    does not > doesn't
    did not > didn't
    is not > isn't
    are not > aren't
    was not > wasn't
    were not > weren't
    have not > haven't
    has not > hasn't
    would not > wouldn't
    could not > couldn't
    should not > shouldn't
    i am > I'm
    i have been > I've been
    i will > I'll
    you are > you're
    you will > you'll
    we are > we're
    we will > we'll
    they are > they're
    they will > they'll
    dear > hi
    regarding > about
    therefore > so
    however > but
    furthermore > also
    additionally > also
    obtain > get
    purchase > buy
    assist > help
    assistance > help
    require > need
    requires > needs
    inform > tell
    commence > start
    sufficient > enough
    prior to > before
    kindly > please
    thank you very much > thanks so much
    thank you > thanks
    yours sincerely > take care
    sincerely > take care
""")

private val HEDGES = swaps("""
    i was wondering if you could > could you
    i am sorry to bother you but >
    i'm sorry to bother you but >
    sorry to bother you, but >
    sorry to bother you but >
    if that makes sense >
    i think that >
    i think >
    i feel like >
    i feel that >
    i believe that >
    i believe >
    i guess >
    in my opinion, >
    in my opinion >
    it seems that >
    it seems like >
    kind of >
    sort of >
    maybe >
    perhaps >
    probably >
    possibly >
    just >
    hopefully >
    i hope to > I will
    i'll try to > I will
    i will try to > I will
    i am trying to > I will
    we'll try to > we will
    we will try to > we will
    might be able to > can
""")

private fun tidy(text: String): String {
    var t = text.replace(Regex("[ \\t]{2,}"), " ").replace(Regex(" +([,.!?;:])"), "$1").replace(Regex("(?m)^[ \\t]*[,;:][ \\t]*|[ \\t]+$"), "")
    t = t.replace(Regex("([.!?])\\s*,"), "$1").replace(Regex("(?m)^ +"), "")
    // "However, x" becomes "But, x", which needs no comma.
    t = t.replace(Regex("\\b([Bb]ut|[Ss]o), "), "$1 ")
    // Only the first letter of a sentence is raised; nothing the person wrote in capitals is touched.
    return Regex("(^|[.!?]\\s+|\\n\\s*)(\\p{Ll})").replace(t) { it.groupValues[1] + it.groupValues[2].uppercase() }
}

/** Links and addresses must survive a rewrite untouched. */
private val KEEP = Regex("(?:https?://|www\\.)\\S+|\\S+@\\S+")

/** Runs on the phone with fixed phrase rules, so it can never invent facts that were not in the text. */
fun rewrite(text: String, style: Style): String {
    val rules = when (style) { Style.SHORTER -> WORDY; Style.FORMAL -> EXPAND; Style.FRIENDLY -> RELAX; Style.CONFIDENT -> HEDGES }
    fun change(part: String) = rules.fold(part) { t, s ->
        s.pattern.replace(t) { m -> if (s.to.startsWith("I")) s.to else if (m.value[0].isUpperCase() && !m.value.startsWith("I ") && !m.value.startsWith("I'")) s.to.replaceFirstChar { it.uppercase() } else s.to }
    }
    val out = StringBuilder()
    var at = 0
    for (m in KEEP.findAll(text)) { out.append(change(text.substring(at, m.range.first))).append(m.value); at = m.range.last + 1 }
    out.append(change(text.substring(at)))
    return tidy(out.toString()).trim()
}
