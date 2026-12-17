package com.pawbytes.tracker.util

import com.pawbytes.tracker.data.Traffic

/** The data-sniffing companion. */
enum class Mascot(val emoji: String, val species: String, val sound: String) {
    FOX("🦊", "fox", "*yip yip*"),
    WOLF("🐺", "wolf", "Awoo!"),
    CAT("🐱", "kitty", "Mrrp~"),
    DOG("🐶", "pup", "*happy tail wags*"),
    BUNNY("🐰", "bunny", "*nose twitch*"),
    DRAGON("🐉", "dragon", "*rawr*"),
    RACCOON("🦝", "raccoon", "*curious chittering*"),
    TIGER("🐯", "tiger", "*chuff chuff*"),
    BEAR("🐻", "bear", "*big fluffy yawn*"),
    OTTER("🦦", "otter", "*happy squeak*");

    val displayName: String get() = species.replaceFirstChar { it.uppercase() }
}

/** Furry flavour text, chosen from today's numbers. */
object Furry {
    private const val MB = 1_000_000L

    /**
     * The mascot's speech bubble on the Today screen. [seed] picks between equally fitting lines
     * so the text changes during the day without flickering on every refresh.
     */
    fun greeting(
        mascot: Mascot,
        name: String,
        wifi: Traffic,
        mobile: Traffic,
        hourOfDay: Int,
        fmt: SizeFormatter,
        seed: Int,
    ): String {
        val w = fmt.format(wifi.total)
        val m = fmt.format(mobile.total)
        val s = mascot.sound
        val sp = mascot.species
        val lines = when {
            hourOfDay < 5 -> listOf(
                "*yawns* It's late! $name is sleepy but still sniffing: $w on Wi-Fi, $m on mobile so far.",
                "*blinks sleepily* Night owl, huh? $w of Wi-Fi and $m of mobile today. Get some rest, friend~",
            )
            wifi.total + mobile.total < MB -> listOf(
                "$s Hi! I'm $name, your data-sniffing $sp. Nothing to sniff yet today. Such a quiet den~",
                "*sniff sniff* Not a crumb of data yet today. $name is curled up and waiting!",
            )
            mobile.total > 1_000 * MB -> listOf(
                "*ears flatten* $m of mobile data today... careful with that data plan, friend!",
                "$s Whoa, $m on mobile! Maybe find a cozy Wi-Fi den to curl up in? (Wi-Fi: $w)",
            )
            wifi.total > 3_000 * MB -> listOf(
                "$s $w of Wi-Fi?! Somebody's been binge-watching all day! OwO",
                "*tail swish* $w on Wi-Fi so far! That's a big pile of bytes for one $sp to sniff.",
            )
            mobile.total == 0L -> listOf(
                "$s $w on Wi-Fi and not a single byte of mobile data. Good job! *happy wiggle*",
                "*purrs contentedly* $w of Wi-Fi today, zero mobile. Your data plan says thank you~",
            )
            else -> listOf(
                "$s Hi, I'm $name! Today you've nibbled $w of Wi-Fi and $m of mobile data.",
                "*sniff sniff* $w on Wi-Fi, $m on mobile. $name is keeping a close eye (and nose) on it!",
                "*wags tail* So far today: $w via Wi-Fi and $m via mobile. Nice and tidy~",
            )
        }
        return lines[Math.floorMod(seed, lines.size)]
    }

    /** One-liner under a network on the Networks screen. */
    fun networkBlurb(shareOfTotal: Double): String = when {
        shareOfTotal >= 0.6 -> "Main den! Most of your bytes live here."
        shareOfTotal >= 0.25 -> "A favourite hangout spot."
        shareOfTotal >= 0.05 -> "Visited now and then."
        else -> "Just a quick sniff."
    }

    val emptyNetworks = listOf(
        "*sniff sniff* No scent trails yet! I'll mark networks as I catch them.",
        "Nothing sniffed in this range yet. Leave me running and check back soon!",
    )
}
