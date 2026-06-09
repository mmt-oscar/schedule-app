package com.mmt.schedule

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar

private val Gold = Color(0xFFD4AF37)
private val Bg = Color(0xFF0A0E14)
private val Panel = Color(0xFF121823)
private val Line = Color(0xFF1E2733)
private val TextC = Color(0xFFE9E7E0)
private val Muted = Color(0xFF8A93A3)

fun mins(b: Block) = b.hour * 60 + b.minute
fun pad2(n: Int) = n.toString().padStart(2, '0')

fun colorFor(title: String): Color = when {
    title.contains("نوم") -> Color(0xFF475569)
    title.contains("نادي") || title.contains("رياض") -> Color(0xFF23B58A)
    title.contains("عمل") -> Color(0xFF8B82E6)
    title.contains("تحليل") || title.contains("تداول") -> Color(0xFF4A8FE0)
    else -> Color(0xFF5F6B7A)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Gold,
        onPrimary = Bg,
        background = Bg,
        onBackground = TextC,
        surface = Panel,
        onSurface = TextC,
        secondary = Color(0xFF4A8FE0)
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppTheme { App() } }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val blocks = remember { mutableStateListOf<Block>().apply { addAll(ScheduleStore.loadBlocks(ctx)) } }
    var notifyEnabled by remember { mutableStateOf(ScheduleStore.isNotifyEnabled(ctx)) }
    var screen by remember { mutableStateOf("home") }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        AlarmScheduler.rescheduleAll(ctx)
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifyEnabled = granted
        ScheduleStore.setNotifyEnabled(ctx, granted)
        AlarmScheduler.rescheduleAll(ctx)
    }

    fun commit(reschedule: Boolean) {
        ScheduleStore.saveBlocks(ctx, blocks.toList())
        ScheduleStore.setNotifyEnabled(ctx, notifyEnabled)
        if (reschedule) AlarmScheduler.rescheduleAll(ctx)
    }

    fun setNotify(v: Boolean) {
        if (v && Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notifyEnabled = v
            ScheduleStore.setNotifyEnabled(ctx, v)
            AlarmScheduler.rescheduleAll(ctx)
        }
    }

    if (screen == "home") {
        HomeScreen(blocks, now) { screen = "settings" }
    } else {
        SettingsScreen(
            blocks = blocks,
            notifyEnabled = notifyEnabled,
            onToggleNotify = { setNotify(it) },
            onChange = { commit(false) },
            onStructChange = { commit(true) },
            onBack = { commit(true); screen = "home" }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(blocks: List<Block>, now: Long, onSettings: () -> Unit) {
    val sorted = blocks.sortedBy { mins(it) }
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

    var curIdx = -1
    for (i in sorted.indices) if (nowMin >= mins(sorted[i])) curIdx = i
    if (curIdx == -1) curIdx = sorted.size - 1

    val cur = sorted.getOrNull(curIdx)
    val next = if (sorted.isNotEmpty()) sorted[(curIdx + 1) % sorted.size] else null

    var progress = 0f
    var toNextTxt = ""
    if (cur != null && next != null) {
        var start = mins(cur)
        var end = mins(next); if (end <= start) end += 1440
        var na = nowMin; if (na < start) na += 1440
        progress = ((na - start).toFloat() / (end - start)).coerceIn(0f, 1f)
        var d = end - na; if (d < 0) d += 1440
        val h = d / 60; val m = d % 60
        toNextTxt = if (h > 0) "بعد $h س $m د" else "بعد $m د"
    }

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text("الجدول اليومي", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = onSettings) {
                        Text("إعدادات", color = Gold, fontWeight = FontWeight.Medium)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Bg,
                    titleContentColor = TextC
                )
            )
        }
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            val clock = "${pad2(cal.get(Calendar.HOUR_OF_DAY))}:${pad2(cal.get(Calendar.MINUTE))}:${pad2(cal.get(Calendar.SECOND))}"
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(clock, fontFamily = FontFamily.Monospace, fontSize = 40.sp, fontWeight = FontWeight.Medium, color = TextC)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("الآن", color = Muted, fontSize = 12.sp)
                            Text(cur?.title ?: "—", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("التالي", color = Muted, fontSize = 12.sp)
                            Text(next?.title ?: "—", color = TextC, fontSize = 14.sp)
                            val nt = if (next != null) "${pad2(next.hour)}:${pad2(next.minute)} · $toNextTxt" else ""
                            Text(nt, color = Muted, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = progress,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = Gold,
                        trackColor = Line
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            sorted.forEachIndexed { i, b ->
                val isNow = i == curIdx
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isNow) Gold.copy(alpha = 0.10f) else Panel)
                        .border(1.dp, if (isNow) Gold else Line, RoundedCornerShape(12.dp))
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${pad2(b.hour)}:${pad2(b.minute)}",
                        fontFamily = FontFamily.Monospace,
                        color = if (isNow) Gold else Muted,
                        fontSize = 14.sp,
                        modifier = Modifier.width(54.dp)
                    )
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colorFor(b.title)))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        b.title,
                        color = if (isNow) Gold else TextC,
                        fontSize = 15.sp,
                        fontWeight = if (isNow) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (!b.notify) Text("صامت", color = Muted, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "التنبيهات تعمل بدون إنترنت · على بعض الأجهزة فعّل استثناء توفير البطارية لضمان الوصول",
                color = Muted, fontSize = 12.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    blocks: SnapshotStateList<Block>,
    notifyEnabled: Boolean,
    onToggleNotify: (Boolean) -> Unit,
    onChange: () -> Unit,
    onStructChange: () -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("رجوع", color = Gold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Bg,
                    titleContentColor = TextC
                )
            )
        }
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Panel)
                    .border(1.dp, Line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("تفعيل التنبيهات", color = TextC, fontSize = 16.sp)
                Switch(
                    checked = notifyEnabled,
                    onCheckedChange = { onToggleNotify(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Gold,
                        checkedTrackColor = Gold.copy(alpha = 0.4f),
                        uncheckedThumbColor = Muted,
                        uncheckedTrackColor = Line
                    )
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("المهام والأوقات", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))

            val order = blocks.indices.sortedBy { mins(blocks[it]) }
            order.forEach { idx ->
                val b = blocks[idx]
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Panel)
                        .border(1.dp, Line, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Bg)
                                .border(1.dp, Line, RoundedCornerShape(8.dp))
                                .clickable {
                                    TimePickerDialog(
                                        ctx,
                                        { _, h, m ->
                                            val pos = blocks.indexOfFirst { it.id == b.id }
                                            if (pos >= 0) { blocks[pos] = blocks[pos].copy(hour = h, minute = m); onStructChange() }
                                        },
                                        b.hour, b.minute, true
                                    ).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("${pad2(b.hour)}:${pad2(b.minute)}", fontFamily = FontFamily.Monospace, color = Gold, fontSize = 15.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(9.dp).clip(CircleShape).background(colorFor(b.title)))
                        Spacer(Modifier.weight(1f))
                        Switch(
                            checked = b.notify,
                            onCheckedChange = {
                                val pos = blocks.indexOfFirst { it.id == b.id }
                                if (pos >= 0) { blocks[pos] = blocks[pos].copy(notify = it); onStructChange() }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Gold,
                                checkedTrackColor = Gold.copy(alpha = 0.4f),
                                uncheckedThumbColor = Muted,
                                uncheckedTrackColor = Line
                            )
                        )
                        TextButton(onClick = {
                            blocks.removeAll { it.id == b.id }
                            onStructChange()
                        }) {
                            Text("حذف", color = Muted, fontSize = 13.sp)
                        }
                    }
                    OutlinedTextField(
                        value = b.title,
                        onValueChange = {
                            val pos = blocks.indexOfFirst { it.id == b.id }
                            if (pos >= 0) { blocks[pos] = blocks[pos].copy(title = it); onChange() }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("المهمة", color = Muted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Gold,
                            unfocusedBorderColor = Line,
                            focusedTextColor = TextC,
                            unfocusedTextColor = TextC,
                            cursorColor = Gold,
                            focusedContainerColor = Bg,
                            unfocusedContainerColor = Bg
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    val nid = (blocks.maxOfOrNull { it.id } ?: 0) + 1
                    blocks.add(Block(nid, 12, 0, "مهمة جديدة"))
                    onStructChange()
                },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, Gold),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)
            ) {
                Text("+  إضافة مهمة")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
