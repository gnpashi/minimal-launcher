# Minimal

An Android launcher that is just a search bar.

Your home screen is a large clock, a short list of apps and one text field, with the keyboard already open. You type an app name, a timer, a command or a question for your own cloud agent, and press Enter. Hebrew and English work equally well, even mixed: `ווטסאפ` finds WhatsApp.

## Contents

- [What you can type](#what-you-can-type)
- [Home screen](#home-screen)
- [Search](#search)
- [The cloud agent](#the-cloud-agent)
- [Accessibility and the assist gesture](#accessibility-and-the-assist-gesture)
- [Settings](#settings)
- [Permissions and privacy](#permissions-and-privacy)
- [Build and install](#build-and-install)
- [Project layout](#project-layout)

## What you can type

| Input | Enter does |
|---|---|
| `wha`, `ווטסאפ`, `gm` | Opens the top result (here WhatsApp, or Google Maps for `gm`) |
| `5m` · `90s` · `1h30m` · `1:30` · `10 דקות` · `טיימר 10` · `timer 5` | Starts a timer in the clock app without opening it |
| `alarm 7:30` · `השכמה 6` · `שעון מעורר ב-7:15` | Sets an alarm |
| `call dan` · `חייג דני` · `התקשר לאמא` · `0521234567` | Calls right away (asks once for the call permission) |
| `sms dan` · `הודעה דני` | Opens an SMS to the contact |
| `wa dan` · `וואטסאפ אמא` · `wa 052-1234567` | Opens a WhatsApp chat, also with numbers that aren't saved |
| `nav home` · `נווט לתל אביב` | Navigation (Maps / Waze, your choice) |
| `g weather` · `חפש …` | Web search |
| `ynet.co.il` | Opens the site |
| `flashlight` · `פנס` · `wifi` · `בלוטות'` · `camera` · `battery` … | System actions: the flashlight toggles in place, the rest open the right settings screen |
| `lock` · `נעל` · `notifications` · `quick settings` · `recents` · `previous app` · `power` | System actions through the accessibility service |
| `. question` | Sends the question to your cloud agent; the answer streams in above the bar |
| `.` alone | Starts a new conversation with the agent |
| `:settings` · `:הגדרות` | Opens Minimal's settings (also: search `Minimal settings`, or long-press the clock) |
| `:hidden` · `:מוסתרות` | Lists hidden items; long-press one to bring it back |

If nothing matches, Enter searches the web for what you typed.

**Autocomplete.** A faint suggestion follows what you type (`wha` → `tsApp`, `חייג ד` → `ני`). Enter opens the top result either way, and Tab on a hardware keyboard accepts the suggestion.

**Contacts in search.** With contacts access, typing a name shows the person among the results, with icons for call, WhatsApp and SMS. The call icon dials directly. Tapping the name opens the dialer, so a stray tap never places a call.

**Long press** on an app, shortcut, action or contact opens a menu:
- **Alias**, e.g. `w` for WhatsApp. An alias typed in full always comes first.
- **Pin to home screen**.
- **Hide from search**.
- **App info** (uninstall from there) or the contact card.

Back or Home on the home screen clears the bar.

## Home screen

From top to bottom:

1. **Clock and date.** Tap the time for the clock app, the date for the calendar, and long-press the time for settings.
2. **Pinned items**, in the order you set.
3. **Most used**, filling the remaining slots automatically.
4. **Apps with notifications**, closest to the search bar, newest first, with a dot (or a count).

You can see and change all of this in Settings → *Home screen apps*: pin, reorder, remove, pick how many slots there are, see which most-used items are showing right now and how often each was opened, and keep individual apps out of the most-used fill. Removed apps stay searchable.

Gestures on empty space (optional): **swipe down** opens the notification shade, **double tap** locks the phone.

## Search

Ranking goes from best to weakest match: exact name, name prefix, word prefix, initials (`gm` → Google Maps), contains, subsequence. Among equal matches, the item you open more often wins.

**Hebrew ↔ English.** Every name is also reduced to a script-independent consonant skeleton: `WhatsApp`, `ווטסאפ` and `וואטסאפ` all become `tsp`, and `YouTube` and `יוטיוב` both become `tb`. That's why `ווטסאפ` finds WhatsApp, `youtube` finds an app labeled "יוטיוב", and `call dani` finds "דני". Accents and niqqud are ignored, and package names count as a weaker match.

When Minimal is the default launcher, app shortcuts (the items you see when long-pressing an app icon, like a pinned WhatsApp chat) are searchable too.

## The cloud agent

Minimal talks to **your existing agent** over HTTP and adapts to most APIs without an adapter. Set its URL and token in Settings → *Agent*.

### Request

```
POST <endpoint>
Authorization: Bearer <token>        (if a token is set)
Accept: text/event-stream, application/json, text/plain
Content-Type: application/json

{
  "message": "What's the weather tomorrow?",
  "conversation_id": "…",              (once the server has returned one)
  "messages": [{"role": "user" | "assistant", "content": "…"}, …],
  "client": {
    "name": "minimal-launcher", "platform": "android", "locale": "he-IL",
    "time": "2026-12-16T09:30:00+02:00", "timezone": "Asia/Jerusalem",
    "actions": ["open_app", "timer", "alarm", "call", "sms", "whatsapp", "navigate",
                "open_url", "search", "lock_screen", "notifications", "quick_settings",
                "recents", "power_menu", "previous_app"]
  },
  "screen": {"app": "WhatsApp", "package": "com.whatsapp", "text": "…"}   (only when a screen is attached)
}
```

Both the latest message and the full history are sent, so stateful and stateless agents both work. When a screen is attached, its text is also appended to `message`, so agents that ignore the `screen` field still see it.

### Response

Any of these formats works:
- **`text/event-stream`**: `data:` lines with raw text or JSON (`{"delta":"…"}`, `{"text":"…"}`, `{"delta":{"text":"…"}}`, `{"choices":[{"delta":{"content":"…"}}]}`). `data: [DONE]` ends the stream.
- **JSON**: text from the first of `text`, `reply`, `response`, `answer`, `output`, `message`, `content` or `result`.
- **Plain text**.

A conversation id is picked up from an `X-Conversation-Id` header or a `conversation_id` / `session_id` / `thread_id` field, and sent back with the next message.

### Phone actions

The agent can act on the phone by adding `actions` (or a single `action`) to a reply, including inside an SSE event:

```json
{"reply": "Timer set, opening WhatsApp",
 "actions": [{"type": "timer", "minutes": 20, "label": "Leave"},
             {"type": "open_app", "app": "WhatsApp"}]}
```

| `type` | Fields |
|---|---|
| `open_app` | `app`: any name, Hebrew or English. Resolved with the same search as the bar (aliases, shortcuts and actions like "flashlight" included). |
| `timer` | `seconds` / `minutes` / `hours`, or `duration: "5m"`; `label` |
| `alarm` | `time: "7:30"`, or `hour` + `minute`; `label` |
| `call` | `number` or `contact` (a name from your contacts) |
| `sms` | `number` / `contact`; `text` |
| `whatsapp` | `number` / `contact`; `text` (prefilled in the chat) |
| `navigate` | `place` |
| `open_url` | `url` |
| `search` | `query` |
| `lock_screen` · `notifications` · `quick_settings` · `recents` · `power_menu` · `previous_app` | No fields. Needs the accessibility service. |

Each action shows in the chat as a short line, with ✓ when it ran or an error when it didn't. Calls, SMS and WhatsApp messages from the agent only open the dialer or composer with everything filled in. Sending stays with you.

A snippet you can add to your agent's instructions:

```
When the request has client.name = "minimal-launcher", you can act on the user's phone by
adding an "actions" array to your JSON reply, e.g.
{"reply": "...", "actions": [{"type": "timer", "minutes": 20, "label": "Leave"}]}.
Supported types are listed in client.actions. Use client.time / client.timezone for relative times.
If a "screen" field is present, it is the text of the app the user is looking at.
```

The token is encrypted (AES-GCM) with an Android Keystore key that never leaves the device, and app backup is off. If you'd rather keep the token off the phone, put a small proxy in front of your agent (a Cloudflare Worker, for example) and point Minimal at the proxy.

## Accessibility and the assist gesture

Both are optional.

**Accessibility service** (Settings → Accessibility → Minimal). It adds:
- System actions: lock, notification shade, quick settings, recents, previous app, power menu. They're available from search, home gestures and the agent.
- **Ask about this screen.** Press the accessibility button (or shortcut) inside any app, and the launcher opens in agent mode with that screen's text attached to your next question. The screen is read only at that moment. Password fields are skipped, and nothing is stored.

**Assist gesture.** Set Minimal as the default digital assistant (Settings → Apps → Default apps → Digital assistant app, or search `digital assistant`). The system assist gesture (corner swipe, or long-press power on some phones) then opens a see-through chat panel over the current app, with the screen attached when the accessibility service is on. Everything typed there goes to the agent, without the `.` prefix. Tap outside to close. The conversation is shared with the home screen's agent mode and keeps streaming after the panel closes. This replaces Google Assistant / Gemini as the assistant.

On Android 13+ with a sideloaded APK, Android blocks accessibility and notification access until you allow it: App info → ⋮ → *Allow restricted settings*.

## Settings

Open with `:settings`, by searching `Minimal settings`, or by long-pressing the clock.

- **Agent:** endpoint URL and token.
- **Look:** font (Rubik, Heebo or Assistant), blur behind the agent panel, background dim, accent color from the wallpaper, dark text on light wallpapers, clock on or off.
- **Motion:** animations, haptics.
- **Home screen apps:** pinned items, fill from most used, number of slots, the current most-used list, items removed from it.
- **Home screen:** dot or count for notifications, setup rows on the home screen, auto-open keyboard.
- **Gestures:** swipe down for notifications, double tap to lock.
- **Permissions:** status of each permission, with a shortcut to grant it.

The design is monochrome with one accent color, and hierarchy comes from opacity, not color. It uses thin line icons and a single font. The fonts are variable fonts with Hebrew support, under the SIL Open Font License (see `licenses/`).

## Permissions and privacy

| Permission | Used for | When it's asked |
|---|---|---|
| Internet | Talking to your agent | Install time |
| Set alarm | Timers and alarms | Install time |
| Contacts | Contacts in search, `call` / `sms` / `wa` by name | The first time a name is needed |
| Phone calls | Direct calls from the call icon and `call …` | The first direct call (without it, the dialer opens) |
| Notification access | Ordering apps by notifications, with a dot | Settings → Permissions. Only counts notifications and never reads their content. |
| Accessibility | System actions, gestures, ask about this screen | Settings → Permissions |
| Default assistant | Assist-gesture chat panel | Settings → Permissions |

Screen text and your messages go only to the agent endpoint you configure, and only when you send a question.

## Build and install

```
./gradlew testDebugUnitTest assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. On every push to `main`, GitHub Actions runs the unit tests, builds the APK and uploads it as the `minimal-launcher-debug` artifact.

Install with `adb install app-debug.apk` (or open the APK on the phone), then pick Minimal under Settings → Apps → Default apps → Home app.

Builds are signed with a debug key that's checked into the repo (`app/debug.keystore`), so every CI build installs as an update over the previous one. That's fine for personal sideloading. For a Play Store release, switch to a private release key kept in CI secrets.

## Project layout

```
app/src/main/java/com/minimal/launcher/
├─ MainActivity.kt            Home activity (singleTask); Back / Home clear the bar
├─ AssistActivity.kt          See-through agent panel for the assist gesture
├─ SettingsActivity.kt        Settings screen
├─ LauncherViewModel.kt       Search state, Enter, results, agent conversation and actions
├─ query/                     Text → query: QueryParser, TimerParser, CommandParser, PhoneNumbers
├─ search/                    Ranking (Matcher), Hebrew/English phonetic keys, autocomplete
├─ results/                   Result rows: system actions, flashlight, contacts, WhatsApp, intents, icons
├─ apps/                      Installed apps and shortcuts, usage counts, aliases / hidden / pins
├─ agent/                     HTTP + SSE client, response and action parsing, encrypted settings, shared chat
├─ notifications/             Notification listener (counts only)
├─ system/                    Accessibility service, screen reader, global actions
├─ settings/                  Look & behavior preferences
├─ timer/                     AlarmClock timer intent
└─ ui/                        Compose UI: search screen, clock, agent panel, settings, theme, icons
```

The logic that's easy to get wrong (parsers, ranking, phonetics, completion, agent response and action parsing, phone numbers) is plain Kotlin with unit tests under `app/src/test`.
