package com.example.batterysaver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannel(this)
        val wm = WorkManager.getInstance(this)
        wm.enqueueUniquePeriodicWork(
            "monitor", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<MonitorWorker>(15, TimeUnit.MINUTES).build()
        )
        wm.enqueue(OneTimeWorkRequestBuilder<MonitorWorker>().build())
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { AppRoot() }
            }
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun batteryState(ctx: Context): State<BatteryInfo> {
    val st = remember { mutableStateOf(readBattery(ctx)) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { st.value = readBattery(c) }
        }
        ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { ctx.unregisterReceiver(r) }
    }
    return st
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val info by batteryState(ctx)

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val tabs = listOf(
        "الرئيسية" to Icons.Default.Home,
        "التطبيقات" to Icons.Default.List,
        "السجل" to Icons.Default.Info,
        "الإعدادات" to Icons.Default.Settings
    )
    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("بطاريتي") }) },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, (t, ic) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(ic, t) }, label = { Text(t) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> HomeScreen(info)
                1 -> AppsScreen()
                2 -> HistoryScreen()
                else -> SettingsScreen()
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun HomeScreen(info: BatteryInfo) {
    val ctx = LocalContext.current
    val tips = remember(info.level, info.tempC) { smartTips(ctx, info) }
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${info.level}%", fontSize = 64.sp, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { info.level / 100f }, modifier = Modifier.fillMaxWidth().height(10.dp))
                Spacer(Modifier.height(6.dp))
                Text(if (info.charging) "يشحن الآن" else "على البطارية")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("الحرارة", "${info.tempC}°م", Modifier.weight(1f))
                StatCard("الجهد", "${"%.2f".format(info.voltageV)} فولت", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(if (info.charging) "وقت الاكتمال" else "الوقت المتبقي", info.remaining, Modifier.weight(1f))
                StatCard("التيار", "${info.currentMa} م.أ", Modifier.weight(1f))
            }
        }
        item { Text("أوضاع التوفير", style = MaterialTheme.typography.titleMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mode.values().forEach { m ->
                    OutlinedButton(
                        onClick = {
                            if (canWriteSettings(ctx)) {
                                applyMode(ctx, m)
                                Toast.makeText(ctx, "تم تطبيق: ${m.title}", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(ctx, "اسمح للتطبيق بتعديل إعدادات النظام", Toast.LENGTH_LONG).show()
                                requestWriteSettings(ctx)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(4.dp)
                    ) { Text(m.title, fontSize = 13.sp) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ openWifiPanel(ctx) }, Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("واي فاي", fontSize = 13.sp) }
                OutlinedButton({ openBluetoothSettings(ctx) }, Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("بلوتوث", fontSize = 13.sp) }
                OutlinedButton({ openBatterySaver(ctx) }, Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("توفير النظام", fontSize = 13.sp) }
            }
        }
        item { Text("نصائح ذكية", style = MaterialTheme.typography.titleMedium) }
        items(tips) { tip ->
            Card(Modifier.fillMaxWidth()) { Text(tip, Modifier.padding(14.dp)) }
        }
    }
}

@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasUsageAccess(ctx)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) granted = hasUsageAccess(ctx) }
        lifecycle.addObserver(o)
        onDispose { lifecycle.removeObserver(o) }
    }
    if (!granted) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("لعرض التطبيقات الأكثر استخداماً نحتاج صلاحية «الوصول إلى بيانات الاستخدام».")
            Button({ openUsageAccessSettings(ctx) }) { Text("منح الصلاحية") }
        }
        return
    }
    val apps = remember(granted) { topApps(ctx) }
    val max = (apps.maxOfOrNull { it.minutes } ?: 1L).toFloat()
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("أندرويد لا يتيح لتطبيق خارجي معرفة نسبة البطارية لكل تطبيق، لذا نعرض وقت الاستخدام اليوم كمؤشر.",
                style = MaterialTheme.typography.bodySmall)
        }
        items(apps) { a ->
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(a.name)
                    Text("${a.minutes} د")
                }
                LinearProgressIndicator(progress = { a.minutes / max }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun LevelChart(logs: List<BatteryLog>, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        for (i in 0..4) {
            val y = size.height * i / 4
            drawLine(grid, Offset(0f, y), Offset(size.width, y))
        }
        if (logs.size < 2) return@Canvas
        val t0 = logs.first().time
        val span = (logs.last().time - t0).coerceAtLeast(1L).toFloat()
        val path = Path()
        logs.forEachIndexed { i, l ->
            val x = size.width * (l.time - t0) / span
            val y = size.height * (1 - l.level / 100f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, line, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HistoryScreen() {
    val ctx = LocalContext.current
    var week by remember { mutableStateOf(false) }
    val since = System.currentTimeMillis() - (if (week) 7L else 1L) * 24 * 3_600_000
    val logs by remember(week) { AppDb.get(ctx).dao().since(since) }.collectAsState(emptyList())
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!week, { week = false }, { Text("آخر 24 ساعة") })
            FilterChip(week, { week = true }, { Text("آخر 7 أيام") })
        }
        Text("مستوى البطارية (%)", style = MaterialTheme.typography.titleMedium)
        LevelChart(logs, Modifier.fillMaxWidth().height(220.dp))
        if (logs.size < 2) Text("لا توجد بيانات كافية بعد. يسجل التطبيق قراءة كل 15 دقيقة تقريباً.")
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("الأدنى", "${logs.minOf { it.level }}%", Modifier.weight(1f))
            StatCard("الأعلى", "${logs.maxOf { it.level }}%", Modifier.weight(1f))
            StatCard("أعلى حرارة", "${logs.maxOf { it.temp }}°", Modifier.weight(1f))
        }
    }
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var full by remember { mutableStateOf(prefs.fullAlert) }
    var heat by remember { mutableStateOf(prefs.heatAlert) }
    var th by remember { mutableFloatStateOf(prefs.heatThreshold.toFloat()) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("تنبيه اكتمال الشحن")
            Switch(full, { full = it; prefs.fullAlert = it })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("تنبيه ارتفاع الحرارة")
            Switch(heat, { heat = it; prefs.heatAlert = it })
        }
        Text("حد الحرارة: ${th.toInt()}°م")
        Slider(th, { th = it }, valueRange = 35f..50f, steps = 14, onValueChangeFinished = { prefs.heatThreshold = th.toInt() })
        Text("ملاحظة: يفحص التطبيق البطارية كل 15 دقيقة تقريباً (أقل فترة يسمح بها أندرويد)، لذا قد تتأخر التنبيهات قليلاً.",
            style = MaterialTheme.typography.bodySmall)
    }
}
