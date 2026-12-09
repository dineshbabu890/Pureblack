package com.dinesh.pureblack.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.dinesh.pureblack.R
import com.dinesh.pureblack.config.ConfigRepository
import com.dinesh.pureblack.databinding.ActivityMainBinding
import com.dinesh.pureblack.model.AppExclusionRules
import com.dinesh.pureblack.model.AppMode
import com.dinesh.pureblack.model.PureBlackConfig
import com.dinesh.pureblack.root.RootRroController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: ConfigRepository
    private val rroController = RootRroController()
    private lateinit var adapter: AppListAdapter

    private var currentConfig: PureBlackConfig = PureBlackConfig()
    private var allApps: List<AppEntry> = emptyList()
    private var searchQuery: String = ""
    private var activeFilter: FilterTab = FilterTab.ALL
    private var ignoreRroSwitchCallback = false

    private enum class FilterTab { ALL, ACTIVE, EXCLUDED }

    private val exportPresetLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(currentConfig.toJsonString().toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(this, "Preset exported", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "Export failed: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    private val importPresetLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Empty file")
            val imported = PureBlackConfig.fromJsonString(raw)
            repository.save(imported)
            currentConfig = imported
            syncSlidersFromConfig()
            refreshAppModesFromConfig()
            Toast.makeText(this, "Preset imported", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "Import failed: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = ConfigRepository(this)
        currentConfig = repository.load()

        setupRroControls()
        setupSlidersAndPresets()
        setupAppList()
        loadInstalledApps()
        refreshRroStatus()
    }

    private fun setupRroControls() {
        binding.switchRro.setOnCheckedChangeListener { _, isChecked ->
            if (ignoreRroSwitchCallback) return@setOnCheckedChangeListener
            binding.switchRro.isEnabled = false
            lifecycleScope.launch {
                val status = rroController.setOverlayEnabled(isChecked)
                applyRroStatus(status)
            }
        }
    }

    private fun refreshRroStatus() {
        lifecycleScope.launch {
            val status = rroController.inspectStatus()
            applyRroStatus(status)
        }
    }

    private fun applyRroStatus(status: com.dinesh.pureblack.root.RroStatus) {
        ignoreRroSwitchCallback = true
        binding.switchRro.isChecked = status.overlayEnabled
        binding.switchRro.isEnabled = status.overlayInstalled
        binding.tvRroStatus.text = status.message
        ignoreRroSwitchCallback = false
    }

    private fun setupSlidersAndPresets() {
        syncSlidersFromConfig()

        binding.sliderLuminance.addOnChangeListener { _, value, fromUser ->
            binding.tvLuminanceValue.text = String.format(Locale.US, "%.2f", value)
            if (fromUser) {
                currentConfig = repository.updateThresholds(value, currentConfig.saturationCap)
            }
        }

        binding.sliderSaturation.addOnChangeListener { _, value, fromUser ->
            binding.tvSaturationValue.text = String.format(Locale.US, "%.2f", value)
            if (fromUser) {
                currentConfig = repository.updateThresholds(currentConfig.luminanceThreshold, value)
            }
        }

        binding.btnExportJson.setOnClickListener {
            exportPresetLauncher.launch("pureblack-preset.json")
        }

        binding.btnImportJson.setOnClickListener {
            importPresetLauncher.launch(arrayOf("application/json", "text/plain"))
        }
    }

    private fun syncSlidersFromConfig() {
        binding.sliderLuminance.value = currentConfig.luminanceThreshold.coerceIn(0.02f, 0.25f)
        binding.tvLuminanceValue.text = String.format(Locale.US, "%.2f", currentConfig.luminanceThreshold)
        binding.sliderSaturation.value = currentConfig.saturationCap.coerceIn(0.00f, 0.35f)
        binding.tvSaturationValue.text = String.format(Locale.US, "%.2f", currentConfig.saturationCap)
    }

    private fun setupAppList() {
        adapter = AppListAdapter { pkg, mode ->
            currentConfig = repository.setAppMode(pkg, mode)
            refreshAppModesFromConfig()
        }
        binding.rvApps.layoutManager = LinearLayoutManager(this)
        binding.rvApps.adapter = adapter

        binding.etSearch.doAfterTextChanged { editable ->
            searchQuery = editable?.toString()?.trim().orEmpty()
            applyFilter()
        }

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            activeFilter = when (checkedIds.firstOrNull()) {
                R.id.chipActive -> FilterTab.ACTIVE
                R.id.chipExcluded -> FilterTab.EXCLUDED
                else -> FilterTab.ALL
            }
            applyFilter()
        }
    }

    private fun loadInstalledApps() {
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val pm = packageManager
                val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val launchablePackages = pm.queryIntentActivities(launcherIntent, 0)
                    .mapNotNull { it.activityInfo?.packageName }
                    .toSet()

                launchablePackages.mapNotNull { pkg ->
                    if (pkg == packageName) return@mapNotNull null
                    runCatching {
                        val info = pm.getApplicationInfo(pkg, 0)
                        val label = pm.getApplicationLabel(info)?.toString().orEmpty().ifBlank { pkg }
                        val icon = runCatching { pm.getApplicationIcon(info) }.getOrNull()
                        val excluded = AppExclusionRules.isDefaultExcluded(info)
                        val savedMode = currentConfig.modeFor(pkg)
                        AppEntry(
                            packageName = pkg,
                            label = label,
                            icon = icon,
                            isAutoExcluded = excluded,
                            mode = savedMode
                        )
                    }.getOrNull()
                }.sortedWith(
                    compareByDescending<AppEntry> { it.mode != AppMode.OFF }
                        .thenBy { it.isAutoExcluded }
                        .thenBy { it.label.lowercase(Locale.ROOT) }
                )
            }
            allApps = loaded
            applyFilter()
        }
    }

    private fun refreshAppModesFromConfig() {
        allApps = allApps.map { entry ->
            entry.copy(mode = currentConfig.modeFor(entry.packageName))
        }
        applyFilter()
    }

    private fun applyFilter() {
        val q = searchQuery.lowercase(Locale.ROOT)
        val filtered = allApps.filter { entry ->
            val matchesTab = when (activeFilter) {
                FilterTab.ALL -> !entry.isAutoExcluded || entry.mode != AppMode.OFF
                FilterTab.ACTIVE -> entry.mode != AppMode.OFF
                FilterTab.EXCLUDED -> entry.isAutoExcluded
            }
            val matchesQuery = q.isEmpty() ||
                entry.label.lowercase(Locale.ROOT).contains(q) ||
                entry.packageName.lowercase(Locale.ROOT).contains(q)
            matchesTab && matchesQuery
        }
        adapter.submitList(filtered)
    }
}
