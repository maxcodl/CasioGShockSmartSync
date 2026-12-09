# Watch test plan

Run this when the real watch arrives. The UI was checked in demo mode only. Nothing here has been tested against a real watch yet.

How to run: install the release build (signed with the odo key), connect the phone with USB debugging on, pair the watch, then go through each section. Mark each box `[x]` pass or `[!]` fail, and write what you saw under it.

Device: `00121649B004118`. Package: `org.avmedia.gshockGoogleSync`.

## 0. Setup
- [ ] Watch is charged and paired in the phone's Bluetooth settings
- [ ] Open the app, tap **Add Watch**, and the watch connects (no Demo mode)
- [ ] Time tab shows the real watch name and the watch picture
- [ ] No crash in `adb logcat` during connect

## 1. Time tab
- [ ] **Sync time** tile sends the time and the watch shows the phone time
- [ ] **Send to Watch** (Local Time card) updates the watch time
- [ ] **Events** tile opens the Events tab
- [ ] Home Time card shows the watch's real home city and time (was "Kolkata  8:28 PM" in demo; the card splits city and time with a regex, so check the real text splits correctly)
- [ ] If the home-time text does not split, it falls back to one plain line (no blank card)
- [ ] Timer card: set a value, **Send to Watch**, and the watch shows it
- [ ] World clock: tap each city card, and the big clock and UTC ruler follow
- [ ] 12h / 24h toggle works
- [ ] Digits roll without jumping or misaligning (seen mid-roll in demo)

## 2. Alarms tab
- [ ] Alarms match what is on the watch after connect
- [ ] Rhythm arc shows a dot for every alarm that is on, at the right time
- [ ] "Next" pill shows the earliest alarm after now
- [ ] Toggle an alarm off and on: the card flips light/dark and the arc dot goes and returns
- [ ] Change an alarm time: the digits roll and the arc dot moves
- [ ] Switch is visible on light cards (dark track)
- [ ] Drag an alarm to a new place, and the order changes
- [ ] After a drag, **Undo** (snackbar or button) restores the order
- [ ] The sort/undo tools only show when alarms are out of order or there is something to undo
- [ ] **Send to Watch** is grey until a change is made, then turns on
- [ ] **Send to Watch**: the watch alarms change to match the app (check on the watch itself)
- [ ] **Send to Phone** creates the alarms in the phone's clock app
- [ ] Hourly chime switch changes the watch's chime
- [ ] Reordered alarms keep their own chime flag (known risk)
- [ ] Snackbar is not hidden behind the nav bar

## 3. Actions tab
- [ ] Pads show on/off correctly after connect (light with green dot = on)
- [ ] Tap a pad: it toggles, and a change is saved
- [ ] Watch short-press runs the enabled actions:
  - [ ] Set Time
  - [ ] Take a photo
  - [ ] Toggle Flashlight
  - [ ] Start Voice Assist
  - [ ] Skip to next track
  - [ ] Play/Pause
  - [ ] Prayer Alarms
- [ ] Info (i) buttons open their text
- [ ] Settings (gear) on a pad opens its settings, where one exists
- [ ] Emergency phone call: enable, set a number, and check it dials on the long-press (use a safe number)
- [ ] Plugin rows (if any) still show and work in the two-column grid

## 4. Profile tab
- [ ] Name edit works and the name shows on the Time greeting ("Hi <name>")
- [ ] Picture change works and shows on Time and Profile
- [ ] Status pill says Connected (not Demo mode)
- [ ] Battery card shows the real level and the fill height matches
- [ ] Temperature card shows the real wrist temperature
- [ ] "My watch" accordion shows the right model and home time

## 5. Events tab
- [ ] Events list loads from the watch
- [ ] Add, edit and delete an event, then **Send to Watch**, and the watch shows it

## 6. Connection behaviour
- [ ] Turn Bluetooth off and on: the app reconnects, or shows a clear state
- [ ] Walk out of range and back: it reconnects
- [ ] Kill the app and press a watch button: the action still runs (background service)
- [ ] Disconnect the watch: screens do not crash and show empty or disconnected states

## 7. Look and feel on the real device
- [ ] Text is readable on every light card (Local Time label, alarm names, Home Time)
- [ ] Everything lines up on the left edge (title, clock, cards)
- [ ] Nav bar slide direction and the pill feel right
- [ ] No frame drops while the seconds roll on the Time tab
- [ ] Dark and light system theme both look right (only dark was checked)

## Known gaps
- No weekday pills on alarms: G-Shock alarms are daily.
- The Profile tab redesign was compiled but not looked at on the phone.
- The Gemini mock-up has things we did not copy (scalloped avatar, equaliser bars, Pull/Push button colours).

## Results log

| Date | Watch model | Firmware | Build | Pass | Fail | Notes |
|---|---|---|---|---|---|---|
| | | | | | | |
