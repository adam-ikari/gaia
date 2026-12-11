package dev.hwkbd.ime.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import dev.hwkbd.ime.ImeRuntime
import dev.hwkbd.ime.R
import dev.hwkbd.ime.ime.AppLanguages
import dev.hwkbd.ime.playground.PlaygroundActivity
import dev.hwkbd.ime.probe.KeyProbeActivity
import dev.hwkbd.ime.service.ImeService
import dev.hwkbd.ime.strategy.ImeRegistry
import dev.hwkbd.ime.telemetry.UserData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 设置页。
 *
 * ## UI 栈(2026-12-01)
 *
 * 从 `PreferenceFragmentCompat` + `res/xml/prefs.xml` 迁到 Compose + Material 3。
 * 清单的唯一声明源是 [SettingsSpec]——键、默认值、文案资源 id 都在那里，
 * `SettingsSpecTest` 拿它和 [ImeService] 实际读的键对账。
 *
 * 存储没换：仍是 `ImeRuntime.prefs`（`PreferenceManager.getDefaultSharedPreferences`），
 * 输入法服务下次 `loadPrefs` 就能读到，不需要任何迁移。
 *
 * ## 换引擎后少了三组入口(2026-10-03)
 *
 * 旧的 `dev.hwkbd.ime.engine.UserDict` 是应用自己的 JSON 用户词频，所以设置页有
 * 「导出 / 导入 / 重置 / 统计词条数」四组入口。换 librime 后：
 *
 * | 原入口 | 现在的处置 | 为什么 |
 * | --- | --- | --- |
 * | 导出用户词 | **删掉** | 词频在 LevelDB 里，格式是 librime 私有实现；解析它要引入一个不可靠的依赖 |
 * | 导入用户词 | **删掉** | 同上 |
 * | 重置用户词 | 改成「清空学习记录」 | LevelDB 可以整个目录删掉，librime 下次访问会重建 |
 * | 词典统计 | 改成只显示**目录大小与文件数** | 拿不到词条数（同上的格式问题） |
 *
 * 代价要说清：**逐词删除用户词**这个能力没了。候选栏的长按删除入口因此失效
 * （见 `dev.hwkbd.ime.strategy.InputMethod.supportsWordRemoval`）。
 */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Titan 2 首次打开设置：弹窗说明 Fn 键需设为 Ctrl（五键选字与 Ctrl 组合依赖它）。
        // 旧实现在 Fragment 的 onCreatePreferences 里写 flag，行为是同一条：只记一次，
        // 说明本身一直显示在页面顶部。
        if (Build.MODEL.contains("Titan", ignoreCase = true) &&
            !ImeRuntime.prefs.getBoolean(KEY_FN_HINT_SHOWN, false)
        ) {
            ImeRuntime.prefs.edit().putBoolean(KEY_FN_HINT_SHOWN, true).apply()
        }
        setContent { SettingsScreen() }
    }

    @Composable
    private fun SettingsScreen() {
        // 应用语言页是同一 Activity 里的第二屏:设置页本身只有一个入口,不值得再开一个 Activity。
        var showApps by rememberSaveable { mutableStateOf(false) }
        BackHandler(enabled = showApps) { showApps = false }
        val light = lightColorScheme(
            primary = colorResource(R.color.app_primary),
            secondary = colorResource(R.color.app_accent),
            background = colorResource(R.color.app_window_bg),
            surface = colorResource(R.color.app_window_bg),
        )
        val dark = darkColorScheme(
            primary = colorResource(R.color.app_primary),
            secondary = colorResource(R.color.app_accent),
            background = colorResource(R.color.app_window_bg),
            surface = colorResource(R.color.app_window_bg),
        )
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if (showApps) {
                    AppLanguageScreen(onBack = { showApps = false })
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SettingsSpec.sections) { section ->
                            Section(section, onOpenAppLanguages = { showApps = true })
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Section(section: SettingsSection, onOpenAppLanguages: () -> Unit) {
        Column {
            Text(
                text = stringResource(section.titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            section.items.forEach { item ->
                when (item) {
                    is SwitchSetting -> if (item.key == ImeService.PREF_VOICE_INPUT) {
                        VoiceSwitchRow(item)
                    } else {
                        SwitchRow(item)
                    }

                    is ListSetting -> ListRow(item)
                    is InfoSetting -> InfoRow(item)
                    is ActionSetting -> ActionRow(item, onOpenAppLanguages)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            }
        }
    }

    @Composable
    private fun SwitchRow(item: SwitchSetting) {
        var checked by rememberSaveable(item.key) {
            mutableStateOf(ImeRuntime.prefs.getBoolean(item.key, item.default))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = { next ->
                        checked = next
                        ImeRuntime.prefs.edit().putBoolean(item.key, next).apply()
                    },
                )
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = stringResource(item.titleRes), style = MaterialTheme.typography.bodyLarge)
                item.summaryRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    )
                }
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }

    /**
     * 语音开关：识别跑在本机，唯一的门槛是麦克风权限。
     *
     * IME 是 Service，不能自己弹权限框 —— 所以权限只能在这里要。权限没给时
     * 让开关保持关闭，而不是留一个「开着但长按没反应」的假状态。
     * `pendingVoiceEnable` 用 rememberSaveable，转屏/进程回收后仍然记得在等权限结果。
     */
    @Composable
    private fun VoiceSwitchRow(item: SwitchSetting) {
        val context = LocalContext.current
        var checked by rememberSaveable(item.key) {
            mutableStateOf(ImeRuntime.prefs.getBoolean(item.key, item.default))
        }
        var pending by rememberSaveable { mutableStateOf(false) }
        val requestPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (!pending) return@rememberLauncherForActivityResult
            pending = false
            checked = granted
            ImeRuntime.prefs.edit().putBoolean(ImeService.PREF_VOICE_INPUT, granted).apply()
            if (!granted) {
                Toast.makeText(context, R.string.voice_permission_denied, Toast.LENGTH_LONG).show()
            }
        }

        // 有的用户在系统设置里撤销权限：开门就对账，把开关落回真实的可用状态。
        androidx.compose.runtime.LaunchedEffect(Unit) {
            if (checked && !hasRecordAudioPermission(context)) {
                checked = false
                ImeRuntime.prefs.edit().putBoolean(ImeService.PREF_VOICE_INPUT, false).apply()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = { next ->
                        if (!next) {
                            checked = false
                            ImeRuntime.prefs.edit().putBoolean(ImeService.PREF_VOICE_INPUT, false).apply()
                        } else if (hasRecordAudioPermission(context)) {
                            checked = true
                            ImeRuntime.prefs.edit().putBoolean(ImeService.PREF_VOICE_INPUT, true).apply()
                        } else {
                            pending = true
                            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = stringResource(item.titleRes), style = MaterialTheme.typography.bodyLarge)
                item.summaryRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    )
                }
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ListRow(item: ListSetting) {
        val labels = stringArrayResource(item.entriesRes)
        val values = stringArrayResource(item.valuesRes)
        var current by rememberSaveable(item.key) {
            mutableStateOf(ImeRuntime.prefs.getString(item.key, item.default) ?: item.default)
        }
        var showDialog by remember { mutableStateOf(false) }
        val summary = labels.getOrNull(values.indexOf(current)).orEmpty()

        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDialog = true }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(item.titleRes), style = MaterialTheme.typography.bodyLarge)
                    if (summary.isNotEmpty()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
        if (showDialog) {
            AlertDialog(
                onDismissRequest = { showDialog = false },
                title = { Text(stringResource(item.titleRes)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        values.forEachIndexed { index, value ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        current = value
                                        ImeRuntime.prefs.edit().putString(item.key, value).apply()
                                        showDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = value == current, onClick = null)
                                Text(
                                    text = labels.getOrNull(index).orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showDialog = false }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }
    }

    @Composable
    private fun InfoRow(item: InfoSetting) {
        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) {
            Text(text = stringResource(item.titleRes), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(item.bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ActionRow(item: ActionSetting, onOpenAppLanguages: () -> Unit) {
        val context = LocalContext.current
        var dialogText by remember { mutableStateOf<String?>(null) }
        var confirmClear by remember { mutableStateOf(false) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    when (item.key) {
                        "app_languages" -> onOpenAppLanguages()
                        "playground" -> context.startActivity(Intent(context, PlaygroundActivity::class.java))
                        "probe" -> context.startActivity(Intent(context, KeyProbeActivity::class.java))
                        "about" -> dialogText = context.getString(R.string.about_body, versionName(context))
                        "licenses" -> dialogText = context.getString(R.string.licenses_body)
                        "dict_stats" -> dialogText = statsText(context)
                        "dict_reset" -> if (UserData.exists(context)) confirmClear = true else
                            Toast.makeText(context, R.string.dict_nothing_to_clear, Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(horizontal = 4.dp, vertical = 12.dp),
        ) {
            Text(text = stringResource(item.titleRes), style = MaterialTheme.typography.bodyLarge)
        }

        dialogText?.let { text ->
            AlertDialog(
                onDismissRequest = { dialogText = null },
                title = { Text(stringResource(item.titleRes)) },
                text = {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { dialogText = null }) { Text(stringResource(android.R.string.ok)) }
                },
            )
        }
        if (confirmClear) {
            AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text(stringResource(R.string.pref_dict_reset)) },
                text = {
                    Text(
                        stringResource(
                            R.string.dict_clear_confirm,
                            UserData.location(context),
                        )
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val ok = UserData.clear(context)
                        Toast.makeText(
                            context,
                            if (ok) R.string.dict_cleared else R.string.dict_clear_failed,
                            Toast.LENGTH_LONG,
                        ).show()
                        confirmClear = false
                    }) { Text(stringResource(android.R.string.ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClear = false }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }
    }

    /**
     * 按应用默认语言:列出已安装的启动器应用,逐个选默认输入语言。
     *
     * 列表走 `queryIntentActivities(MAIN/LAUNCHER)`,包可见性由 AndroidManifest 的
     * `<queries>` 声明 —— 不为一个设置页申请 QUERY_ALL_PACKAGES。没有启动图标的应用
     * (纯服务、系统组件)不在列表里;输入法本来也不会在它们里面弹输入框。
     *
     * 选中的值只是该应用**首次使用**时的默认语言:之后以用户在该应用里最后一次
     * 手动切换为准(模式见「按应用记忆语言」,存储见 [AppLanguages])。
     */
    @Composable
    private fun AppLanguageScreen(onBack: () -> Unit) {
        val context = LocalContext.current
        val prefs = ImeRuntime.prefs
        val registry = remember { ImeRegistry.builtin() }
        var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var editing by remember { mutableStateOf<AppEntry?>(null) }
        // 配置存在 SharedPreferences 里,不是 Compose 状态:改完 bump 一下让摘要重组。
        var configVersion by remember { mutableIntStateOf(0) }

        LaunchedEffect(Unit) {
            apps = withContext(Dispatchers.IO) { loadLauncherApps(context) }
            loading = false
        }

        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹") }
                Text(
                    text = stringResource(R.string.app_lang_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            when {
                loading -> Text(
                    text = stringResource(R.string.app_lang_loading),
                    modifier = Modifier.padding(8.dp),
                )

                apps.isEmpty() -> Text(
                    text = stringResource(R.string.app_lang_empty),
                    modifier = Modifier.padding(8.dp),
                )

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(apps, key = { it.packageName }) { app ->
                        val configured = remember(app.packageName, configVersion) {
                            AppLanguages.configured(prefs, app.packageName)
                        }
                        AppLangRow(app, configured, registry) { editing = app }
                    }
                }
            }
        }

        editing?.let { app ->
            val configured = AppLanguages.configured(prefs, app.packageName)
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text(app.label) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LanguageOption(stringResource(R.string.app_lang_follow), configured == null) {
                            AppLanguages.setConfigured(prefs, app.packageName, null)
                            configVersion++
                            editing = null
                        }
                        // 语言清单来自注册表:新增语言只需注册,这里自动多一项。
                        registry.languages().forEach { lang ->
                            LanguageOption(lang.statusLabel, configured == lang.id) {
                                AppLanguages.setConfigured(prefs, app.packageName, lang.id)
                                configVersion++
                                editing = null
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { editing = null }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }
    }

    @Composable
    private fun AppLangRow(app: AppEntry, configured: String?, registry: ImeRegistry, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            app.icon?.let { icon ->
                Image(
                    bitmap = icon.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                Text(text = app.label, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = configured?.let { registry.language(it).statusLabel }
                        ?: stringResource(R.string.app_lang_follow),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    }

    @Composable
    private fun LanguageOption(label: String, selected: Boolean, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
        }
    }

    /** 设置页列表里的一行:包名 + 显示名 + 图标(图标在 IO 线程预解码成 Bitmap)。 */
    private data class AppEntry(val packageName: String, val label: String, val icon: Bitmap?)

    private fun loadLauncherApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = LinkedHashMap<String, AppEntry>()
        pm.queryIntentActivities(intent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            // 自己的设置页不会出现输入框,排除;同包多个启动 Activity 只留一个。
            if (pkg == context.packageName || seen.containsKey(pkg)) return@forEach
            seen[pkg] = AppEntry(
                packageName = pkg,
                label = ri.loadLabel(pm).toString(),
                icon = runCatching { ri.loadIcon(pm).toBitmap(width = 96, height = 96) }.getOrNull(),
            )
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    private fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * 词典统计。**只报目录大小与文件数**，拿不到词条数 —— LevelDB 的 `.ldb` 格式是
     * librime 私有实现，读它要引依赖。少报几个数比报错数好。
     */
    private fun statsText(context: Context): String {
        val (bytes, files) = UserData.stats(context)
        return buildString {
            appendLine(getString(R.string.dict_stats_engine, ImeRuntime.rime?.version ?: "—"))
            appendLine(
                getString(
                    R.string.dict_stats_user_size,
                    if (bytes > 0) formatBytes(bytes) else "—",
                    files,
                )
            )
            append(UserData.location(context))
        }
    }

    private fun versionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

    private fun formatBytes(n: Long): String = when {
        n >= 1_048_576 -> "%.1f MB".format(n / 1_048_576.0)
        n >= 1024 -> "%.0f KB".format(n / 1024.0)
        else -> "$n B"
    }

    private companion object {
        const val KEY_FN_HINT_SHOWN = "titan2_fn_hint_shown"
    }
}
