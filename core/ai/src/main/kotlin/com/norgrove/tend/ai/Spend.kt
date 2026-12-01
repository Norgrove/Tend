package com.norgrove.tend.ai

/** Money in plain words: "about $0.04", "under a cent". */
object Spend {
    fun line(micros: Long): String = when {
        micros <= 0L -> "nothing yet"
        micros < 10_000L -> "under a cent"
        else -> "about $" + "%.2f".format(micros / 1_000_000.0)
    }

    fun dollars(micros: Long): String = "$" + if (micros % 1_000_000L == 0L) (micros / 1_000_000L).toString() else "%.2f".format(micros / 1_000_000.0)
}
