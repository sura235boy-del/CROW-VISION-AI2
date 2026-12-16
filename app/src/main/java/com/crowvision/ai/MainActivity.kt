package com.crowvision.ai

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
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
        root.addView(previewView, FrameLayout.LayoutParams(-1, -1))

        panelLayer = FrameLayout(this)
        root.addView(panelLayer, FrameLayout.LayoutParams(-1, -1))

        createToolbar()
        createBottomBar()
        setContentView(root)

        addVirtualScreen()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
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
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = rounded(0xEE101827.toInt(), 14)
        }

        val title = TextView(this).apply {
            text = "CROW VISION AI"
            textSize = 14f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        bar.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))
        bar.addView(makeButton("+ SCREEN") { addVirtualScreen() })

        bar.addView(makeButton("HIDE") {
            panels.forEach { it.visibility = View.GONE }
        })

        root.addView(
            bar,
            FrameLayout.LayoutParams(-1, dp(58), Gravity.TOP).apply {
                setMargins(dp(8), dp(8), dp(8), 0)
            }
        )
    }

    private fun createBottomBar() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(5), dp(6), dp(5))
            background = rounded(0xEE101827.toInt(), 14)
        }

        bar.addView(makeButton("SHOW") {
            panels.forEach { it.visibility = View.VISIBLE }
        })

        bar.addView(makeButton("REMOVE ALL") {
            panels.forEach { panelLayer.removeView(it) }
            panels.clear()
        })

        root.addView(
            bar,
            FrameLayout.LayoutParams(-1, dp(54), Gravity.BOTTOM).apply {
                setMargins(dp(8), 0, dp(8), dp(8))
            }
        )
    }

    private fun addVirtualScreen() {
        panelNumber++

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF142438.toInt(), 14)
            elevation = dp(12).toFloat()
            clipToOutline = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(5), 0)
            setBackgroundColor(0xFF087FA8.toInt())
        }

        val heading = TextView(this).apply {
            text = "CROW SCREEN $panelNumber • DRAG"
            textSize = 12f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        header.addView(heading, LinearLayout.LayoutParams(0, dp(38), 1f))

        header.addView(makeButton("×") {
            panelLayer.removeView(panel)
            panels.remove(panel)
        })

        panel.addView(header)

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setBackgroundColor(0xFF203449.toInt())
        }

        val address = EditText(this).apply {
            setSingleLine(true)
            textSize = 13f
            setTextColor(Color.WHITE)
            setHintTextColor(0xFFB7C8D8.toInt())
            hint = "Enter website address"
            setPadding(dp(8), 0, dp(8), 0)
            setBackground(rounded(0xFF304A60.toInt(), 7))
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
        }

        addressRow.addView(address, LinearLayout.LayoutParams(0, dp(40), 1f))

        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl("https://www.google.com")
        }

        fun goToAddress() {
            var url = address.text.toString().trim()
            if (url.isBlank()) return

            if (!url.contains("://")) {
                url = if (url.contains(".") && !url.contains(" ")) {
                    "https://$url"
                } else {
                    "https://www.google.com/search?q=" +
                        java.net.URLEncoder.encode(url, "UTF-8")
                }
            }

            web.loadUrl(url)
            address.clearFocus()
        }

        addressRow.addView(makeButton("GO") { goToAddress() })

        address.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                event?.keyCode == KeyEvent.KEYCODE_ENTER
            ) {
                goToAddress()
                true
            } else {
                false
            }
        }

        panel.addView(addressRow)

        val webHolder = FrameLayout(this)
        webHolder.addView(web, FrameLayout.LayoutParams(-1, -1))
        panel.addView(webHolder, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(3), dp(4), dp(3))
            setBackgroundColor(0xFF142438.toInt())
        }

        controls.addView(makeButton("BACK") {
            if (web.canGoBack()) web.goBack()
        })

        controls.addView(makeButton("REFRESH") { web.reload() })

        controls.addView(makeButton("FORWARD") {
            if (web.canGoForward()) web.goForward()
        })

        panel.addView(controls)

        header.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f
            var startY = 0f
            var downX = 0f
            var downY = 0f

            override fun onTouch(view: View, event: android.view.MotionEvent): Boolean {
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startX = panel.x
                        startY = panel.y
                        panel.bringToFront()
                        return true
                    }

                    android.view.MotionEvent.ACTION_MOVE -> {
                        panel.x = (startX + event.rawX - downX).coerceIn(
                            0f,
                            (root.width - panel.width).toFloat().coerceAtLeast(0f)
                        )

                        panel.y = (startY + event.rawY - downY).coerceIn(
                            dp(68).toFloat(),
                            (root.height - panel.height - dp(60))
                                .toFloat().coerceAtLeast(dp(68).toFloat())
                        )

                        return true
                    }
                }
                return true
            }
        })

        val params = FrameLayout.LayoutParams(dp(330), dp(390)).apply {
            leftMargin = dp(12 + ((panelNumber - 1) % 2) * 10)
            topMargin = dp(76 + ((panelNumber - 1) % 3) * 18)
        }

        panelLayer.addView(panel, params)
        panels.add(panel)
        panels.forEach { it.visibility = View.VISIBLE }
    }

    private fun makeButton(label: String, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = rounded(0xFF17658A.toInt(), 7)
            isClickable = true
            setOnClickListener { action() }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(38)
            ).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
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
            val provider = future.get()
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(previewView.surfaceProvider)

            try {
                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview
                )
            } catch (_: Exception) {
                Toast.makeText(this, "Camera could not start", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }
}
