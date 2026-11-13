# Minimal Launcher

לאנצ'ר לאנדרואיד שהוא רק שורת חיפוש.

| מה מקלידים | מה קורה ב-Enter |
|---|---|
| (ריק) | מוצגות האפליקציות שהכי בשימוש |
| `wha` | נפתחת התוצאה הראשונה (WhatsApp) |
| `5m` · `90s` · `1h30m` · `1:30` · `10 דקות` · `טיימר 10` · `טיימר דקה` | טיימר באפליקציית השעון, בלי לפתוח אותה |
| `. שאלה` | שליחה לסוכן בענן; התשובה מוזרמת מעל השורה, והסוכן יכול גם להפעיל את הטלפון |
| `.` לבד | שיחה חדשה עם הסוכן |
| `:hidden` / `:מוסתרות` | רשימת הפריטים המוסתרים; לחיצה ארוכה מחזירה פריט |
| `:settings` / `:הגדרות` | הגדרות הסוכן (כתובת + טוקן) |
| `חייג דני` · `התקשר לאמא` · `call dan` · `0521234567` | חייגן עם המספר (שם ← חיפוש באנשי קשר) |
| `הודעה דני` · `sms dan` | הודעת SMS |
| `נווט לתל אביב` · `nav home` | ניווט (Maps / Waze, לפי הבחירה) |
| `g מזג אוויר` · `חפש …` | חיפוש ברשת |
| `השכמה 7:30` · `alarm 6` · `שעון מעורר ב-7:15` | שעון מעורר |
| `ynet.co.il` | פתיחת האתר |
| `פנס` · `wifi` · `בלוטות'` · `מצלמה` · `סוללה` … | פעולות מערכת (פנס נדלק/נכבה ישירות, השאר פותחים את מסך ההגדרות) |

- **לחיצה ארוכה** על אפליקציה, קיצור או פעולה פותחת תפריט:
  - **כינוי**: למשל `wa` ל-WhatsApp או `ב` לבנק. כינוי שמוקלד במלואו תמיד מופיע ראשון.
  - **הסתרה מהחיפוש**.
  - **פרטי אפליקציה**: משם אפשר גם להסיר את האפליקציה.
- Back או Home על מסך הבית מנקים את השורה.
- כשהלאנצ'ר הוא ברירת המחדל, גם קיצורי אפליקציות (מה שמופיע בלחיצה ארוכה על אייקון, כמו צ'אט מוצמד בוואטסאפ) נמצאים בחיפוש.
- אם אין שום התאמה, Enter מחפש את הטקסט ברשת.
- הגישה לאנשי קשר מתבקשת רק בפעם הראשונה שכותבים `חייג <שם>`.
- התוצאה הטובה ביותר מופיעה הכי קרוב לשורה, וההדגשה מסמנת מה ייפתח ב-Enter.

## דירוג החיפוש
קודם התאמה מדויקת, אחר כך תחילת השם, תחילת מילה, ראשי תיבות (`gm` ← Google Maps), הכלה, ובסוף subsequence.
בין תוצאות באותה רמה מכריע מספר הפעמים שהאפליקציה נפתחה מהלאנצ'ר.

**עברית ↔ אנגלית:** כל שם מומר ל"שלד עיצורים" פונטי שלא תלוי בכתב (`WhatsApp`, `ווטסאפ`, `וואטסאפ` ← `tsp`; `YouTube`, `יוטיוב` ← `tb`).
לכן `ווטסאפ` מוצא את WhatsApp ו-`youtube` מוצא את "יוטיוב". אותו מנגנון עובד גם על אנשי קשר (`חייג dani` ← "דני").
החיפוש מתעלם מניקוד ומסימנים, ושם החבילה נבדק בעדיפות נמוכה.

## הסוכן בענן
הלאנצ'ר מדבר עם הסוכן הקיים שלך ב-HTTP, ומנסה להתאים את עצמו לרוב ה-APIs בלי מתאם:

**בקשה**
```
POST <endpoint>
Authorization: Bearer <token>        (אם הוגדר טוקן)
Accept: text/event-stream, application/json, text/plain
Content-Type: application/json

{
  "message": "מה מזג האוויר מחר?",
  "conversation_id": "…",            (אם השרת החזיר מזהה קודם)
  "messages": [{"role": "user"|"assistant", "content": "…"}, …]
}
```
הבקשה כוללת גם את ההודעה האחרונה וגם את כל ההיסטוריה, כך שזה עובד עם סוכן ששומר מצב בצד שלו וגם עם סוכן stateless.
לבקשה מצורף גם שדה `client`, שאומר לסוכן איפה הוא רץ ומה אפשר לבקש ממנו:
```json
"client": {"name": "minimal-launcher", "platform": "android", "locale": "he-IL",
           "time": "2026-11-13T12:30:00+02:00", "timezone": "Asia/Jerusalem",
           "actions": ["open_app", "timer", "alarm", "call", "sms", "navigate", "open_url", "search"]}
```

**תשובה**: כל אחד מהפורמטים האלה נתמך:
- `text/event-stream`: שורות `data:` עם טקסט גולמי או JSON (`{"delta":"…"}`, `{"text":"…"}`, `{"delta":{"text":"…"}}`, `{"choices":[{"delta":{"content":"…"}}]}`). ‏`data: [DONE]` מסיים.
- JSON: הטקסט נלקח מהשדה הראשון שקיים מבין `text` / `reply` / `response` / `answer` / `output` / `message` / `content` / `result`.
- טקסט רגיל.

**פעולות בטלפון:** הסוכן יכול לצרף לתשובה `actions` (או `action` בודד), גם בתוך אירוע SSE:
```json
{"reply": "שמתי טיימר ופתחתי וואטסאפ",
 "actions": [{"type": "timer", "minutes": 20, "label": "לצאת"},
             {"type": "open_app", "app": "WhatsApp"}]}
```
| `type` | שדות |
|---|---|
| `open_app` | `app`: שם חופשי, עברית או אנגלית. נמצא באותו חיפוש של השורה, כולל כינויים, קיצורים ופעולות כמו "פנס". |
| `timer` | `seconds` / `minutes` / `hours`, או `duration: "5m"`; `label` |
| `alarm` | `time: "7:30"`, או `hour` + `minute`; `label` |
| `call` | `number`, או `contact` (שם מאנשי הקשר) |
| `sms` | `number` / `contact`; `text` |
| `navigate` | `place` |
| `open_url` | `url` |
| `search` | `query` |

כל פעולה שבוצעה מופיעה בשיחה בשורה ירוקה, וכל כישלון בשורה אדומה.
שיחה ו-SMS רק פותחים את החייגן או את חלון ההודעה עם הפרטים, והשליחה עצמה נשארת בידיים שלך.

מזהה שיחה נקלט מהכותרת `X-Conversation-Id` או מהשדה `conversation_id` / `session_id` / `thread_id`, ונשלח בחזרה בהודעה הבאה.

הטוקן נשמר מוצפן (AES-GCM) במפתח של Android Keystore שלא יוצא מהמכשיר. גיבוי האפליקציה כבוי.
אם בעתיד יהיה צורך שהטוקן לא יישב על המכשיר בכלל, מציבים proxy קטן מול הסוכן (Cloudflare Worker וכדומה) ומגדירים בלאנצ'ר את כתובת ה-proxy.

## מבנה
```
app/src/main/java/com/minimal/launcher/
 ├─ MainActivity.kt          HOME activity, singleTask; Back/Home מנקים
 ├─ LauncherViewModel.kt     מצב השורה, ביצוע Enter, שיחה עם הסוכן
 ├─ query/QueryParser.kt     טקסט → Empty | Apps | Timer | Agent | Settings
 ├─ query/TimerParser.kt     "1h30m", "10 דקות", "1:30", "טיימר 5" → שניות
 ├─ query/CommandParser.kt   חייג / הודעה / נווט / חפש / השכמה / URL / מספר טלפון
 ├─ search/Matcher.kt        דירוג החיפוש (Kotlin טהור)
 ├─ search/Phonetic.kt       מפתח פונטי משותף לעברית ואנגלית
 ├─ results/                 שורות תוצאה: פעולות מערכת, פנס, אנשי קשר, פקודות
 ├─ apps/AppRepository.kt    אפליקציות + קיצורי אפליקציות, כולל פרופיל עבודה
 ├─ apps/UsageStore.kt       מונה פתיחות
 ├─ timer/TimerAction.kt     AlarmClock.ACTION_SET_TIMER
 ├─ agent/AgentClient.kt     HTTP + SSE streaming (OkHttp)
 ├─ agent/AgentResponseParser.kt
 ├─ agent/AgentSettings.kt   כתובת + טוקן מוצפן
 └─ ui/                      Compose: שורת חיפוש, רשימה, שיחה, הגדרות
```

## בנייה
```
./gradlew testDebugUnitTest assembleDebug
```
ה-APK נוצר ב-`app/build/outputs/apk/debug/`. בכל push ל-`main`, ‏GitHub Actions מריץ את הטסטים, בונה APK ומעלה אותו כ-artifact בשם `minimal-launcher-debug`.

התקנה: `adb install app-debug.apk`. אחרי זה בוחרים את הלאנצ'ר בהגדרות ← אפליקציות ← אפליקציות ברירת מחדל ← אפליקציית בית.

## המשך
- [ ] מחשבון (`=2*3`)
- [ ] דירוג לפי שעה ביום
- [ ] אייקונים קטנים ליד שמות האפליקציות (אופציונלי)
