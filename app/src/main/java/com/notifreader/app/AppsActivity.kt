package com.notifreader.app

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.widget.doAfterTextChanged

/** Lists every app on the phone with a switch: switched on = notifications are read aloud. */
class AppsActivity : AppCompatActivity() {

    private class AppItem(val pkg: String, val label: String, val icon: Drawable)

    private class Holder(val icon: ImageView, val name: TextView, val sw: SwitchCompat)

    private lateinit var prefs: Prefs
    private lateinit var titleView: TextView
    private lateinit var listView: ListView
    private val selected = HashSet<String>()
    private var all: List<AppItem> = emptyList()
    private var shown: List<AppItem> = emptyList()
    private val adapter = Adapter()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        selected.addAll(prefs.enabledApps)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), 0)
        }
        titleView = TextView(this).apply {
            text = "Loading apps..."
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(titleView)

        val infoView = TextView(this).apply {
            text = "Switch on the apps whose notifications should be read aloud."
            textSize = 14f
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(infoView)

        val search = EditText(this).apply {
            hint = "Search apps"
            setSingleLine(true)
        }
        search.doAfterTextChanged { applyFilter(it?.toString().orEmpty()) }
        root.addView(search)

        listView = ListView(this).apply {
            adapter = this@AppsActivity.adapter
            divider = null
        }
        root.addView(
            listView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        setContentView(root)

        Thread {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val found = pm.queryIntentActivities(intent, 0)
            val items = found
                .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
                .distinctBy { it.pkg }
                .filter { it.pkg != packageName }
                .sortedWith(compareBy({ it.pkg !in selected }, { it.label.lowercase() }))
            runOnUiThread {
                all = items
                applyFilter("")
                updateTitle()
            }
        }.start()
    }

    private fun updateTitle() {
        titleView.text = "Choose apps (${selected.size} selected)"
    }

    private fun applyFilter(query: String) {
        val q = query.trim().lowercase()
        shown = if (q.isEmpty()) all else all.filter { it.label.lowercase().contains(q) }
        adapter.notifyDataSetChanged()
    }

    private fun toggle(pkg: String, on: Boolean) {
        if (on) selected.add(pkg) else selected.remove(pkg)
        prefs.enabledApps = selected
        updateTitle()
    }

    private inner class Adapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int): Any = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val row: LinearLayout
            val holder: Holder
            if (convertView == null) {
                row = LinearLayout(this@AppsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(8))
                }
                val icon = ImageView(this@AppsActivity)
                row.addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)))
                val name = TextView(this@AppsActivity).apply {
                    textSize = 16f
                    setPadding(dp(12), 0, dp(12), 0)
                }
                row.addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                val sw = SwitchCompat(this@AppsActivity)
                row.addView(sw)
                holder = Holder(icon, name, sw)
                row.tag = holder
            } else {
                row = convertView as LinearLayout
                holder = row.tag as Holder
            }
            val item = shown[position]
            holder.icon.setImageDrawable(item.icon)
            holder.name.text = item.label
            holder.sw.setOnCheckedChangeListener(null)
            holder.sw.isChecked = item.pkg in selected
            holder.sw.setOnCheckedChangeListener { _, on -> toggle(item.pkg, on) }
            row.setOnClickListener { holder.sw.toggle() }
            return row
        }
    }
}
