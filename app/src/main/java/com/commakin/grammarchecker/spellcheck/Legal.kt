package com.commakin.grammarchecker.spellcheck

import android.content.Context

fun licences(context: Context): String {
    fun file(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
    return """
Commakin is built with these open source projects. Thank you to everyone who made them. They are used unmodified, and the source code of every engine library is available at crates.io under the name and version shown.

# Harper

The grammar and spelling engine (harper-core, harper-brill, harper-thesaurus). Copyright Automattic and contributors. Licensed under the Apache License, Version 2.0. The full text is further down this page.

# AndroidX and Jetpack Compose

Copyright The Android Open Source Project. Apache License, Version 2.0.

# Bricolage Grotesque

${file("OFL-Bricolage.txt")}

# Atkinson Hyperlegible Next

${file("OFL-Atkinson.txt")}

# Apache License, Version 2.0

${file("Apache-2.0.txt")}

${file("engine-licences.txt")}
""".replace("\r", "")
}

const val PRIVACY = """
Effective 30 December 2026

This policy explains how Commakin: Grammar Checker (“Commakin”) handles your information. In short: what you write stays on your phone.

# What we collect

Nothing. Commakin does not collect, transmit, sell or share any personal data. The app does not have Android’s internet permission, so it is not able to send your text or anything else to us or to anyone. There are no accounts, ads, analytics or tracking.

# Accessibility Service

If you turn on “Help in every app”, Commakin uses Android’s Accessibility Service API. It is used only to read the text in the box you are typing in so it can be checked for mistakes, to know which app and box are in use so the comma appears in the right place, and to put a correction into that box when you tap one.

It skips boxes that apps mark as password, number, phone, email address or web address. It does not read other content on your screen. The text is held in memory while it is checked, is not saved, and is not shared. The service is off until you agree inside the app and switch it on in Android settings. You can turn it off at any time in either place, or pause it for single apps.

# Spell checker and text selection

If you choose Commakin as your phone’s spell checker, or pick it from the menu for selected or shared text, Android passes that text to Commakin. It is checked on the phone and not saved.

# What is stored on your phone

Drafts you write in the app, words you add to your dictionary, suggestions you ignore (including the few words they were about), apps you pause, your settings, and daily totals of fixed mistakes. This is kept in the app’s private storage and is not included in cloud backups.

# Installed apps

Commakin can see the names of apps on your phone that have a launcher icon. It uses this only to show a readable name for an app you pause. The list is not saved or shared.

# Deleting your data

Use Settings, then “Erase everything”, to delete it all. Uninstalling the app also deletes it. We hold no copy, so there is nothing for us to delete.

# Copying and sharing

When you copy or share text from Commakin, it goes to the clipboard or the app you choose, and that app’s own policy applies.

# Children

Commakin is a general writing tool and is not directed at children under 13. It collects no data from anyone, including children.

# Changes

If this policy changes, the new version will be included in an app update with a new date.

# Contact

For questions, use the developer email address shown on Commakin’s store page.
"""

const val TERMS = """
Effective 30 December 2026

By using Commakin: Grammar Checker (“Commakin”) you agree to these terms. If you do not agree, please uninstall the app.

# What Commakin does

Commakin suggests corrections and other wording for English text. It is free to use, with no account or subscription.

# Suggestions can be wrong

Checking is automatic. It can miss mistakes and can suggest changes that do not fit what you mean. Read your text before you send it. You are responsible for what you write and share. Do not rely on Commakin alone for legal, medical, exam or other important documents.

# Fair use

You may use Commakin for personal and work writing. You may not use it to break the law or harm others. Open source parts of the app remain under their own licences, listed in Settings.

# Your writing

Your text belongs to you. Commakin gives us no rights over it and we never receive it.

# Your drafts

Drafts are stored only on your phone. If you lose the phone, erase the app’s data or uninstall it, they cannot be recovered. Keep copies of anything important.

# No warranty

Commakin is provided “as is”, without warranties of any kind, as far as the law allows. As far as the law allows, we are not liable for losses that result from using it, including from a missed or wrong correction. Nothing here limits rights that the law gives you and that cannot be waived.

# Changes

These terms may change in an app update. Continuing to use the app after an update means you accept the new terms.

# Contact

For questions, use the developer email address shown on Commakin’s store page.
"""
