package raut.mayur.data.parser

internal actual fun formatTrackDuration(seconds: Int): String =
    (seconds / 60).toString().padStart(2, '0') + ":" + (seconds % 60).toString().padStart(2, '0')
