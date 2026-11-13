# Minimal Launcher

לאנצ'ר לאנדרואיד שהוא רק שורת חיפוש.

| מה מקלידים | מה קורה ב-Enter |
|---|---|
| (ריק) | מוצגות האפליקציות שהכי בשימוש |
| `wha` | נפתחת התוצאה הראשונה (WhatsApp) |
| `5m` · `90s` · `1h30m` · `1:30` · `10 דקות` · `טיימר 10` · `טיימר דקה` | טיימר באפליקציית השעון, בלי לפתוח אותה |
| `? שאלה` | שליחה לסוכן בענן; התשובה מוזרמת מעל השורה |
| `?` לבד | שיחה חדשה עם הסוכן |
| `:settings` / `:הגדרות` | הגדרות הסוכן (כתובת + טוקן) |

- לחיצה ארוכה על אפליקציה פותחת את מסך "פרטי האפליקציה" (משם אפשר גם להסיר).
- Back או Home על מסך הבית מנקים את השורה.
- התוצאה הטובה ביותר מופיעה הכי קרוב לשורה, וההדגשה מסמנת מה ייפתח ב-Enter.

## דירוג החיפוש
קודם התאמה מדויקת, אחר כך תחילת השם, תחילת מילה, ראשי תיבות (`gm` ← Google Maps), הכלה, ובסוף subsequence.
בין תוצאות באותה רמה מכריע מספר הפעמים שהאפליקציה נפתחה מהלאנצ'ר.
החיפוש עובד בעברית ובאנגלית, ומתעלם מניקוד ומסימנים. גם שם החבילה נבדק (בעדיפות נמוכה), כך שאפשר לכתוב באנגלית ולמצוא אפליקציה ששמה בעברית.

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

**תשובה**: כל אחד מהפורמטים האלה נתמך:
- `text/event-stream`: שורות `data:` עם טקסט גולמי או JSON (`{"delta":"…"}`, `{"text":"…"}`, `{"delta":{"text":"…"}}`, `{"choices":[{"delta":{"content":"…"}}]}`). ‏`data: [DONE]` מסיים.
- JSON: הטקסט נלקח מהשדה הראשון שקיים מבין `text` / `reply` / `response` / `answer` / `output` / `message` / `content` / `result`.
- טקסט רגיל.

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
 ├─ apps/AppRepository.kt    LauncherApps (כולל פרופיל עבודה) + האזנה להתקנות/הסרות
 ├─ apps/AppMatcher.kt       דירוג החיפוש (Kotlin טהור)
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
- [ ] פקודות נוספות באותו parser: `=2*3` מחשבון, `g …` חיפוש ברשת, `call …` אנשי קשר
- [ ] כינויים (`wa` ← WhatsApp) והסתרת אפליקציות
- [ ] כלים לסוכן: הסוכן יחזיר פעולה (`open_app`, `set_timer`) והלאנצ'ר יבצע אותה
- [ ] אייקונים קטנים ליד שמות האפליקציות (אופציונלי)
