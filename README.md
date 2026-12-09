# Music Box

A paper-strip music box for the Light Phone III. The scroll wheel is the crank: turn it and the strip feeds through the comb, so the tune plays exactly as fast as you turn. Stop turning and the music stops.

<p align="center">
  <img src="screenshots/play.png" width="240" alt="The Lullaby strip passing the comb">
  <img src="screenshots/twinkle.png" width="240" alt="Twinkle, cranked at 125 beats a minute">
  <img src="screenshots/tunes.png" width="240" alt="The list of strips">
</p>

- **Crank** with the scroll wheel, or drag the paper up with a finger. The tempo you're cranking shows at the top. Pressing the wheel (or **REWIND**) takes the strip back to the start.
- **Punch your own tunes:** tap the paper to punch a hole, tap a hole to close it. Fifteen notes, two octaves of C major from C4 to C6, like the common paper-strip boxes. Each row is an eighth note; the darker lines mark the bars.
- **TUNES** lists your strips. Three come with the tool: an original lullaby, Ode to Joy and Twinkle, Twinkle. **NEW** starts a blank strip; **DELETE** removes the current one after a second tap.
- **EXPORT** plays the strip once at a steady tempo into a WAV file you can download through the Tool Manager, for a ringtone or to keep.
- Every note is made on the phone, a decaying tine with its overtones, so plucks ring over each other like a real comb.
- The volume keys set the media volume while the tool is open, not the ringer.

## Privacy

No account, no tracking, no analytics, no ads, no network access and no permissions. Strips stay on the phone; exports go only to the Tool Manager folder you download from.

## License

MIT, see `LICENSE`. Ode to Joy (Beethoven) and Twinkle, Twinkle (traditional) are in the public domain; the lullaby is original.

## Build

This repo holds only the `tool/` module. Copy it into a checkout of [light-sdk](https://github.com/lightphone/light-sdk), replacing its `tool/`, then:

```sh
./gradlew :tool:testDebugUnitTest :tool:assembleRelease
```
