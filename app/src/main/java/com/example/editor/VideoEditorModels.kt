package com.example.editor

import kotlinx.serialization.Serializable
import java.util.UUID

enum class EditorToolTab(val label: String) {
    EDIT("Edit"),
    AUDIO("Audio"),
    TEXT("Text"),
    STICKERS("Stickers"),
    EFFECTS("Effects"),
    OVERLAY("Overlay"),
    CAPTIONS("Captions"),
    FILTERS("Filters"),
    ADJUST("Adjust"),
    AI_TOOLS("AI Tools")
}

enum class EditorFilterPreset(val label: String) {
    NONE("Original"),
    CYBER_CYAN("Cyber Cyan"),
    MONOCHROME("B&W"),
    WARM_CINEMA("Warm Film"),
    VINTAGE_LUT("Vintage LUT"),
    HIGH_CONTRAST("Punch HDR"),
    NEON_INVERT("Neon Invert")
}

enum class EditorCropPreset(val label: String) {
    ORIGINAL("Original"),
    RATIO_16_9("16:9"),
    RATIO_9_16("9:16"),
    RATIO_1_1("1:1"),
    RATIO_4_5("4:5")
}

enum class EditorExportResolution(val label: String, val heightPx: Int) {
    P480("480p", 480),
    P720("720p", 720),
    P1080("1080p", 1080),
    P2K("2K", 1440),
    P4K("4K", 2160)
}

@Serializable
data class EditorClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val label: String,
    val isImage: Boolean = false,
    val sourceDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val rotationDeg: Float = 0f,
    val speed: Float = 1.0f,
    val speedRampPreset: String = "Linear",
    val muteAudio: Boolean = false,
    val volume: Float = 1.0f,
    val filterPreset: EditorFilterPreset = EditorFilterPreset.NONE,
    val cropPreset: EditorCropPreset = EditorCropPreset.ORIGINAL,
    val contrast: Float = 0f,       // -0.5..0.5
    val saturation: Float = 0f,     // -100..100
    val hue: Float = 0f,            // -180..180
    val lightness: Float = 0f,      // -50..50
    val transitionType: String = "None",
    val chromaKeyEnabled: Boolean = false,
    val maskShape: String = "None",
    val keyframeZoomEnd: Float = 1.0f,
    val motionBlurLevel: Float = 0f,
    val blendMode: String = "Normal"
) {
    val effectiveDurationMs: Long
        get() = (((trimEndMs - trimStartMs).coerceAtLeast(300L)) / speed.coerceIn(0.25f, 4f)).toLong()
}

@Serializable
data class EditorAudioTrack(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val label: String,
    val startOffsetMs: Long = 0L,
    val durationMs: Long = 5000L,
    val volume: Float = 0.85f,
    val noiseReduced: Boolean = false,
    val waveformBars: List<Float> = emptyList()
)

@Serializable
data class EditorTextItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val fontSizeSp: Float = 38f,
    val colorHex: Long = 0xFF00E5FF,
    val is3dBevel: Boolean = true,
    val positionYFraction: Float = 0.80f
)

@Serializable
data class EditorStickerItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val positionXFraction: Float = 0.5f,
    val positionYFraction: Float = 0.25f
)

@Serializable
data class EditorOverlayClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val label: String,
    val opacity: Float = 0.85f
)

@Serializable
data class EditorCaptionSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Serializable
data class EditorProjectSnapshot(
    val projectId: Long = 0L,
    val name: String = "ZORVEX Cut 01",
    val clips: List<EditorClip> = emptyList(),
    val audioTracks: List<EditorAudioTrack> = emptyList(),
    val textOverlays: List<EditorTextItem> = emptyList(),
    val stickers: List<EditorStickerItem> = emptyList(),
    val overlays: List<EditorOverlayClip> = emptyList(),
    val captions: List<EditorCaptionSegment> = emptyList()
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1000L)
}

data class EditorExportConfig(
    val resolution: EditorExportResolution = EditorExportResolution.P1080,
    val fps: Int = 30,
    val format: String = "MP4",
    val includeAudio: Boolean = true
)
