# Commakin ko Play Console par kaise upload karna hai

**Package name:** com.commakin.grammarchecker.spellcheck
**File:** `release/commakin-1.0.0.aab`

App **Accessibility Service** use karti hai, is liye Google isay dhyan se check karta hai. Neeche ke jawab app ke asal code ke mutabiq hain; inhe waise hi bharein.

## 1. App banayein
1. Play Console > Create app
2. Name: `Commakin: Grammar Checker`, English, type **App**, Free
3. Store listing `google_play.md` ya listing PDF se copy karein, images `graphics/` se

## 2. App content

| Sawal | Jawab |
|---|---|
| Privacy policy | https://sameer348.github.io/Commakin-Grammar-Checker/privacy.html |
| Ads | No |
| App access | All functionality is available without special access |
| Content rating | Utility, Productivity, Communication or Other; har sawal ka jawab **No** |
| Target audience | **13+** (13 se kam wale group select na karein) |
| News, Health, Government, Financial | No / none |
| Advertising ID | No |

## 3. Data safety
*Does your app collect or share any of the required user data types?* > **No**

App ke paas internet permission hi nahi. Kal ko ads, analytics ya internet add kiya to yeh jawab aur privacy policy dono badalne honge.

## 4. Accessibility declaration (sab se ahem)
AAB upload karne ke baad App content mein nazar aata hai.

- *Is it an accessibility tool?* > **No** (app mein `isAccessibilityTool="false"` hai)
- *Purpose* > **App functionality**
- *Data collected through it?* > **No**

Description:

> Commakin is an offline grammar and spelling checker. It uses the AccessibilityService API to read the text in the input field the user is currently typing in, show a small button beside that field, and replace the field's text when the user taps a correction. It works with any keyboard, and no other Android API can both read and correct text in other apps' fields while the user types. It skips fields marked as password, number, phone, email address or web address. The app shows a separate disclosure screen and the user must tap "I agree" before settings open. Text is processed on the device, is not stored, and the app has no INTERNET permission.

### Video (YouTube par Unlisted, 60 se 90 second)
1. App kholein, **Before you turn it on** wali screen aaram se scroll karein
2. **I agree, open settings**, phir Commakin on karein
3. Kisi chat ya notes app mein ghalat English likhein, comma nazar aaye
4. Comma tap karein, ek ghalti fix karein, text badalta hua dikhayein
5. **Pause in ...** dikhayein

## 5. Testing
**Internal testing** pehle: AAB upload karein aur WhatsApp, Gmail, Instagram, Chrome mein check karein.

**Closed testing:** agar account personal hai aur 13 November 2023 ke baad bana, to 12 testers 14 din lagataar chahiye. Phir Dashboard > Apply for production.

**Production:** Countries mein mainland China chhor kar sab.
