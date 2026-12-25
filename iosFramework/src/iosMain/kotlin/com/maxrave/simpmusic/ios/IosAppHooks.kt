package raut.mayur.orion.ios

import raut.mayur.orion.MetricsBridge
import raut.mayur.orion.WebViewLinkBridge
import raut.mayur.orion.cast.CastBridge

fun iosAppDidLaunch() = raut.mayur.orion.iosAppDidLaunch()

fun iosAppDidBecomeActive() = raut.mayur.orion.iosAppDidBecomeActive()

fun iosAppDidEnterBackground() = raut.mayur.orion.iosAppDidEnterBackground()

fun iosHandleBackgroundSessionEvents(
    identifier: String,
    completion: () -> Unit,
) = raut.mayur.orion.iosHandleBackgroundSessionEvents(identifier, completion)

fun iosSetCastBridge(bridge: CastBridge) = raut.mayur.orion.iosSetCastBridge(bridge)

fun iosSetMetricsBridge(bridge: MetricsBridge) = raut.mayur.orion.iosSetMetricsBridge(bridge)

fun iosSetWebViewLinkBridge(bridge: WebViewLinkBridge) = raut.mayur.orion.iosSetWebViewLinkBridge(bridge)

/** What Swift's GoogleCast listeners report (CastBridge.swift); composeApp's own object is not exported. */
object CastEvents {
    fun devicesChanged(
        ids: List<String>,
        names: List<String>,
        connectedId: String?,
    ) = raut.mayur.orion.cast.CastEvents.devicesChanged(ids, names, connectedId)

    fun sessionChanged(deviceName: String?) = raut.mayur.orion.cast.CastEvents.sessionChanged(deviceName)

    fun statusChanged(
        playing: Boolean,
        buffering: Boolean,
        positionMs: Long,
        durationMs: Long,
        finished: Boolean,
    ) = raut.mayur.orion.cast.CastEvents.statusChanged(playing, buffering, positionMs, durationMs, finished)
}
