package io.github.thomasguillot.whitenoise.settings

enum class Sound(val key: String, val label: String) {
    BROWN("brown", "Brown"),
    PINK("pink", "Pink"),
    WHITE("white", "White"),
    FAN("fan", "Fan");

    companion object {
        fun fromKey(key: String?): Sound = entries.firstOrNull { it.key == key } ?: BROWN
    }
}

enum class SleepTimer(val minutes: Int?, val key: String) {
    OFF(null, "off"),
    MIN_30(30, "30"),
    HOUR_1(60, "60"),
    HOUR_2(120, "120"),
    HOUR_4(240, "240"),
    HOUR_8(480, "480"),
    HOUR_12(720, "720");

    fun step(direction: Int): SleepTimer =
        entries[(ordinal.toLong() + direction).coerceIn(0L, entries.lastIndex.toLong()).toInt()]

    companion object {
        fun fromKey(key: String?): SleepTimer = entries.firstOrNull { it.key == key } ?: OFF
    }
}

enum class Appearance {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromName(name: String?): Appearance = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

data class Settings(
    val sound: Sound = Sound.BROWN,
    val timer: SleepTimer = SleepTimer.OFF,
    val appearance: Appearance = Appearance.SYSTEM,
)
