package com.gru.app.core.equations

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.gru.app.core.model.Latex
import org.json.JSONObject

private const val PAGE = "file:///android_asset/katex/show.html"

/**
 * One equation drawn by KaTeX from the app's assets. [onDrawn] gets the height in dp, or null when the LaTeX cannot
 * be drawn. It takes no touches, so the screen around it scrolls as usual.
 */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class EquationView(
    context: Context,
    private val onDrawn: (Int?) -> Unit,
) : WebView(context) {
    private var ready = false
    private var wanted: Pair<String, Int>? = null

    init {
        settings.javaScriptEnabled = true
        settings.blockNetworkLoads = true
        settings.allowContentAccess = false
        settings.allowFileAccess = false
        setBackgroundColor(Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false
        // A screen reader says the description, not the pieces KaTeX lays out.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        isFocusable = false
        webViewClient =
            object : WebViewClient() {
                override fun onPageFinished(
                    view: WebView,
                    url: String,
                ) {
                    ready = true
                    draw()
                }

                // The page is the only thing this view ever shows.
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ) = true
            }
        loadUrl(PAGE)
    }

    /** Draws [latex] in the colour [argb]. */
    fun show(
        latex: String,
        argb: Int,
    ) {
        if (wanted == latex to argb) return
        contentDescription = Latex.spoken(latex)
        wanted = latex to argb
        if (ready) draw()
    }

    // It only shows; scrolling and taps belong to what is around it.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent) = false

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = View::class.java.name
        info.contentDescription = contentDescription
    }

    private fun draw() {
        val (latex, argb) = wanted ?: return
        val colour = "#%06x".format(argb and 0xFFFFFF)
        // Quoted as JSON, so nothing in the LaTeX can end the string and run.
        evaluateJavascript("show(${JSONObject.quote(latex)}, '$colour')") { height ->
            onDrawn(height.toIntOrNull()?.takeIf { it > 0 })
        }
    }
}
