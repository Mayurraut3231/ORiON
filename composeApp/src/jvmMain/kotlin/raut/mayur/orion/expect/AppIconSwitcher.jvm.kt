package raut.mayur.orion.expect

actual fun isAppIconChangeSupported(): Boolean = false

actual fun applyAppIcon(iconKey: String) {
    // Desktop launcher icons cannot be swapped dynamically at runtime.
}
