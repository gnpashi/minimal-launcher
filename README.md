# Minimal

An Android launcher that is just a search bar.

Your home screen is a large clock, a short list of apps and one text field, with the keyboard already open. You type an app name, a timer or a command, and press Enter. Hebrew and English work equally well, even mixed: `ווטסאפ` finds WhatsApp.

## Contents

- [What you can type](#what-you-can-type)
- [Home screen](#home-screen)
- [Search](#search)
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
| `flashlight` · `פנס` | Toggles the flashlight in place |
| `wifi` · `בלוטות'` · `camera` · `battery` · `airplane` … | Opens the matching system settings screen or app |
| `:settings` · `:הגדרות` | Opens Minimal's settings (also: search `Minimal settings`, or long-press the clock) |
| `:hidden` · `:מוסתרות` | Lists hidden items; long-press one to bring it back |

If nothing matches, Enter searches the web for what you typed.

**Autocomplete.** A faint suggestion follows what you type (`wha` → `tsApp`, `חייג ד` → `ני`). Enter opens the top result either way, and Tab on a hardware keyboard accepts the suggestion.

**Contacts in search.** With contacts access, typing a name shows the person among the results, with icons for call, WhatsApp and SMS. The call icon dials directly. Tapping the name opens the dialer, so a stray tap never places a call.

**Long press** on an app, shortcut, action, contact or command opens a menu:
- **Alias**, e.g. `w` for WhatsApp. An alias typed in full always comes first.
- **Pin to home screen**.
- **Hide from search**.
- **App info** (uninstall from there) or the contact card.

Back or Home on the home screen clears the bar.

## Home screen

From top to bottom:

1. **Clock and date.** Tap the time to open the clock app, the date to open the calendar, and long-press the time for settings.
2. **Pinned items**, in the order you set.
3. **Most used**, filling the remaining slots automatically.

Both can hold apps, app shortcuts, actions (flashlight, Wi-Fi…), contacts and commands you've run, like `נווט לעבודה`, `wa אמא` or `5m`. Tapping a saved command runs it again, and saved commands also come up in search.
4. **Apps with notifications**, closest to the search bar, newest first, with a dot (or a count).

You can see and change all of this in Settings → *Home screen apps*: pin, reorder, remove, pick how many slots there are, see which most-used items are showing right now and how often each was opened, and keep individual apps out of the most-used fill. Removed apps stay searchable.

## Search

Ranking goes from best to weakest match: exact name, name prefix, word prefix, initials (`gm` → Google Maps), contains, subsequence. Among equal matches, the item you open more often wins.

**Hebrew ↔ English.** Every name is also reduced to a script-independent consonant skeleton: `WhatsApp`, `ווטסאפ` and `וואטסאפ` all become `tsp`, and `YouTube` and `יוטיוב` both become `tb`. That's why `ווטסאפ` finds WhatsApp, `youtube` finds an app labeled "יוטיוב", and `call dani` finds "דני". Accents and niqqud are ignored, and package names count as a weaker match.

When Minimal is the default launcher, app shortcuts (the items you see when long-pressing an app icon, like a pinned WhatsApp chat) are searchable too.

## Settings

Open with `:settings`, by searching `Minimal settings`, or by long-pressing the clock.

- **Look:** font (Rubik, Heebo or Assistant), background dim, accent color from the wallpaper, dark text on light wallpapers, clock on or off.
- **Motion:** animations, haptics.
- **Home screen apps:** pinned items, fill from most used, number of slots, the current most-used list, items removed from it.
- **Home screen:** dot or count for notifications, setup rows on the home screen, auto-open keyboard.
- **Permissions:** status of each permission, with a shortcut to grant it.

The design is monochrome with one accent color, and hierarchy comes from opacity, not color. It uses thin line icons and a single font. The fonts are variable fonts with Hebrew support, under the SIL Open Font License (see `licenses/`).

## Permissions and privacy

Minimal has no Internet permission: nothing you type leaves the phone. Web searches, navigation and links are handed to the apps you already use.

| Permission | Used for | When it's asked |
|---|---|---|
| Set alarm | Timers and alarms | Install time |
| Contacts | Contacts in search, `call` / `sms` / `wa` by name | The first time a name is needed |
| Phone calls | Direct calls from the call icon and `call …` | The first direct call (without it, the dialer opens) |
| Notification access | Ordering apps by notifications, with a dot | Settings → Permissions. Only counts notifications and never reads their content. |

On Android 13+ with a sideloaded APK, Android blocks notification access until you allow it: App info → ⋮ → *Allow restricted settings*.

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
├─ SettingsActivity.kt        Settings screen
├─ LauncherViewModel.kt       Search state, Enter, results, home list
├─ query/                     Text → query: QueryParser, TimerParser, CommandParser, PhoneNumbers
├─ search/                    Ranking (Matcher), Hebrew/English phonetic keys, autocomplete
├─ results/                   Result rows: system actions, flashlight, contacts, WhatsApp, intents, icons
├─ apps/                      Installed apps and shortcuts, usage counts, aliases / hidden / pins
├─ notifications/             Notification listener (counts only)
├─ settings/                  Look & behavior preferences
├─ timer/                     AlarmClock timer intent
└─ ui/                        Compose UI: search screen, clock, settings, theme, icons
```

The logic that's easy to get wrong (parsers, ranking, phonetics, completion, phone numbers) is plain Kotlin with unit tests under `app/src/test`.
