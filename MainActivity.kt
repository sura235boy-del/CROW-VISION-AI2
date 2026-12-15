package com.crowvision.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private val requestCamera = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else Toast.makeText(this, "Camera permission is required for live preview.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        root.setBackgroundColor(0xFF080D16.toInt())

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        root.addView(previewView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val header = TextView(this).apply {
            text = "CROW VISION AI  •  CAMERA MODE"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(22, 22, 22, 22)
            setBackgroundColor(0x9908101D.toInt())
        }
        val headerParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        )
        root.addView(header, headerParams)

        val panel = TextView(this).apply {
            text = "VIRTUAL PANEL\n\nTouch this panel to move it.\n\nCamera preview is active behind this overlay."
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xAA123A56.toInt())
            elevation = 12f
        }
        val panelParams = FrameLayout.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.72f).toInt(),
            (resources.displayMetrics.heightPixels * 0.28f).toInt(),
            Gravity.CENTER
        )
        root.addView(panel, panelParams)

        var downX = 0f
        var downY = 0f
        panel.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX - view.x
                    downY = event.rawY - view.y
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val parent = view.parent as View
                    view.x = (event.rawX - downX).coerceIn(0f, (parent.width - view.width).toFloat())
                    view.y = (event.rawY - downY).coerceIn(70f, (parent.height - view.height).toFloat())
                    true
                }
                else -> true
            }
        }

        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            requestCamera.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview
                )
            } catch (exc: Exception) {
                Toast.makeText(this, "Could not start camera: ${exc.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }
}
