# Common Notes in YouTube

Shows notes from [commonnotes.net](https://commonnotes.net) in the YouTube app on Android, and lets you request notes on a video.

This is a patch for [Morphe](https://morphe.software). It is unofficial.

<img src=".github/assets/fullscreen.jpg" alt="A note over a fullscreen video" width="800">

## What you get

A button in the player. The small badge on it tells you about the video, here that it has 4 notes:

<img src=".github/assets/button.jpg" alt="The button in the bottom right of the player" width="400">

| Badge | Meaning | Tap it to |
| --- | --- | --- |
| + | Nobody has checked this video | request notes |
| spinning | The video is being checked | see how far it is |
| a number | It has that many notes | read them |
| ✓ | It was checked and needs no notes | |

While you watch, each note pops up when the video gets to it. You can swipe it away. Blue dots on the seekbar show where the notes are.

The button opens a list of all notes. Tap a time to jump there, and tell others whether a note helped you:

<img src=".github/assets/list.jpg" alt="The list of notes" width="400">

## Install

1. On your phone, add this repo to Morphe Manager:

   <a href="https://morphe.software/add-source?github=gggscript/common-notes-in-youtube"><img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48"></a>
2. Patch YouTube with "Common Notes" and the official Morphe patches. Tested with YouTube 21.35.448 and Morphe patches 2.7.0.

The blue dots need the SponsorBlock patch.

To turn off the pop-ups or the dots, open the YouTube settings and go to Morphe > Common Notes.

## If commonnotes.net is down

YouTube keeps working, you just don't see notes. The patch uses the same servers as the Common Notes browser extension. They can change at any time, and then this patch needs an update.

## Privacy

Your phone downloads a list of all videos commonnotes.net knows. It only asks about a video if it is on that list, or if you tap the button. So commonnotes.net doesn't see what else you watch.

You don't need an account. The first time you rate a note, the patch creates an anonymous one.

## Building it yourself

You need JDK 21 and the Android SDK.

```bash
./gradlew :patches:buildAndroid :extensions:commonnotes:testDebugUnitTest
```

This creates `patches/build/libs/patches-*.mpp`. [`CommonNotesPatch.kt`](patches/src/main/kotlin/io/github/gggscript/commonnotes/CommonNotesPatch.kt) patches the app, and [`extensions/commonnotes`](extensions/commonnotes/src/main/java/io/github/gggscript/commonnotes) is the code that runs inside it.

A `feat:` or `fix:` commit on `main` publishes a new release.

## License

[GPLv3](LICENSE), see also [NOTICE](NOTICE). Based on the [Morphe patches template](https://github.com/MorpheApp/morphe-patches-template).
