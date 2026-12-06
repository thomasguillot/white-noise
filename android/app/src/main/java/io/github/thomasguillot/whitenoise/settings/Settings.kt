package io.github.thomasguillot.whitenoise.settings

enum class Sound(val key: String) {
    BROWN("brown"),
    PINK("pink"),
    WHITE("white"),
    FAN("fan");

    companion object {
        fun fromKey(key: String?): Sound = entries.firstOrNull { it.key == key } ?: BROWN
    }
}

enum class SleepTimer(val minutes: Int?) {
    OFF(null),
    MIN_15(15),
    MIN_30(30),
    HOUR_1(60),
    HOUR_2(120);

    companion object {
        fun fromName(name: String?): SleepTimer = entries.firstOrNull { it.name == name } ?: OFF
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
