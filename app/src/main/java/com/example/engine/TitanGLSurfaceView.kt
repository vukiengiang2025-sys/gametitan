package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import com.example.domain.model.MechRosterItem
import kotlin.math.abs

class TitanGLSurfaceView(
    context: Context,
    simulation: GameSimulation?,
    previewOnly: Boolean = false
) : GLSurfaceView(context) {

    val renderer: TitanGLRenderer
    private var nativeWidth = 0
    private var nativeHeight = 0
    private var appliedScale = 1.0f

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        renderer = TitanGLRenderer(simulation, previewOnly, context.assets)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        renderer.isLowRamDevice = am?.isLowRamDevice == true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            nativeWidth = w
            nativeHeight = h
            applyFixedResolutionBuffer()
        }
    }

    fun applyResolutionScale(scale: Float) {
        val clamped = scale.coerceIn(0.60f, 1.0f)
        if (abs(clamped - appliedScale) < 0.02f) return
        appliedScale = clamped
        applyFixedResolutionBuffer()
    }

    private fun applyFixedResolutionBuffer() {
        if (nativeWidth <= 0 || nativeHeight <= 0) return
        val targetW = (nativeWidth * appliedScale).toInt().coerceAtLeast(320)
        val targetH = (nativeHeight * appliedScale).toInt().coerceAtLeast(240)
        holder.setFixedSize(targetW, targetH)
    }

    fun updatePreviewMech(mech: MechRosterItem?) {
        renderer.previewMech = mech
    }
}
