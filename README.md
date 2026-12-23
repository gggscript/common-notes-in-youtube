# Common Notes in YouTube

Crowd-rated corrections in the YouTube Android app.

[Common Notes](https://commonnotes.net) is like Twitter's [Community Notes](https://communitynotes.x.com/guide/en/about/introduction), but for all websites. [Morphe](https://morphe.software) modifies the YouTube app on Android (like ReVanced). This is an unofficial patch that you can install with Morphe that adds support for Common Notes.

<img src=".github/assets/fullscreen.jpg" alt="A note about Huawei's chips pops up in a fullscreen interview with Jensen Huang" width="800">

## What you get

A button in the player. The small badge on it tells you about the video, here that it has 4 notes:

<img src=".github/assets/button.jpg" alt="The button in the bottom right of the player" width="400">

| Badge | Meaning | Tap it to |
| --- | --- | --- |
| + | Nobody has checked this video | request notes |
| spinning | The video is being checked | see how far it is |
| a number | It has that many notes | read them |
| ✓ | It was checked and needs no notes | |

While you watch, each note pops up when the video gets to it. You can swipe it away. Dots on the seekbar show where the notes are, green for notes rated helpful and blue for notes that still need ratings.

The button opens a list of all notes. Tap a time to jump there, and tell others whether a note helped you:

<img src=".github/assets/list.jpg" alt="The list of notes" width="400">

## Install

If you already use Morphe, start with step 2.

1. Download [Morphe](https://morphe.software) on your Android phone and install it.
2. In Morphe, open Settings and turn on **Expert mode**. Without it, Morphe can't combine this patch with the official ones.
3. Tap this button on your phone, then **Add**:

   <a href="https://morphe.software/add-source?github=gggscript/common-notes-in-youtube"><img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48"></a>
4. In Morphe, tap **YouTube**, then **Yes, help me find it**. Morphe shows you how to download the original YouTube app. Don't install that file, just select it in Morphe.
5. Check that **Common Notes** is ticked. If you have patched YouTube before, you need to tick it yourself. Tap **Patch**, then **Proceed anyway**.
6. Tap **Install**. You get a second YouTube app next to the normal one.
7. Open it. The first time, it sends you to the download page of [MicroG](https://morphe.software/microg). Install that too, so that you can sign in.

| Step 2 | Step 3 | Step 4 | Step 5 |
| --- | --- | --- | --- |
| <img src=".github/assets/install-expert-mode.png" alt="Expert mode turned on in the settings of Morphe" width="200"> | <img src=".github/assets/install-add-source.png" alt="Morphe asks whether to add this patch source" width="200"> | <img src=".github/assets/install-youtube-version.png" alt="Morphe offers to help find the YouTube APK, version 21.35.448" width="200"> | <img src=".github/assets/install-select-patch.png" alt="Common Notes is ticked in the list of patches" width="200"> |

Works with the YouTube versions that Morphe supports. Tested with YouTube 21.35.448 (Morphe patches 2.7.0) and 21.50.524 (2.8.0-dev.3).

The dots need the SponsorBlock patch.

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
