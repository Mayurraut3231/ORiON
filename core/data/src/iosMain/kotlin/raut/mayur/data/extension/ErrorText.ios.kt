package raut.mayur.data.extension

internal actual val Throwable.errorText: String?
    get() = message
