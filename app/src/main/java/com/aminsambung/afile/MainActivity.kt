package com.aminsambung.afile

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MainActivity : AppCompatActivity() {

    private var currentPath: String = Environment.getExternalStorageDirectory().absolutePath
    private var showHidden: Boolean = false
    private var sortBy: Int = 0
    private var selectedEntry: FileEntry? = null

    private lateinit var tvPathBadge: TextView
    private lateinit var tvStorageInfo: TextView
    private lateinit var pbStorage: ProgressBar
    private lateinit var adapter: FileAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPathBadge = findViewById(R.id.tvPathBadge)
        tvStorageInfo = findViewById(R.id.tvStorageInfo)
        pbStorage = findViewById(R.id.pbStorage)

        val rv = findViewById<RecyclerView>(R.id.rvFiles)
        rv.layoutManager = LinearLayoutManager(this)
        adapter = FileAdapter(
            onClick = { entry ->
                currentPath = entry.path
                loadDirectory()
            },
            onSelect = { entry ->
                selectedEntry = entry
            }
        )
        rv.adapter = adapter

        checkStoragePermission()
        setupToolbarActions()
        loadDirectory()
    }

    private fun checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun loadDirectory() {
        tvPathBadge.text = if (currentPath == Environment.getExternalStorageDirectory().absolutePath) {
            "Penyimpanan internal"
        } else {
            File(currentPath).name.ifEmpty { currentPath }
        }

        try {
            val statsJson = JSONObject(RustBridge.getStorageStats(currentPath))
            val total = statsJson.optLong("total", 0L)
            val free = statsJson.optLong("free", 0L)
            if (total > 0) {
                val usedPct = (((total - free) * 100) / total).toInt()
                pbStorage.progress = usedPct
                val freeGb = free / (1024.0 * 1024 * 1024)
                val totalGb = total / (1024.0 * 1024 * 1024)
                tvStorageInfo.text = String.format("Bebas %.1fGB/%.1fGB", freeGb, totalGb)
            }
        } catch (_: Exception) {}

        val raw = RustBridge.listDir(currentPath, showHidden, sortBy)
        val arr = JSONArray(raw)
        val list = mutableListOf<FileEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                FileEntry(
                    name = o.getString("name"),
                    path = o.getString("path"),
                    isDir = o.getBoolean("is_dir"),
                    size = o.getLong("size"),
                    modified = o.getLong("modified"),
                    childDirs = o.getInt("child_dirs"),
                    childFiles = o.getInt("child_files")
                )
            )
        }
        adapter.submitList(list)
    }

    private fun setupToolbarActions() {
        findViewById<Button>(R.id.btnUp).setOnClickListener {
            val parent = File(currentPath).parentFile
            if (parent != null) {
                currentPath = parent.absolutePath
                loadDirectory()
            }
        }

        findViewById<Button>(R.id.btnNewFolder).setOnClickListener {
            showInputDialog("Folder Baru") { name ->
                val ok = RustBridge.createDir("$currentPath/$name")
                toast(if (ok) "Folder dibuat" else "Gagal membuat folder")
                loadDirectory()
            }
        }

        findViewById<Button>(R.id.btnNewFile).setOnClickListener {
            showInputDialog("File Teks Baru") { name ->
                val ok = RustBridge.createFile("$currentPath/$name")
                toast(if (ok) "File dibuat" else "Gagal membuat file")
                loadDirectory()
            }
        }

        findViewById<Button>(R.id.btnRename).setOnClickListener {
            val target = selectedEntry ?: return@setOnClickListener toast("Pilih item dulu")
            showInputDialog("Ganti Nama", target.name) { newName ->
                val dst = "${File(target.path).parent}/$newName"
                val ok = RustBridge.renamePath(target.path, dst)
                toast(if (ok) "Nama diubah" else "Gagal ganti nama")
                loadDirectory()
            }
        }

        findViewById<Button>(R.id.btnDelete).setOnClickListener {
            val target = selectedEntry ?: return@setOnClickListener toast("Pilih item dulu")
            AlertDialog.Builder(this)
                .setTitle("Hapus ${target.name}?")
                .setPositiveButton("Hapus") { _, _ ->
                    val ok = RustBridge.deletePath(target.path)
                    toast(if (ok) "Terhapus" else "Gagal menghapus")
                    selectedEntry = null
                    loadDirectory()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        findViewById<Button>(R.id.btnHidden).setOnClickListener {
            showHidden = !showHidden
            toast(if (showHidden) "File tersembunyi ditampilkan" else "File tersembunyi disembunyikan")
            loadDirectory()
        }

        findViewById<Button>(R.id.btnSort).setOnClickListener {
            sortBy = (sortBy + 1) % 3
            val label = when (sortBy) { 1 -> "Terbaru"; 2 -> "Terbesar"; else -> "Nama A-Z" }
            toast("Sortir: $label")
            loadDirectory()
        }
    }

    private fun showInputDialog(title: String, defaultText: String = "", onOk: (String) -> Unit) {
        val input = EditText(this).apply { setText(defaultText) }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                val txt = input.text.toString().trim()
                if (txt.isNotEmpty()) onOk(txt)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
