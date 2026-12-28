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
    /** Result of a document picker opened by this screen; [uri] is null when the user cancels. */
    open fun onPick(action: String, uri: Uri?, arg: String) {}
    /** Called when the activity is destroyed; a screen drops process-wide callbacks that point at it. */
    open fun onDestroy() {}
}

/** Action names that tell a screen's [Screen.onPick] which picker result arrived. */
object PickAction {
    const val STORAGE_FOLDER = "storage_folder"
    const val DOWNLOAD_FOLDER = "download_folder"
    const val IMPORT_TEXT = "import_text"
    const val EXPORT_VOCAB = "export_vocab"
    const val IMPORT_TOKENS = "import_tokens"
    const val IMPORT_CHECKPOINT = "import_checkpoint"
    const val EXPORT_CHECKPOINT = "export_checkpoint"
    const val EXPORT_HISTORY_CSV = "export_history_csv"
    const val IMPORT_HISTORY_CSV = "import_history_csv"
}

class MainActivity : AppCompatActivity() {
    private lateinit var tabBar: android.widget.GridLayout
    private lateinit var content: FrameLayout
    private lateinit var screens: List<Screen>
    private val tabButtons = ArrayList<TextView>()
    private var current = 0
    private val handler = Handler(Looper.getMainLooper())
    /** A document-picker request in flight; kept in the saved instance state so the result reaches its screen after an activity recreation. */
    private data class PickRequest(val code: Int, val tab: Int, val action: String, val arg: String)
    private var pendingPick: PickRequest? = null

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
        val savedPick = savedInstanceState?.getStringArray(KEY_PICK)
        if (savedPick != null && savedPick.size == 4) {
            val code = savedPick[0].toIntOrNull()
            val tab = savedPick[1].toIntOrNull()
            if (code != null && tab != null && tab in screens.indices) pendingPick = PickRequest(code, tab, savedPick[2], savedPick[3])
        }
        // A recreated activity stays on the tab it showed; otherwise the notification extra (open_tab) picks the tab.
        val savedTab = savedInstanceState?.getInt(KEY_TAB, -1) ?: -1
        val openTab = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        val tab = when {
            savedTab in screens.indices -> savedTab
            openTab in screens.indices -> openTab
            else -> 0
        }
        selectTab(tab)
        Updates.autoStart(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, current)
        pendingPick?.let { outState.putStringArray(KEY_PICK, arrayOf(it.code.toString(), it.tab.toString(), it.action, it.arg)) }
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

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        if (::screens.isInitialized) for (s in screens) s.onDestroy()
        super.onDestroy()
    }

    fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    /** Starts the picker; false (with the request cleared) when no picker activity can handle it. */
    private fun startPicker(intent: Intent, req: Int): Boolean = try {
        @Suppress("DEPRECATION") startActivityForResult(intent, req)
        true
    } catch (e: Exception) {
        pendingPick = null
        toast("No document picker is available")
        false
    }

    /** Opens the system document picker; the result goes to [screen].onPick(action, uri, arg). */
    fun pickOpenFile(screen: Screen, action: String, mime: String = "*/*", arg: String = ""): Boolean {
        val tab = screens.indexOf(screen)
        if (tab !in screens.indices) return false
        pendingPick = PickRequest(REQ_OPEN, tab, action, arg)
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        return startPicker(i, REQ_OPEN)
    }

    fun pickTree(screen: Screen, action: String, arg: String = ""): Boolean {
        val tab = screens.indexOf(screen)
        if (tab !in screens.indices) return false
        pendingPick = PickRequest(REQ_TREE, tab, action, arg)
        return startPicker(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_TREE)
    }

    fun createDoc(name: String, screen: Screen, action: String, arg: String = "", mime: String = "application/octet-stream"): Boolean {
        val tab = screens.indexOf(screen)
        if (tab !in screens.indices) return false
        pendingPick = PickRequest(REQ_CREATE, tab, action, arg)
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }
        return startPicker(i, REQ_CREATE)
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
        if (requestCode != REQ_OPEN && requestCode != REQ_TREE && requestCode != REQ_CREATE) return
        val p = pendingPick
        pendingPick = null
        if (p == null || p.code != requestCode || p.tab !in screens.indices) return
        if (current != p.tab) selectTab(p.tab)
        screens[p.tab].onPick(p.action, uri, p.arg)
    }

    companion object {
        const val REQ_OPEN = 1001
        const val REQ_TREE = 1002
        const val REQ_CREATE = 1003
        const val EXTRA_OPEN_TAB = "open_tab"
        private const val KEY_TAB = "ima_tab"
        private const val KEY_PICK = "ima_pick"
    }
}
