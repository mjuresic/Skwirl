package com.mobile.skwirl.splash

/**
 * The launch intro's choreography in milliseconds (V-005, docs/design/MOTION.md §13). Pure, so tests can step through
 * it without a clock. The squirrel bounds in from the left and lands on the ground under each letter in turn. Every
 * landing stamps a pair of paw prints, and the letter springs up out of them as the squirrel takes off again. After
 * the last letter it leaps off to the right, its tail swoosh sweeps under the word and wipes the tracks, a sparkle
 * twinkles, and the scene fades into the app.
 */
internal object IntroTimeline {
    const val LETTERS = 6

    /** Sky only, while the platform splash fades out on top. */
    const val LEAD_IN = 200f
    const val ENTRY_HOP = 300f
    const val HOP = 160f

    /** Ground contact at the start of each hop: the squash before take-off. */
    const val CONTACT = 70f
    const val EXIT_HOP = 340f
    const val STAMP = 90f
    const val POP_DELAY = 50f
    const val POP = 420f
    const val PUFF = 260f
    const val SWOOSH_DELAY = 60f
    const val SWOOSH = 380f
    const val SPARKLE = 300f
    const val EXIT_START = 1980f
    const val EXIT = 320f
    const val TOTAL = EXIT_START + EXIT

    /** A skip jumps here: every letter is up, then the normal exit plays. */
    const val SKIP_TO = EXIT_START

    /** Squirrel spot indices: before the first letter and after the last one, both off screen. */
    const val OFF_LEFT = -1
    const val OFF_RIGHT = LETTERS

    fun landing(letter: Int): Float = LEAD_IN + ENTRY_HOP + letter * HOP

    val lastLanding: Float get() = landing(LETTERS - 1)

    val swooshStart: Float get() = lastLanding + SWOOSH_DELAY

    /**
     * Where the squirrel is at [t]: between spot [Hop.from] and spot [Hop.to] (letter indices, or [OFF_LEFT] /
     * [OFF_RIGHT]). Null before it enters and after it has left.
     */
    fun hop(t: Float): Hop? =
        when {
            t < LEAD_IN || t >= lastLanding + EXIT_HOP -> null
            t < landing(0) -> Hop(OFF_LEFT, 0, contact = 1f, air = (t - LEAD_IN) / ENTRY_HOP)
            else -> hopAfterLanding(t)
        }

    /** 0 → 1 as the paw prints under [letter] are stamped. */
    fun stamp(
        letter: Int,
        t: Float,
    ): Float = progress(t, landing(letter), STAMP)

    /** Raw 0 → 1 progress of [letter]'s spring out of its tracks; the scene eases it with an overshoot. */
    fun pop(
        letter: Int,
        t: Float,
    ): Float = progress(t, landing(letter) + POP_DELAY, POP)

    /** 0 → 1 as the dust puff of [letter]'s landing spreads and fades. 0 before the landing. */
    fun puff(
        letter: Int,
        t: Float,
    ): Float = progress(t, landing(letter), PUFF)

    fun swoosh(t: Float): Float = progress(t, swooshStart, SWOOSH)

    /** Sparkle at the tip of the swoosh, starting as the swoosh reaches it. */
    fun sparkle(t: Float): Float = progress(t, swooshStart + SWOOSH * SPARKLE_AT, SPARKLE)

    /**
     * How much of the tracks under the letter at [x] (0 = left end, 1 = right end of the word) the swoosh has wiped:
     * 0 = still there, 1 = gone. The wipe edge runs a little past the word, so the last tracks go too.
     */
    fun wipe(
        x: Float,
        t: Float,
    ): Float = ((swoosh(t) * (1f + WIPE_SPAN) - x) / WIPE_SPAN).coerceIn(0f, 1f)

    fun exit(t: Float): Float = progress(t, EXIT_START, EXIT)

    private fun progress(
        t: Float,
        start: Float,
        duration: Float,
    ): Float = ((t - start) / duration).coerceIn(0f, 1f)

    private const val SPARKLE_AT = 0.8f
    private const val WIPE_SPAN = 0.15f
}

/** The squirrel's hop from the letter it last landed under: the squash on the ground, then the flight. */
private fun hopAfterLanding(t: Float): Hop =
    with(IntroTimeline) {
        val from = ((t - landing(0)) / HOP).toInt().coerceAtMost(LETTERS - 1)
        val duration = if (from == LETTERS - 1) EXIT_HOP else HOP
        val elapsed = t - landing(from)
        if (elapsed < CONTACT) {
            Hop(from, from + 1, contact = elapsed / CONTACT, air = 0f)
        } else {
            Hop(from, from + 1, contact = 1f, air = (elapsed - CONTACT) / (duration - CONTACT))
        }
    }

/**
 * The squirrel between two spots. [contact] runs 0 → 1 while it squashes on the ground at [from] (1 once airborne,
 * and for the entry hop, which has no take-off); [air] runs 0 → 1 over the flight to [to].
 */
internal data class Hop(
    val from: Int,
    val to: Int,
    val contact: Float,
    val air: Float,
) {
    val airborne: Boolean get() = contact >= 1f
}
