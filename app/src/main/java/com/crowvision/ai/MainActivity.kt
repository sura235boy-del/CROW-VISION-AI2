
package com.crowvision.ai

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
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
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.hypot

class MainActivity : ComponentActivity() {

    private lateinit var root: FrameLayout
    private lateinit var previewView: PreviewView
    private lateinit var panelLayer: FrameLayout
    private lateinit var handStatus: TextView

    private val panels = mutableListOf<LinearLayout>()
    private var panelNumber = 0

    private var handLandmarker: HandLandmarker? = null
    private lateinit var cameraExecutor: ExecutorService

    private var lastTimestamp = 0L
    private var isPinching = false
    private var grabbedPanel: LinearLayout? = null
    private var grabOffsetX = 0f
    private var grabOffsetY = 0f
    private var lastStatus = ""

    private data class HandSample(
        val detected: Boolean,
        val x: Float = 0f,
        val y: Float = 0f,
        val pinching: Boolean = false
    )

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else Toast.makeText(this, "Camera permission required", Toast.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraExecutor = Executors.newSingleThreadExecutor()

        root = FrameLayout(this)

        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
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
            textSize = 13f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        bar.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))

        handStatus = TextView(this).apply {
            text = "HAND: STARTING"
            textSize = 9f
            setTextColor(0xFFB7E8FF.toInt())
            setPadding(dp(3), 0, dp(5), 0)
        }
        bar.addView(handStatus)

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
            grabbedPanel = null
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
            if (grabbedPanel === panel) grabbedPanel = null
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

    private fun initializeHandLandmarker() {
        if (handLandmarker != null) return

        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.VIDEO)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()

        handLandmarker = HandLandmarker.createFromOptions(this, options)
    }

    private fun startCamera() {
        try {
            initializeHandLandmarker()
        } catch (e: Exception) {
            updateStatus("HAND MODEL ERROR")
            Toast.makeText(this, "Hand model could not load", Toast.LENGTH_LONG).show()
            return
        }

        val future = ProcessCameraProvider.getInstance(this)

        future.addListener({
            val provider = future.get()

            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(previewView.surfaceProvider)

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                analyzeHand(imageProxy)
            }

            try {
                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                updateStatus("HAND: READY")
            } catch (e: Exception) {
                updateStatus("CAMERA ERROR")
                Toast.makeText(this, "Camera could not start", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeHand(imageProxy: androidx.camera.core.ImageProxy) {
        var mpImage: com.google.mediapipe.framework.image.MPImage? = null

        try {
            val bitmap = imageProxy.toBitmap()
            mpImage = BitmapImageBuilder(bitmap).build()

            val processingOptions = ImageProcessingOptions.builder()
                .setRotationDegrees(imageProxy.imageInfo.rotationDegrees)
                .build()

            val timestamp = maxOf(SystemClock.uptimeMillis(), lastTimestamp + 1)
            lastTimestamp = timestamp

            val result = handLandmarker?.detectForVideo(
                mpImage,
                processingOptions,
                timestamp
            )

            val hands = result?.landmarks()

            if (hands.isNullOrEmpty()) {
                runOnUiThread {
                    applyHandSample(HandSample(false))
                }
            } else {
                val landmarks = hands[0]

                val thumb = landmarks[4]
                val index = landmarks[8]

                val distance = hypot(
                    thumb.x() - index.x(),
                    thumb.y() - index.y()
                )

                val sample = HandSample(
                    detected = true,
                    x = index.x(),
                    y = index.y(),
                    pinching = distance < 0.055f
                )

                runOnUiThread {
                    applyHandSample(sample)
                }
            }
        } catch (_: Exception) {
            runOnUiThread {
                updateStatus("HAND TRACKING ERROR")
            }
        } finally {
            try {
                mpImage?.close()
            } catch (_: Exception) {
            }
            imageProxy.close()
        }
    }

    private fun applyHandSample(sample: HandSample) {
        if (!sample.detected) {
            isPinching = false
            grabbedPanel = null
            updateStatus("HAND: NOT DETECTED")
            return
        }

        val pointerX = sample.x * root.width
        val pointerY = sample.y * root.height

        if (sample.pinching) {
            if (!isPinching) {
                isPinching = true
                grabbedPanel = findPanelAt(pointerX, pointerY)

                grabbedPanel?.let { panel ->
                    grabOffsetX = pointerX - panel.x
                    grabOffsetY = pointerY - panel.y
                    panel.bringToFront()
                }
            }

            val panel = grabbedPanel

            if (panel != null && panel.parent != null) {
                panel.x = (pointerX - grabOffsetX).coerceIn(
                    0f,
                    (root.width - panel.width).toFloat().coerceAtLeast(0f)
                )

                panel.y = (pointerY - grabOffsetY).coerceIn(
                    dp(68).toFloat(),
                    (root.height - panel.height - dp(60))
                        .toFloat().coerceAtLeast(dp(68).toFloat())
                )

                updateStatus("PINCH: MOVING SCREEN")
            } else {
                updateStatus("PINCH ON A SCREEN")
            }
        } else {
            isPinching = false
            grabbedPanel = null
            updateStatus("HAND DETECTED • PINCH TO MOVE")
        }
    }

    private fun findPanelAt(x: Float, y: Float): LinearLayout? {
        return panels.asReversed().firstOrNull { panel ->
            panel.visibility == View.VISIBLE &&
                x >= panel.x &&
                x <= panel.x + panel.width &&
                y >= panel.y &&
                y <= panel.y + panel.height
        }
    }

    private fun updateStatus(message: String) {
        if (lastStatus == message) return
        lastStatus = message

        if (::handStatus.isInitialized) {
            handStatus.text = message
        }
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

    override fun onDestroy() {
        try {
            handLandmarker?.close()
        } catch (_: Exception) {
        }

        if (::cameraExecutor.isInitialized) {
            cameraExecutor.shutdown()
        }

        super.onDestroy()
    }
}
