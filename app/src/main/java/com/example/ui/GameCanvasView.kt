package com.example.ui

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ScreenRoute
import com.example.engine.LuxuryGlRenderer

@SuppressLint("ClickableViewAccessibility")
@Composable
fun GameCanvasView(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(
                LuxuryGlRenderer(
                    sim = viewModel.sim,
                    onFrameTick = { dt -> viewModel.onEngineFrame(dt) }
                )
            )
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

            var lastX = 0f
            setOnTouchListener { _, event ->
                if (viewModel.sim.route != ScreenRoute.PLAYING) {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastX = event.x
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.x - lastX
                            lastX = event.x
                            viewModel.sim.input.garageDragDeltaX = -dx
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
