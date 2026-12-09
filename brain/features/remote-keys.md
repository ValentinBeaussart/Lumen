# Remote keys

On Google TV the remote's Input, YouTube, Netflix and Disney+ buttons are wired to the stock
launcher, which is disabled. `LumenKeys`, an accessibility service, takes them while Lumen is in
front: Input opens Lumen's Inputs menu, the app buttons open their apps (YouTube, SmartTube or
TF1+, per the YouTube button setting, `LumenKeys.youtubeApp`), or the Play Store page if missing.

- Remote buttons (`Prefs.KEYS`): On Home (`KEYS_HOME`) requests the key filter only while Home is in
  front, since any accessibility key filter stops held keys from repeating (held volume); Everywhere
  (`KEYS_EVERYWHERE`) keeps it on in every app, so the app buttons work from inside an app, at that
  cost; Off never requests it. The defaults are `Prefs.KEYS_DEFAULT` and `Prefs.YOUTUBE_DEFAULT`.
- `adb shell input keyevent` bypasses accessibility filters: test with the real remote.
- The service is also how Lumen comes back after an update (see [updates.md](updates.md)).
- Lumen settings › Remote › Remote buttons chooses On Home, Off or Everywhere.

## Sources

- `lumen/src/com/arzaroth/lumen/LumenKeys.java`, `lumen/res/xml/keys.xml`
