package raut.mayur.orion.tv

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import raut.mayur.domain.mediaservice.handler.MediaPlayerHandler
import raut.mayur.logger.Logger
import raut.mayur.media3.di.setServiceActivitySession
import raut.mayur.media3.di.startService
import raut.mayur.orion.App
import raut.mayur.orion.viewModel.SharedViewModel
import raut.mayur.orion.viewModel.UIEvent

class TvMainActivity : AppCompatActivity() {
    val sharedViewModel: SharedViewModel by inject()
    val mediaPlayerHandler: MediaPlayerHandler by inject()

    private var bound = false
    private var shouldUnbind = false

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                setServiceActivitySession(this@TvMainActivity, TvMainActivity::class.java, service)
                bound = true
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                bound = false
            }
        }

    override fun onStart() {
        super.onStart()
        startMusicService()
    }

    override fun onStop() {
        super.onStop()
        if (shouldUnbind) {
            unbindService(serviceConnection)
            shouldUnbind = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(scrim = Color.Transparent.toArgb()),
            statusBarStyle = SystemBarStyle.dark(scrim = Color.Transparent.toArgb()),
        )
        sharedViewModel.getLocation()
        setContent {
            CompositionLocalProvider(LocalIndication provides TvFocusIndication) {
                App(sharedViewModel)
            }
        }
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent?,
    ): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                sharedViewModel.onUIEvent(UIEvent.PlayPause)
                return true
            }

            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                sharedViewModel.onUIEvent(UIEvent.Next)
                return true
            }

            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                sharedViewModel.onUIEvent(UIEvent.Previous)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun startMusicService() {
        try {
            startService(this@TvMainActivity, serviceConnection)
            sharedViewModel.isServiceRunning = true
            shouldUnbind = true
        } catch (e: Exception) {
            Logger.e("TvMainActivity", "Failed to start media service: ${e.message}")
        }
    }
}

private object TvFocusIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TvFocusIndicationNode(interactionSource)

    override fun hashCode(): Int = -1

    override fun equals(other: Any?): Boolean = other === this
}

private class TvFocusIndicationNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(),
    DrawModifierNode {
    private var isFocused = false

    override fun onAttach() {
        coroutineScope.launch {
            var focusCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focusCount++
                    is FocusInteraction.Unfocus -> focusCount = (focusCount - 1).coerceAtLeast(0)
                }
                val focused = focusCount > 0
                if (isFocused != focused) {
                    isFocused = focused
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (isFocused) {
            drawRect(color = Color.White.copy(alpha = 0.14f))
            val stroke = 2.5.dp.toPx()
            val radius = 10.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                style = Stroke(width = stroke),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
    }
}
