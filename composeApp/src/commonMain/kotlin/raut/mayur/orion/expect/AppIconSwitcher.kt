package raut.mayur.orion.expect

/** Whether this platform supports switching the launcher app icon at runtime. */
expect fun isAppIconChangeSupported(): Boolean

/** Switches the active launcher icon alias to [iconKey] (Android only; no-op elsewhere). */
expect fun applyAppIcon(iconKey: String)
