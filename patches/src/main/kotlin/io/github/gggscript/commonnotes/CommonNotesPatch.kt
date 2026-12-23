package io.github.gggscript.commonnotes

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.mutableClassDefByOrNull
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.patch.resourceXml
import java.util.logging.Logger

private const val EXTENSION = "Lio/github/gggscript/commonnotes"
private const val HOST_YOUTUBE = "Lapp/morphe/extension/youtube"
private const val HOST_SHARED = "Lapp/morphe/extension/shared"

private const val ADD_ON_MANAGER = "$HOST_YOUTUBE/addon/AddOnManager;"
private const val SPONSORBLOCK = "$HOST_YOUTUBE/sponsorblock/YouTubeSponsorBlockConfig;"

/**
 * Everything of the official Morphe Patches the extension calls. Checking it here turns an incompatible
 * update of them into an error while patching, instead of a crash in the app.
 */
private val REQUIRED_METHODS = mapOf(
    ADD_ON_MANAGER to listOf("registerAddOns()V"),
    "$HOST_YOUTUBE/addon/AddOnApi;" to listOf(
        "addPlayerOverlayButtonsListener(Ljava/util/function/Consumer;)V",
        "addVideoIdListener(Ljava/util/function/Consumer;)V",
        "addVideoTimeListener(Ljava/util/function/LongConsumer;)V",
    ),
    "$HOST_YOUTUBE/videoplayer/PlayerOverlayButton;" to listOf(
        "addButton(Landroid/view/View;$HOST_YOUTUBE/videoplayer/PlayerButton;Landroid/widget/ImageView;" +
            $$"Ljava/lang/String;Ljava/util/function/BooleanSupplier;Landroid/view/View$OnClickListener;" +
            $$"Landroid/view/View$OnLongClickListener;)Landroid/widget/ImageView;",
    ),
    "$HOST_YOUTUBE/patches/VideoInformation;" to listOf(
        "isShortsPlayerInFront()Z",
        "getVideoId()Ljava/lang/String;",
        "getVideoTitle()Ljava/lang/String;",
        "getVideoLength()J",
        "getVideoTime()J",
        "seekTo(J)Z",
    ),
    "$HOST_YOUTUBE/shared/PlayerType;" to listOf("getCurrent()$HOST_YOUTUBE/shared/PlayerType;"),
    "$HOST_SHARED/Utils;" to listOf(
        "getActivity()Landroid/app/Activity;",
        "getContext()Landroid/content/Context;",
        "showToastShort(Ljava/lang/String;)V",
        "openLink(Ljava/lang/String;)V",
    ),
    "$HOST_SHARED/theme/ThemeUtils;" to listOf("getDialogBackgroundColor()I", "getDialogTextColor()I"),
    "$HOST_SHARED/ui/SheetBottomDialog;" to listOf(
        "createMainLayout(Landroid/content/Context;Ljava/lang/CharSequence;)Landroid/widget/LinearLayout;",
        "addScrollableContent(Landroid/widget/LinearLayout;Landroid/view/View;)Landroid/widget/ScrollView;",
        "createSlideDialog(Landroid/content/Context;Landroid/view/View;)" +
            $$"$$HOST_SHARED/ui/SheetBottomDialog$SlideDialog;",
    ),
)

/** The official settings patch merges this file into the Morphe settings, and removes it. */
private const val PREFERENCES_PATH = "morphe_addon_prefs.xml"

private val YOUTUBE = Compatibility(
    name = "YouTube",
    packageName = "com.google.android.youtube",
    apkFileType = ApkFileType.APK_REQUIRED,
    appIconColor = 0xFF0033,
    // This patch only touches code of the official patches, so it works with any version they support.
    // Don't name a version here as well. Morphe Manager then ignores the null, and doesn't tick this
    // patch by default for any other version.
    targets = listOf(AppTarget(version = null)),
)

@Suppress("unused")
val commonNotesPatch = patch(
    name = "Common Notes",
    description = "Shows the notes of commonnotes.net in the player, and adds a button to request notes on a video. " +
        "Needs the official Morphe Patches. The marks on the seekbar also need their SponsorBlock patch.",
) {
    compatibleWith(YOUTUBE)

    extendWith("extensions/commonnotes.mpe")

    execute {
        listOf("common_notes_button.xml", "common_notes_close.xml").forEach { icon ->
            val bytes = object {}.javaClass.getResourceAsStream("/commonnotes/$icon")!!.use { it.readBytes() }
            resourceFile("res/drawable/$icon", false).writeBytes(bytes)
        }
        addPreferences()
    }

    // The code of the official patches is added while they execute, and bundles execute in any order.
    finalize {
        checkHost()

        addCall(
            ADD_ON_MANAGER, "registerAddOns", "",
            "invoke-static { }, $EXTENSION/CommonNotes;->register()V",
        )
        val pinsAdded = addCall(
            SPONSORBLOCK, "setSeekbarRectangle", "Landroid/graphics/Rect;",
            "invoke-static { p0 }, $EXTENSION/SeekbarPins;->setSeekbar(Landroid/graphics/Rect;)V",
        ) && addCall(
            SPONSORBLOCK, "setSeekbarThickness", "I",
            "invoke-static { p0 }, $EXTENSION/SeekbarPins;->setThickness(I)V",
        ) && addCall(
            SPONSORBLOCK, "drawSegmentTimeBars", "Landroid/graphics/Canvas;F",
            "invoke-static { p0, p1 }, $EXTENSION/SeekbarPins;->draw(Landroid/graphics/Canvas;F)V",
        )
        if (!pinsAdded) {
            Logger.getLogger("Common Notes")
                .warning("The official patches changed how they draw SponsorBlock, so the seekbar shows no notes")
        }
    }
}

private fun checkHost() {
    val missing = REQUIRED_METHODS.flatMap { (type, methods) ->
        val declared = classDefByOrNull(type)?.methods
            ?.map { "${it.name}(${it.parameterTypes.joinToString("")})${it.returnType}" }
            .orEmpty()
        (methods - declared.toSet()).map { "$type->$it" }
    }
    if (missing.isNotEmpty()) throw PatchException(
        "Common Notes needs the official Morphe Patches, in a version it knows. Missing:\n" +
            missing.joinToString("\n")
    )
}

/** @return Whether the method exists. */
private fun addCall(type: String, name: String, parameters: String, call: String): Boolean {
    val method = mutableClassDefByOrNull(type)?.methods?.firstOrNull {
        it.name == name && it.parameterTypes.joinToString("") == parameters
    } ?: return false
    method.addInstruction(0, call)
    return true
}

/** Other add-ons declare their preferences in the same file. */
private fun addPreferences() {
    val file = resourceFile(PREFERENCES_PATH, false)
    if (!file.exists()) {
        file.writeText(
            """
                <?xml version="1.0" encoding="utf-8"?>
                <morphe-add-on-preferences xmlns:android="http://schemas.android.com/apk/res/android" />
            """.trimIndent()
        )
    }
    resourceXml(PREFERENCES_PATH).use { xml ->
        xml.root.appendChild("screen") {
            setAttribute("key", "morphe_settings_group_playback")
            appendChild("PreferenceScreen") {
                setAttribute("android:key", "common_notes_screen")
                setAttribute("android:title", "Common Notes")
                // The keys are read in Store.java.
                mapOf(
                    "common_notes_popup" to "Show notes during playback",
                    "common_notes_pins" to "Mark notes on the seekbar",
                ).forEach { (key, title) ->
                    appendChild("SwitchPreference") {
                        setAttribute("android:key", key)
                        setAttribute("android:title", title)
                        setAttribute("android:defaultValue", "true")
                    }
                }
            }
        }
    }
}
