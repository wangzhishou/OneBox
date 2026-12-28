package com.wanbaohe.settings

/** Store a palette slot, so switching themes never freezes an old RGB value. */
enum class CardColorMode(val slot: Int?) {
    Cycle(null),
    Primary(0),
    Secondary(1),
    Tertiary(2);

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: Cycle
    }
}
