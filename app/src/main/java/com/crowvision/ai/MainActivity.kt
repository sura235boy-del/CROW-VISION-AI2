package com.crowvision.ai

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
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

    private lateinit var root: FrameLayout
    private lateinit var previewView: PreviewView
    private lateinit var panelLayer: FrameLayout

    private val panels = mutableListOf<LinearLayout>()
    private var hidden = false
    private var panelNumber = 0

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else Toast.makeText(this, "Camera permission required", Toast.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        root = FrameLayout(this)

        previewView = PreviewView(this)
        root.addView(
            previewView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        panelLayer = FrameLayout(this)
        root.addView(
            panelLayer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        createToolbar()
        createBottomBar()
        setContentView(root)

        addVirtualScreen()

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun createToolbar() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(0xEE101827.toInt(), 14)
        }

        val title = TextView(this).apply {
            text = "CROW VISION AI"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        bar.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))

        bar.addView(makeButton("+ SCREEN") {
            addVirtualScreen()
        })

        bar.addView(makeButton("HIDE") {
            hidden = !hidden
            panels.forEach { it.visibility = if (hidden) View.GONE else View.VISIBLE }
        })

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            dp(60),
            Gravity.TOP
        ).apply {
            setMargins(dp(8), dp(8), dp(8), 0)
        }

        root.addView(bar, params)
    }

    private fun createBottomBar() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = rounded(0xEE101827.toInt(), 14)
        }

        bar.addView(makeButton("SHOW SCREENS") {
            hidden = false
            panels.forEach { it.visibility = View.VISIBLE }
        })

        bar.addView(makeButton("REMOVE ALL") {
            panels.forEach { panelLayer.removeView(it) }
            panels.clear()
        })

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            dp(58),
            Gravity.BOTTOM
        ).apply {
            setMargins(dp(8), 0, dp(8), dp(8))
        }

        root.addView(bar, params)
    }

    private fun addVirtualScreen() {
        panelNumber++

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xEE142438.toInt(), 16)
            elevation = dp(12).toFloat()
            clipToOutline = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(6), 0)
            setBackgroundColor(0xFF087FA8.toInt())
        }

        val heading = TextView(this).apply {
            text = "VIRTUAL SCREEN $panelNumber"
            textSize = 13f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        header.addView(heading, LinearLayout.LayoutParams(0, dp(44), 1f))

        header.addView(makeButton("×") {
            panelLayer.removeView(panel)
            panels.remove(panel)
        })

        panel.addView(header)

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val monitor = TextView(this).apply {
            text = "CROW DISPLAY\n\nYour virtual workspace"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = rounded(0xFF203D59.toInt(), 10)
        }

        body.addView(
            monitor,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val info = TextView(this).apply {
            text = "Drag the blue title bar to move this screen"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(0xFFB8D7EA.toInt())
        }

        body.addView(info, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(30)
        ))

        panel.addView(body)

        header.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f
            var startY = 0f
            var downX = 0f
            var downY = 0f

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startX = panel.x
                        startY = panel.y
                        panel.bringToFront()
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        panel.x = (startX + event.rawX - downX)
                            .coerceIn(0f, (root.width - panel.width).toFloat().coerceAtLeast(0f))
                        panel.y = (startY + event.rawY - downY)
                            .coerceIn(dp(70).toFloat(), (root.height - panel.height - dp(65)).toFloat().coerceAtLeast(dp(70).toFloat()))
                        return true
                    }
                }
                return true
            }
        })

        val params = FrameLayout.LayoutParams(
            dp(300),
            dp(220)
        ).apply {
            leftMargin = dp(16 + ((panelNumber - 1) % 3) * 12)
            topMargin = dp(100 + ((panelNumber - 1) % 4) * 25)
        }

        panelLayer.addView(panel, params)
        panels.add(panel)

        hidden = false
        panels.forEach { it.visibility = View.VISIBLE }
    }

    private fun makeButton(label: String, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(0xFF17658A.toInt(), 8)
            isClickable = true
            setOnClickListener { action() }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(42)
            ).apply {
                setMargins(dp(3), 0, dp(3), 0)
            }
            layoutParams = params
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)

        future.addListener({
            val cameraProvider = future.get()
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(previewView.surfaceProvider)

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview
                )
            } catch (e: Exception) {
                Toast.makeText(this, "Camera could not start", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }
}
