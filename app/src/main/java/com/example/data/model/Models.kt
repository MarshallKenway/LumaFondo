package com.example.data.model

import java.util.Calendar

enum class WallpaperFilterPreset(
    val id: String,
    val label: String,
    val shortDesc: String,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val blur: Float = 0f,
    val vignette: Float = 0f,
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f,
    val fadeBlack: Float = 0f
) {
    AUTO_SMART(
        id = "auto_smart",
        label = "Auto",
        shortDesc = "Se adapta a la luz y hora del día"
    ),
    ORIGINAL(
        id = "original",
        label = "Original",
        shortDesc = "Sin alteraciones de color"
    ),
    CINEMATIC(
        id = "cinematic",
        label = "Cine",
        shortDesc = "Contraste suave y tono azulado-ámbar",
        brightness = -0.04f,
        contrast = 1.18f,
        saturation = 0.92f,
        warmth = -0.08f,
        vignette = 0.35f,
        tintR = 0.97f,
        tintG = 1.0f,
        tintB = 1.06f,
        fadeBlack = 10f
    ),
    VIVID_HDR(
        id = "vivid_hdr",
        label = "HDR Vívido",
        shortDesc = "Mayor claridad y colores vibrantes",
        brightness = 0.03f,
        contrast = 1.22f,
        saturation = 1.38f,
        warmth = 0.06f,
        vignette = 0.12f
    ),
    GOLDEN_HOUR(
        id = "golden_hour",
        label = "Dorado",
        shortDesc = "Calidez solar de atardecer",
        brightness = 0.05f,
        contrast = 1.08f,
        saturation = 1.18f,
        warmth = 0.42f,
        vignette = 0.2f,
        tintR = 1.07f,
        tintG = 0.99f,
        tintB = 0.86f
    ),
    AMOLED_NIGHT(
        id = "amoled_night",
        label = "Noche",
        shortDesc = "Negros profundos y brillo reducido",
        brightness = -0.22f,
        contrast = 1.26f,
        saturation = 0.85f,
        warmth = -0.15f,
        vignette = 0.48f,
        tintR = 0.88f,
        tintG = 0.92f,
        tintB = 1.05f
    ),
    MONOCHROME(
        id = "monochrome",
        label = "B/N",
        shortDesc = "Editorial en blanco y negro",
        brightness = -0.02f,
        contrast = 1.24f,
        saturation = 0f,
        vignette = 0.3f,
        fadeBlack = 8f
    ),
    SOFT_BLUR(
        id = "soft_blur",
        label = "Desenfoque",
        shortDesc = "Iconos nítidos sobre fondo suave",
        brightness = -0.06f,
        contrast = 1.02f,
        saturation = 1.08f,
        blur = 0.48f,
        vignette = 0.22f
    ),
    VINTAGE(
        id = "vintage",
        label = "Vintage",
        shortDesc = "Sombras deslavadas y película cálida",
        brightness = 0.04f,
        contrast = 0.92f,
        saturation = 0.72f,
        warmth = 0.28f,
        vignette = 0.32f,
        tintR = 1.05f,
        tintG = 0.98f,
        tintB = 0.88f,
        fadeBlack = 28f
    );

    companion object {
        fun fromId(id: String): WallpaperFilterPreset =
            entries.firstOrNull { it.id == id } ?: AUTO_SMART
    }
}

data class FilterParams(
    val preset: WallpaperFilterPreset = WallpaperFilterPreset.AUTO_SMART,
    val intensity: Float = 1f,
    val brightness: Float = 0f,   // -0.5 .. 0.5
    val contrast: Float = 0f,     // -0.5 .. 0.5 additive around 1.0
    val saturation: Float = 0f,   // -1.0 .. 1.0 additive around 1.0
    val warmth: Float = 0f,       // -0.5 .. 0.5
    val blur: Float = 0f,         // 0.0 .. 1.0
    val vignette: Float = 0f      // 0.0 .. 1.0
)

enum class WallpaperTarget(val id: String, val label: String) {
    HOME("home", "Inicio"),
    LOCK("lock", "Bloqueo"),
    BOTH("both", "Ambas");

    companion object {
        fun fromId(id: String): WallpaperTarget =
            entries.firstOrNull { it.id == id } ?: BOTH
    }
}

enum class WallpaperScaleMode(val id: String, val label: String, val shortDesc: String) {
    FILL("fill", "Rellenar", "Cubre toda la pantalla sin bordes"),
    FIT("fit", "Ajustar", "Muestra la imagen completa sin recortar"),
    STRETCH("stretch", "Estirar", "Extiende la imagen al tamaño exacto");

    companion object {
        fun fromId(id: String): WallpaperScaleMode =
            entries.firstOrNull { it.id == id } ?: FILL
    }
}

data class WallpaperDimensions(
    val width: Int,
    val height: Int
) {
    fun formatLabel(): String = "$width × $height px"
}

enum class WallpaperSizeMode(val id: String, val title: String, val subtitlePrefix: String) {
    HOME_SCROLLABLE(
        id = "home_scrollable",
        title = "Ajustar a la pantalla de inicio",
        subtitlePrefix = "Recomendado, se desplaza"
    ),
    FULL_SCREEN(
        id = "full_screen",
        title = "Resolución de pantalla completa",
        subtitlePrefix = "Sin desplazamiento"
    );

    fun computeDimensions(screenWidth: Int, screenHeight: Int): WallpaperDimensions {
        val safeW = screenWidth.coerceAtLeast(480)
        val safeH = screenHeight.coerceAtLeast(800)
        val maxSide = maxOf(safeW, safeH)
        return when (this) {
            HOME_SCROLLABLE -> WallpaperDimensions(width = maxSide, height = maxSide)
            FULL_SCREEN -> WallpaperDimensions(width = minOf(safeW, safeH), height = maxSide)
        }
    }

    companion object {
        fun fromId(id: String): WallpaperSizeMode =
            entries.firstOrNull { it.id == id } ?: HOME_SCROLLABLE
    }
}

enum class TimeOfDayPhase(val id: String, val label: String, val rangeLabel: String) {
    DAWN("dawn", "Madrugada", "00:00 – 06:00"),
    MORNING("morning", "Mañana", "06:00 – 12:00"),
    AFTERNOON("afternoon", "Tarde", "12:00 – 18:00"),
    SUNSET("sunset", "Atardecer", "18:00 – 21:00"),
    NIGHT("night", "Noche", "21:00 – 00:00");

    companion object {
        fun fromHour(hour: Int): TimeOfDayPhase = when (hour) {
            in 0..5 -> DAWN
            in 6..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..20 -> SUNSET
            else -> NIGHT
        }

        fun current(): TimeOfDayPhase {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return fromHour(hour)
        }
    }
}

enum class TimeSlotPreset(
    val id: String,
    val label: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int
) {
    ALL_DAY("all_day", "Todo el día", 0, 0, 23, 59),
    MORNING("morning", "Mañana", 6, 0, 12, 0),
    AFTERNOON("afternoon", "Tarde", 12, 0, 18, 0),
    SUNSET("sunset", "Atardecer", 18, 0, 21, 0),
    NIGHT("night", "Noche", 21, 0, 6, 0),
    CUSTOM("custom", "Personalizado", 8, 0, 20, 0)
}

enum class ZoneIconType(val id: String, val label: String) {
    HOME("home", "Casa"),
    WORK("work", "Trabajo"),
    GYM("gym", "Gimnasio"),
    CAFE("cafe", "Café"),
    PARK("park", "Parque"),
    TRAVEL("travel", "Viaje"),
    PIN("pin", "Lugar");

    companion object {
        fun fromId(id: String): ZoneIconType =
            entries.firstOrNull { it.id == id } ?: PIN
    }
}

enum class ThemeMode(val id: String, val label: String) {
    DARK("dark", "Oscuro galería"),
    LIGHT("light", "Claro estudio"),
    SYSTEM("system", "Según sistema");

    companion object {
        fun fromId(id: String): ThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class RotationInterval(val minutes: Long, val label: String) {
    MANUAL(0L, "Manual"),
    MIN_15(15L, "Cada 15 min"),
    MIN_30(30L, "Cada 30 min"),
    HOUR_1(60L, "Cada hora"),
    HOUR_3(180L, "Cada 3 horas"),
    HOUR_6(360L, "Cada 6 horas"),
    HOUR_12(720L, "Cada 12 horas"),
    DAILY(1440L, "Una vez al día");

    companion object {
        fun fromMinutes(minutes: Long): RotationInterval =
            entries.firstOrNull { it.minutes == minutes } ?: HOUR_1
    }
}

enum class RotationTriggerMode(val id: String, val label: String, val shortDesc: String) {
    PERIODIC(
        id = "periodic",
        label = "Por intervalo",
        shortDesc = "Cambia cada cierto tiempo"
    ),
    SCREEN_LOCK_UNLOCK(
        id = "screen_lock_unlock",
        label = "Bloqueo / desbloqueo",
        shortDesc = "Sin temporizadores · ahorra batería"
    );

    companion object {
        fun fromId(id: String): RotationTriggerMode =
            entries.firstOrNull { it.id == id } ?: PERIODIC
    }
}

enum class ScreenEventMode(val id: String, val label: String, val shortDesc: String) {
    LOCK_ONLY(
        id = "lock_only",
        label = "Solo al bloquear",
        shortDesc = "Cambia cuando se apaga la pantalla"
    ),
    UNLOCK_ONLY(
        id = "unlock_only",
        label = "Solo al desbloquear",
        shortDesc = "Cambia al desbloquear el teléfono"
    ),
    LOCK_AND_UNLOCK(
        id = "lock_and_unlock",
        label = "Ambos",
        shortDesc = "Cambia al bloquear y al desbloquear"
    );

    companion object {
        fun fromId(id: String): ScreenEventMode =
            entries.firstOrNull { it.id == id } ?: LOCK_ONLY
    }
}
