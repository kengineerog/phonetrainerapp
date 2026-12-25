package com.iqmax.ima

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

abstract class Screen(val act: MainActivity) {
    abstract val title: String
    abstract fun build(): View
    open fun refresh() {}
}

class MainActivity : AppCompatActivity() {
    private lateinit var tabBar: android.widget.GridLayout
    private lateinit var content: FrameLayout
    private lateinit var screens: List<Screen>
    private val tabButtons = ArrayList<TextView>()
    private var current = 0
    private val handler = Handler(Looper.getMainLooper())
    private var pendingOpen: ((Uri?) -> Unit)? = null
    private var pendingTree: ((Uri?) -> Unit)? = null
    private var pendingCreate: ((Uri?) -> Unit)? = null

    private val ticker = object : Runnable {
        override fun run() {
            screens.getOrNull(current)?.refresh()
            handler.postDelayed(this, 1500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Engine.init(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Palette.card)
            setPadding(dp(12f), dp(10f), dp(12f), dp(8f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "IMA"
            textSize = 20f
            setTextColor(Palette.accent)
            typeface = android.graphics.Typeface.MONOSPACE
            setPadding(0, 0, dp(10f), 0)
        }
        val sub = TextView(this).apply {
            text = "Iq-Max-Autocomplete · binary trainer"
            textSize = 11f
            setTextColor(Palette.dim)
        }
        header.addView(logo)
        header.addView(sub, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        tabBar = android.widget.GridLayout(this).apply {
            columnCount = 4
            setBackgroundColor(Palette.card)
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
        }
        root.addView(tabBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 7001)
        }

        screens = listOf(
            DashboardScreen(this), DatasetsScreen(this), VocabularyScreen(this), TrainingScreen(this),
            HardwareScreen(this), ExperimentsScreen(this), CheckpointsScreen(this), SettingsScreen(this)
        )
        for ((i, s) in screens.withIndex()) {
            val b = TextView(this).apply {
                text = "${i + 1} ${s.title}"
                textSize = 11.5f
                gravity = Gravity.CENTER
                setPadding(dp(2f), dp(8f), dp(2f), dp(8f))
                setOnClickListener { selectTab(i) }
            }
            val lp = android.widget.GridLayout.LayoutParams(
                android.widget.GridLayout.spec(i / 4), android.widget.GridLayout.spec(i % 4, 1f))
            lp.width = 0
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            lp.setMargins(dp(2f), dp(2f), dp(2f), dp(2f))
            tabBar.addView(b, lp)
            tabButtons.add(b)
        }
        val openTab = intent?.getIntExtra(EXTRA_OPEN_TAB, 0) ?: 0
        selectTab(if (openTab in screens.indices) openTab else 0)
        Updates.autoStart(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val openTab = intent.getIntExtra(EXTRA_OPEN_TAB, -1)
        if (openTab in screens.indices) selectTab(openTab)
    }

    fun selectTab(i: Int) {
        if (i !in screens.indices) return
        current = i
        for ((idx, b) in tabButtons.withIndex()) {
            val on = idx == i
            b.setTextColor(if (on) Palette.bg else Palette.dim)
            b.background = GradientDrawable().apply {
                cornerRadius = dp(6f).toFloat()
                setColor(if (on) Palette.accent else Color.TRANSPARENT)
            }
            b.typeface = if (on) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        content.removeAllViews()
        val v = screens[i].build()
        content.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        screens[i].refresh()
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, 800)
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, 500)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    fun pickOpenFile(mime: String = "*/*", onUri: (Uri?) -> Unit) {
        pendingOpen = onUri
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        @Suppress("DEPRECATION") startActivityForResult(i, REQ_OPEN)
    }

    fun pickTree(onUri: (Uri?) -> Unit) {
        pendingTree = onUri
        @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_TREE)
    }

    fun createDoc(name: String, mime: String = "application/octet-stream", onUri: (Uri?) -> Unit) {
        pendingCreate = onUri
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }
        @Suppress("DEPRECATION") startActivityForResult(i, REQ_CREATE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        val uri = if (resultCode == RESULT_OK) data?.data else null
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (e: Exception) { /* not persistable: fine for one-shot reads */ }
        }
        when (requestCode) {
            REQ_OPEN -> { pendingOpen?.invoke(uri); pendingOpen = null }
            REQ_TREE -> { pendingTree?.invoke(uri); pendingTree = null }
            REQ_CREATE -> { pendingCreate?.invoke(uri); pendingCreate = null }
        }
    }

    companion object {
        const val REQ_OPEN = 1001
        const val REQ_TREE = 1002
        const val REQ_CREATE = 1003
        const val EXTRA_OPEN_TAB = "open_tab"
    }
}
