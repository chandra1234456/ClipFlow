package com.chandra.clipflow.core

/**
 * Monetisation model: a single source of truth for "what does Free get, what does Premium add".
 *
 * Rules of the road
 *  - Every gate in the app asks [Plan] (via `allows(...)`), never checks a boolean flag directly.
 *  - Gates are enforced twice: in the UI (lock badge -> paywall) AND in `RecorderService`
 *    via [clampTo], so a downgrade, restored backup or tampered setting can't record above the plan.
 *  - Free is genuinely useful (no watermark, no time limit); Premium sells quality, control and convenience.
 */
enum class Plan { FREE, PREMIUM }

/**
 * Master switch for monetisation. While false the app behaves as fully unlocked: every user gets [Plan.PREMIUM] limits
 * and every Pro/Premium label, lock, paywall entry and upgrade button is hidden. The paywall, billing seam and plan
 * gates stay in the code, so turning this on later brings the whole free/paid experience back with no other changes.
 */
object Monetization { const val ENABLED = false }

/** Numeric limits per plan. Change here and every gate + the paywall table follow. */
object Limits {
    val FREE_MAX_RESOLUTION = Resolution.FHD
    val FREE_FPS = Fps.F30
    const val FREE_MAX_BITRATE_MBPS = 12
    const val PREMIUM_MAX_BITRATE_MBPS = 40
}

fun Plan.allows(r: Resolution) = this == Plan.PREMIUM || r.height <= Limits.FREE_MAX_RESOLUTION.height
fun Plan.allows(f: Fps) = this == Plan.PREMIUM || f == Limits.FREE_FPS
fun Plan.maxBitrateMbps() = if (this == Plan.PREMIUM) Limits.PREMIUM_MAX_BITRATE_MBPS else Limits.FREE_MAX_BITRATE_MBPS
val Plan.canSaveProfiles get() = this == Plan.PREMIUM

/** Returns a copy of this config with anything above [plan]'s limits lowered to the highest allowed value. */
fun RecordingConfig.clampTo(plan: Plan): RecordingConfig =
    if (plan == Plan.PREMIUM) this else copy(
        resolution = if (plan.allows(resolution)) resolution else Limits.FREE_MAX_RESOLUTION,
        fps = if (plan.allows(fps)) fps else Limits.FREE_FPS,
        bitrateMbps = bitrateMbps.coerceAtMost(plan.maxBitrateMbps()),
    )

/** A named bundle of capture settings ("preset"). Built-ins ship with the app; custom ones are Premium. */
data class Profile(
    val name: String,
    val resolution: Resolution,
    val fps: Fps,
    val bitrateMbps: Int,
    val audio: AudioMode,
    val builtIn: Boolean = false,
) {
    /** True if [plan] may use every setting in this profile (otherwise tapping it opens the paywall). */
    fun usableOn(plan: Plan) = plan.allows(resolution) && plan.allows(fps) && bitrateMbps <= plan.maxBitrateMbps()
}

object BuiltInProfiles {
    val all = listOf(
        Profile("Tutorial", Resolution.FHD, Fps.F30, 8, AudioMode.MIC, builtIn = true),
        Profile("Meeting", Resolution.HD, Fps.F30, 4, AudioMode.MIC, builtIn = true),
        Profile("Small file", Resolution.HD, Fps.F30, 3, AudioMode.NONE, builtIn = true),
        Profile("Gameplay", Resolution.FHD, Fps.F60, 16, AudioMode.MIC, builtIn = true), // Premium: 60 fps
    )
}

/** One row of the Free-vs-Premium table on the paywall. */
data class ComparisonRow(val feature: String, val free: String, val premium: String)

val planComparison = listOf(
    ComparisonRow("Resolution", "Up to 1080p", "Up to 4K*"),
    ComparisonRow("Frame rate", "30 fps", "30 / 60 fps*"),
    ComparisonRow("Bitrate", "Up to ${Limits.FREE_MAX_BITRATE_MBPS} Mbps", "Up to ${Limits.PREMIUM_MAX_BITRATE_MBPS} Mbps"),
    ComparisonRow("Recording length", "Unlimited", "Unlimited"),
    ComparisonRow("Watermark", "None", "None"),
    ComparisonRow("Floating controls, tile, notification", "Yes", "Yes"),
    ComparisonRow("Library search, sort, favorites", "Yes", "Yes"),
    ComparisonRow("Storage monitor and auto-stop", "Yes", "Yes"),
)
const val PLAN_FOOTNOTE = "* Device-dependent: your phone's hardware encoder decides what is actually available."
