# Vega: new features and how to use them

The name below is "Vega" because that is the default. Whatever name you type in the Settings name box is the name she
answers to (spellings and mispronunciations are matched automatically).

---------------------------------------------------------------------------------------------------

## 1. Inactive mode (she only wakes when you call her name)

| You say                                              | What happens |
|------------------------------------------------------|--------------|
| "inactive"  (also: "go inactive", "be inactive", "inactive mode", "deactivate", "stand by", "silent", "sleep") | She says she is inactive, then **hears everything but answers nothing**. No replies, no popups, no commands run. |
| "Vega"  (or "Hey Vega" / "Ok Vega")      | An instant **"hmm?"** sound plays, she becomes active and listens. |
| "Vega open YouTube" (name + command in one go)   | "hmm", she wakes and runs the command straight away. |

Good to know
- Inactive is **remembered**: if you close the app or restart the phone she is still inactive until you say her name.
- Typing a command in the app also wakes her.
- The "hmm" is a short synthesized sound, so it plays in a few milliseconds with no internet.
- A ringing phone call is still handled ("answer" / "reject") so you do not miss calls.

---------------------------------------------------------------------------------------------------

## 2. Autopilot (she carries a whole task through by herself)

Autopilot was already in your project (screen agent with longer runs and fewer questions). I added one more way to turn it on.

1. Say: **"Vega, start autopilot"** (or just **"autopilot"**, "autopilot on", "turn on autopilot").
2. She answers "Autopilot is on" and keeps listening.
3. Tell her the goal, for example:
   - "Open YouTube and play lofi music"
   - "Open Chrome, search the weather in Hyderabad and read it to me"
   - "Open WhatsApp and find my chat with Ravi"
4. She reads the screen, taps, types and scrolls step by step until the goal is done.
5. To stop at any time say **"stop autopilot"** (or "autopilot off"). Saying "stop" also cancels the running task.

Safety: she stops and asks you before payments, deleting, sending or posting, and she never types passwords or
operates payment / banking apps. Needs Accessibility turned on and a Gemini key in Settings.

---------------------------------------------------------------------------------------------------

## 3. Draw, Circle and Ask anything (screen overlay)

### Open it (any one of these)
- Voice: **"Vega, circle to search"**, **"draw on screen"**, **"ask anything"**, **"ask about this screen"**
- Voice with the question in one sentence: **"Vega, circle this and tell me what it is"**
- Quick Settings: swipe down, edit tiles, add **"Draw and Ask"**, then tap it whenever you want

The screen is captured first, then a layer appears on top of it.

### The layer
Top bar: **⭕ Circle**, **✏️ Draw**, **↩ Undo**, **🗑 Clear**, **✕ Close** (the Back button also closes it).
Bottom: the **Ask anything about this...** box and the **➤** send button.

### Circle mode (default, like Circle to Search)
1. Draw a loop around something with your finger: a product, a word, a photo, a plant, a place.
2. Everything outside the loop dims, and the answer arrives right away at the bottom.
3. If you typed a question first (or said it in the voice command) that question is used, otherwise she explains what it is.

### Draw mode (scribble, underline, arrows)
1. Tap **✏️ Draw**.
2. Mark anything: underline a line of text, draw an arrow, circle several things.
3. Type your question in the box (for example "what does this word mean?") and tap **➤**.

### After the answer
- Tap **🔊 Read aloud** to hear it.
- Type another question and tap ➤ to ask more about the same marks.
- **↩** removes the last mark, **🗑** clears everything, **✕** closes the overlay.

### What you need
- "Display over other apps" permission (she opens the settings page if it is missing)
- Accessibility turned on (used only to take the screenshot)
- Android 11 or newer (needed for screenshots) and a Gemini key in Settings
- It never works in payment or banking apps.
- Only when you ask: the marked screenshot is sent to Gemini to get the answer.

---------------------------------------------------------------------------------------------------

## If Accessibility is ON but nothing works

1. **After installing an update, always switch Accessibility OFF and ON once.** Android keeps the toggle showing ON but does
   not reconnect the service after an app update. This is the most common cause. Settings > Accessibility > Vega > OFF, then ON.
2. Android 13 or newer and the toggle is greyed out: open Settings > Apps > Vega > three-dot menu > **Allow restricted settings**, then turn Accessibility on.
3. Also allow **Display over other apps** for Vega (Draw and Ask and the pop-up need it).
4. Draw and Ask now tells you exactly what is wrong in a message on screen:
   - "Accessibility shows ON but is not connected": do step 1.
   - "Turn on Vega in Accessibility settings": it also opens that page for you.
   - "Android allows one screenshot per second": wait a moment and try again (she also retries once by herself).
   - "I don't capture payment or banking apps" or "This screen is protected": expected, it is blocked on purpose.
5. Phone must be Android 11 or newer for Draw and Ask screenshots.

---------------------------------------------------------------------------------------------------

## Popup orb: glass bubble

The popup orb (small floating bubble and the popup card) is now a shiny glass sphere. It follows her state:
blue = idle, aqua = listening, violet = thinking, pink = speaking. It breathes, shows a ripple ring while listening or
speaking, and swirls faster while thinking. Tap works as before. The bottom tab bar centre button and the Gemini-style pill use the very same orb. The old dark socket, coloured ring and spinning rim are gone everywhere: it is only the glass sphere. The big orb in the middle of the home screen is unchanged.
Code: ui/components/GlassBubbleOrb.kt (used in NexaOverlayComponents.kt).

---------------------------------------------------------------------------------------------------

## What was changed in the code

| File | Change |
|------|--------|
| service/InactiveMode.kt | NEW: remembers inactive / active across restarts |
| ai/AiEngineRouter.kt | "inactive", "deactivate", "stand by" and friends added to the sleep command |
| ui/viewmodel/RiyaViewModel.kt | inactive saved/cleared, wakes on the name, draw/circle voice command, "autopilot" phrase |
| ai/DrawAskCommand.kt | NEW: voice triggers for the overlay |
| service/DrawAskOverlayService.kt | NEW: the circle / draw / ask-anything overlay and the Gemini call |
| service/DrawAskTileService.kt | NEW: Quick Settings tile "Draw and Ask" |
| service/NexaAccessibilityService.kt | NEW: screenshotBitmap() and closeShade() |
| ui/components/GlassBubbleOrb.kt | NEW: glass bubble orb for the popup |
| ui/components/NexaOverlayComponents.kt | popup now uses GlassBubbleOrb |
| AndroidManifest.xml | declares the overlay service and the tile |
| test/.../InactiveAndDrawAskTest.kt | NEW: unit tests for the new voice commands |

IMPORTANT: these changes were written without being able to compile the project here. Build it with your GitHub Actions
workflow (see BUILD_APK.md). If the build shows a red error, copy the error text and send it to me and I will fix it.

---------------------------------------------------------------------------------------------------

# Build the Meghana APK on GitHub (no PC needed)

1. Create a new GitHub repository (private is fine).
2. Upload EVERYTHING in this folder, including the hidden .github folder, gradle folder, gradle.properties,
   app folder, build.gradle.kts and settings.gradle.kts. (Easiest: on a PC, unzip and drag all files into the repo page;
   or push with git.)
3. Open the Actions tab > "Build Meghana APK" > Run workflow.
4. After about 5-10 minutes, open the finished run and download "Meghana-debug-apk". Unzip it and install app-debug.apk.
5. If the run fails, download "build-reports" from the same page, or copy the red error text and send it to Claude.

Notes
- This folder includes the AndroidManifest.xml (services, receivers, Quick Settings tile and permissions are already declared).
- Phone calls: "answer/end call, speaker, mute" only work if Meghana is set as the default phone app.


---------------------------------------------------------------------------------------------------

## Wake answer: "Yes"

When her name is heard she now answers "Yes" (sound, pop-up text and greeting) instead of "Hmm". The spoken "Yes" is made once by
the phone's own text-to-speech the first time the app starts and kept in the app cache, so it plays instantly afterwards.
Until it is ready (first start only) the old soft hum plays. The microphone opens right after the "Yes" ends.
Calling her softly: the wake engine now keeps 0.6 s (was 0.3 s) of sound from before your voice, so a quiet start of the name is not lost.
If she answers only sometimes: check Settings > "Only my voice". A voice that scores below the limit is ignored on purpose, so turn it
off, or enroll your voice again in a quiet room.

---------------------------------------------------------------------------------------------------

## Calling a contact by name

If she says she can't find anyone: Settings > Apps > this app > Permissions > Contacts must be ON (she now opens that page for you
and says so when it is off). Contact names are now matched by sound as well as by spelling, so "Dwarka", "Dwaraka" and "Dvaraka"
all find the same contact, and words like "please" or "call" are ignored. Names saved only in Telugu letters cannot be matched
with English speech: save the contact with an English spelling too, or say the name in the same script.

---------------------------------------------------------------------------------------------------

## Autopilot: faster, and no more false "offline"

- An autopilot goal ("open YouTube and play lofi, then like it") now goes straight to the screen agent. Before, the first autopilot
  goal could go through a slow planning call and then lose its way after the first step.
- The internet check no longer says "offline" for a moment when Android switches networks or another app opens.
  If the AI service is really busy or the key is wrong, she now says that instead of "offline".
- Each step reuses the same connection to the AI (no new handshake per step), waits less for the screen to settle, and waits
  longer before retrying when the service is busy.
- Needs: Accessibility ON for the app, a Gemini key saved, and a phone with a steady connection. On the free Gemini plan, long
  runs can hit its per-minute limit; she pauses and retries, and says so if it stays busy.

---------------------------------------------------------------------------------------------------

## Autopilot: much faster execution

- "Open YouTube and search lofi", "search lofi on YouTube", the same for Chrome, Maps, Spotify, YouTube Music and Play Store:
  she jumps straight to the results page in one move. Before, this took 3 to 4 round trips to the AI (open, tap search, type, submit).
- Each AI reply can now carry up to 6 actions for the same screen (was 4), and a typed search can be submitted in the same batch.
- Shorter AI prompts and replies (less text sent, fewer words back), and the secure connection to Gemini is opened while she is
  still reading the first screen.
- Smaller pauses between actions (40 ms instead of 90 ms) and a shorter wait for the screen to settle (almost none after typing).

---------------------------------------------------------------------------------------------------

## Languages: Telugu (default), Hindi, English

- Telugu is the default. On the first start of this version the app sets Telugu once, even on an older install; after that your own
  choice is kept.
- Say "switch to English", "switch to Hindi" or "switch to Telugu". Other ways work too: "english mein bolo", "hindi lo matladu",
  "अंग्रेजी में बोलो", "हिंदी में बात करो", "ఇంగ్లీష్ లో మాట్లాడు", "తెలుగులో మాట్లాడు". She confirms in that language and listens in it from then on.
- Settings > Language has three buttons: తెలుగు, हिन्दी, English.
- Hindi commands in Hindi words work for the common ones: "यूट्यूब खोलो", "रवि को कॉल करो", "वापस जाओ", "आवाज़ बढ़ाओ", "टॉर्च चालू करो".
- Spoken answers use the right voice for the script of the answer (Telugu, Hindi or Indian English). Install the Telugu and Hindi voices in
  Android Settings > Text-to-speech if she sounds wrong, and download the offline speech pack for each language in Settings > Offline Voices.
- Not on the keyword/wake detector: the wake name itself is still matched by its sound, whichever language is chosen.

---------------------------------------------------------------------------------------------------

## WhatsApp, one spoken step at a time

While WhatsApp is on screen, each step works by itself, and she keeps listening between steps (no wake name needed):

1. "open WhatsApp"
2. "search for dwaraka"        (types the name in WhatsApp's search box)
3. "send message hi"          (opens the matching chat from the search results, types hi, taps Send)
4. "send message ela unnavu"  (the chat is open now, so she types it and taps Send)

Also: "open the first chat", "open chat with dwaraka", "type <text>", "reply <text>". She says "Sent." after each send.
She only opens a chat for you right after a search; if no chat is open and you did not search, she asks you to open one first,
so a message can never go to a random chat. "send hi to dwaraka on WhatsApp" still works in one go.
Needs Accessibility ON. The message is sent exactly as she hears it (in Telugu mode, Telugu words may come as Telugu letters).

---------------------------------------------------------------------------------------------------

## Only my voice (Siri + Alexa + Google style)

Tap **Enroll** on Home (or switch "Only my voice" on). A popup shows the commands you can use, then records 8 wake
phrases, 3 short commands and finishes with a test that shows your **match score**.

| Idea from | What it does here |
|-----------|-------------------|
| Siri      | The wake phrase is matched to your voiceprint, and your voiceprint keeps learning from confident matches. |
| Alexa     | Every spoken command is checked against your voice, not only the wake word. A different voice is ignored. |
| Google    | Calls, messages, payments, deleting, autopilot and reading your messages need a confident match, otherwise she asks you to confirm ("Say Hey <name> and ask again"). |

- Home shows the last check: **Recognized you / Maybe you / Another voice ignored**, with a strength bar.
- Tapping the orb or typing always works (you are holding the phone).
- Two misses in a row: she says "I couldn't match your voice, say it once more closer, or tap the orb."
- Command check: the app is the only recorder. It records the microphone itself and gives the same audio to the speech
  recognizer (Android 13+), so the command that is understood is exactly the audio compared with your voice. If a phone's
  recognizer ignores that audio, a watchdog switches back to normal listening within 4 seconds and turns the feature off
  after two such tries, so listening can never hang.
- The comparison starts the moment you stop talking, so it adds no waiting time.
- The voice model is bundled inside the app (assets/campplus_en_16k.onnx): no internet is ever needed, not even for the first enrollment.
- While a TV, video or recording is playing, sensitive commands need a closer match than usual.
- Android 12 and older cannot hand audio to the recognizer: there the wake word is verified, and sensitive commands ask you to confirm with the wake phrase.
