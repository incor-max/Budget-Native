package com.mybudget.cashflow

import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val NotifCardBg = Color(0xFF161B22)
private val NotifBorderDark = Color(0xFF30363D)
private val NotifPlateBg = Color(0xFF0D1117)
private val NotifGreenNeon = Color(0xFF1ED760)

private val notifDecimalSymbols = DecimalFormatSymbols(Locale("ru", "RU")).apply {
    groupingSeparator = ' '
}
private val notifDecimalFormatter = DecimalFormat("#,##0.##", notifDecimalSymbols)

private fun formatNotifAmount(amount: Double): String {
    return "${notifDecimalFormatter.format(amount)} ₽"
}

private val AdvanceDayOptions = listOf(
    0 to "День в день",
    1 to "За 1 дн.",
    2 to "За 2 дн.",
    3 to "За 3 дн.",
    7 to "За 7 дн."
)

@Composable
fun NotificationsTab(viewModel: BudgetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val notifications = remember(uiState.version, uiState.notifications.size) { 
        uiState.notifications.sortedWith(
            compareBy<NotificationItem> { it.day }
                .thenBy { 
                    val parts = it.time.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
                    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    h * 60 + m
                }
        )
    }
    val monthData = remember(uiState.version, uiState.currentYear, uiState.currentMonth) { viewModel.getCurrentMonthData() }
    val bannerDismissed by viewModel.notificationBannerDismissed.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var editingNotification by remember { mutableStateOf<NotificationItem?>(null) }
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize().background(BgMain)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!bannerDismissed) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = NotifCardBg),
                        border = BorderStroke(1.dp, NotifBorderDark),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Настройка автозапуска",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NotifGreenNeon
                                )
                                IconButton(
                                    onClick = { viewModel.toggleNotificationBannerDismissed(true) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Скрыть",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Text(
                                text = "На некоторых телефонах (Xiaomi / POCO, Realme и др.) для работы уведомлений нужно вручную включить «Автозапуск» (Настройки → Приложения → Фоновый автозапуск) и снять ограничения батареи.",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TextSecondary
                            )

                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent().setComponent(
                                            ComponentName(
                                                "com.miui.securitycenter",
                                                "com.miui.permcenter.autostart.AutoStartManagementActivity"
                                            )
                                        )
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            val intent = Intent().setComponent(
                                                ComponentName(
                                                    "com.coloros.safecenter",
                                                    "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                                                )
                                            )
                                            context.startActivity(intent)
                                        } catch (e2: Exception) {
                                            try {
                                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = android.net.Uri.parse("package:${context.packageName}")
                                                }
                                                context.startActivity(intent)
                                            } catch (e3: Exception) {
                                                e3.printStackTrace()
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NotifGreenNeon, contentColor = Color.Black),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Открыть настройки", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = NotifCardBg),
                    border = BorderStroke(1.dp, NotifBorderDark),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Уведомления",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF8B949E)
                        )

                        if (notifications.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Нет настроенных напоминаний", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text("Нажмите +, чтобы создать напоминание о платеже", fontSize = 12.sp, color = TextSecondary, textAlign = TextAlign.Center)
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                notifications.forEach { notif ->
                                    NotificationItemCard(
                                        notif = notif,
                                        monthData = monthData,
                                        onClick = { editingNotification = notif; showDialog = true },
                                        onToggle = { enabled -> viewModel.toggleNotification(notif.id, enabled) },
                                        onDelete = { viewModel.deleteNotification(notif.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 6.dp).size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(52.dp).drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(colors = listOf(Color(0x991ED760), Color.Transparent), radius = size.minDimension * 0.5f),
                        radius = size.minDimension * 0.5f
                    )
                }
            )
            FloatingActionButton(
                onClick = { editingNotification = null; showDialog = true },
                containerColor = NotifGreenNeon,
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Добавить уведомление", modifier = Modifier.size(22.dp))
            }
        }
    }

    if (showDialog) {
        NotificationEditorDialog(
            viewModel = viewModel,
            initialItem = editingNotification,
            onDismiss = { showDialog = false },
            onSave = { item ->
                if (editingNotification == null) viewModel.addNotification(item) else viewModel.updateNotification(item)
                showDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationItemCard(
    notif: NotificationItem,
    monthData: MonthData,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val titleText = if (notif.mode == "category") {
        notif.category?.takeIf { it.isNotBlank() } ?: "Статья"
    } else {
        notif.name?.takeIf { it.isNotBlank() } ?: "Уведомление"
    }

    val actualAmount = if (notif.mode == "category" && !notif.category.isNullOrBlank()) {
        val cat = notif.category
        monthData.plans["expense_$cat"] ?: 0.0
    } else {
        notif.amount ?: 0.0
    }

    val amountText = if (actualAmount > 0.0) formatNotifAmount(actualAmount) else "0 ₽"

    val advLabels = (if (notif.advanceDays.isEmpty()) listOf(0) else notif.advanceDays).distinct().sorted().map { d ->
        AdvanceDayOptions.firstOrNull { it.first == d }?.second ?: "За $d дн."
    }
    val advString = advLabels.joinToString(" • ")

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = NotifPlateBg),
        border = BorderStroke(1.dp, NotifBorderDark),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titleText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )

                Switch(
                    checked = notif.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = NotifGreenNeon,
                        uncheckedThumbColor = Color(0xFF8B949E),
                        uncheckedTrackColor = NotifCardBg,
                        uncheckedBorderColor = NotifBorderDark
                    )
                )
            }

            Text(
                text = amountText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF2EA043)
            )

            Text(
                text = "${notif.day}-е число • ${notif.time} • $advString",
                fontSize = 12.sp,
                color = Color(0xFF8B949E),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NotifPlateBg,
                        contentColor = Color(0xFF8B949E)
                    ),
                    border = BorderStroke(1.dp, NotifBorderDark),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Удалить",
                            tint = Color(0xFF8B949E),
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Удалить", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationEditorDialog(
    viewModel: BudgetViewModel,
    initialItem: NotificationItem? = null,
    onDismiss: () -> Unit,
    onSave: (NotificationItem) -> Unit
) {
    val context = LocalContext.current
    val monthData = remember { viewModel.getCurrentMonthData() }
    val expenseCategories = monthData.categories.expense

    fun categoryPlanAmount(category: String): Double {
        return monthData.plans["expense_$category"] ?: 0.0
    }

    fun initialAmountString(item: NotificationItem?, currentMode: String, cat: String): String {
        if (currentMode == "category") {
            val plan = categoryPlanAmount(cat)
            return if (plan > 0.0) {
                if (plan % 1.0 == 0.0) plan.toLong().toString() else plan.toString()
            } else "0"
        }
        if (item == null) return ""
        val amt = item.amount ?: return ""
        return if (amt > 0.0) {
            if (amt % 1.0 == 0.0) amt.toLong().toString() else amt.toString()
        } else ""
    }

    var mode by remember { mutableStateOf(initialItem?.mode ?: if (expenseCategories.isNotEmpty()) "category" else "custom") }
    var selectedCategory by remember { mutableStateOf(initialItem?.category?.takeIf { it.isNotBlank() } ?: expenseCategories.firstOrNull() ?: "") }
    var customName by remember { mutableStateOf(if (initialItem?.mode == "custom") (initialItem.name ?: "") else "") }
    var amountStr by remember { mutableStateOf(initialAmountString(initialItem, mode, selectedCategory)) }
    var dayStr by remember { mutableStateOf((initialItem?.day ?: 1).coerceIn(1, 31).toString()) }

    val timeParts = (initialItem?.time ?: "10:00").split(":")
    var hour by remember { mutableStateOf(timeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 10) }
    var minute by remember { mutableStateOf(timeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0) }
    var selectedAdvanceDays by remember { mutableStateOf(initialItem?.advanceDays?.takeIf { it.isNotEmpty() }?.toSet() ?: setOf(0)) }

    LaunchedEffect(mode, selectedCategory) {
        if (mode == "category") {
            val plan = categoryPlanAmount(selectedCategory)
            amountStr = if (plan > 0.0) {
                if (plan % 1.0 == 0.0) plan.toLong().toString() else plan.toString()
            } else "0"
        } else if (mode == "custom" && initialItem == null) {
            amountStr = ""
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NotifCardBg,
            border = BorderStroke(1.dp, NotifBorderDark),
            modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (initialItem == null) "Новое уведомление" else "Редактировать уведомление",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Box(modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().background(BgInput, RoundedCornerShape(10.dp)).border(1.dp, NotifBorderDark, RoundedCornerShape(10.dp)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val catSelected = mode == "category"
                    Box(
                        modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (catSelected) NotifGreenNeon.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (catSelected) Modifier.border(1.5.dp, NotifGreenNeon, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable {
                                mode = "category"
                                if (selectedCategory.isBlank()) selectedCategory = expenseCategories.firstOrNull() ?: ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Статья", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (catSelected) NotifGreenNeon else TextSecondary)
                    }

                    val customSelected = mode == "custom"
                    Box(
                        modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (customSelected) NotifGreenNeon.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (customSelected) Modifier.border(1.5.dp, NotifGreenNeon, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable {
                                mode = "custom"
                                if (initialItem == null) {
                                    amountStr = ""
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Свой платеж", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (customSelected) NotifGreenNeon else TextSecondary)
                    }
                }
                if (mode == "category") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Статья расхода", fontSize = 11.sp, color = TextSecondary)
                        if (expenseCategories.isEmpty()) {
                            Text("Нет доступных статей расхода в текущем месяце.", fontSize = 11.sp, color = AccentRed)
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp).verticalScroll(rememberScrollState())) {
                                FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    expenseCategories.forEach { cat ->
                                        val isSelected = selectedCategory == cat
                                        Box(
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                                .background(if (isSelected) NotifGreenNeon.copy(alpha = 0.16f) else BgInput)
                                                .border(1.dp, if (isSelected) NotifGreenNeon else NotifBorderDark, RoundedCornerShape(6.dp))
                                                .clickable {
                                                    selectedCategory = cat
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(cat, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = if (isSelected) NotifGreenNeon else TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Плановая сумма (₽)", fontSize = 11.sp, color = TextSecondary)
                        Box(
                            modifier = Modifier.fillMaxWidth().height(38.dp).background(Color(0xFF111418), RoundedCornerShape(8.dp)).border(1.dp, NotifBorderDark, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = if (amountStr.isNotBlank()) "$amountStr ₽" else "0 ₽",
                                fontSize = 13.sp,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Название платежа", fontSize = 11.sp, color = TextSecondary)
                            Box(
                                modifier = Modifier.fillMaxWidth().height(38.dp).background(BgInput, RoundedCornerShape(8.dp)).border(1.dp, NotifBorderDark, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                BasicTextField(
                                    value = customName,
                                    onValueChange = { customName = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    textStyle = TextStyle(fontSize = 13.sp, lineHeight = 13.sp, platformStyle = PlatformTextStyle(includeFontPadding = false), color = TextPrimary),
                                    cursorBrush = SolidColor(NotifGreenNeon),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { innerTextField ->
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (customName.isEmpty()) {
                                                Text(
                                                    text = "Например: Аренда",
                                                    fontSize = 13.sp,
                                                    lineHeight = 13.sp,
                                                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                                    color = TextSecondary
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Сумма (₽)", fontSize = 11.sp, color = TextSecondary)
                            NotifNumericInputBox(
                                value = amountStr,
                                placeholder = "0",
                                onValueChange = { newVal ->
                                    val filtered = newVal.filter { it.isDigit() || it == '.' || it == ',' }
                                    if (filtered.count { it == '.' || it == ',' } <= 1) amountStr = filtered
                                }
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(0.45f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Число месяца (1–31)", fontSize = 11.sp, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().height(38.dp).background(BgInput, RoundedCornerShape(8.dp)).border(1.dp, NotifBorderDark, RoundedCornerShape(8.dp)).padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StepperButton(label = "−") {
                                val cur = dayStr.toIntOrNull() ?: 1
                                dayStr = (if (cur <= 1) 31 else cur - 1).toString()
                            }
                            BasicTextField(
                                value = dayStr,
                                onValueChange = { newVal ->
                                    val digits = newVal.filter { it.isDigit() }.take(2)
                                    val num = digits.toIntOrNull()
                                    dayStr = when {
                                        digits.isEmpty() -> ""
                                        num != null && num > 31 -> "31"
                                        else -> digits
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(fontSize = 14.sp, lineHeight = 14.sp, platformStyle = PlatformTextStyle(includeFontPadding = false), fontWeight = FontWeight.SemiBold, color = TextPrimary, textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(NotifGreenNeon),
                                modifier = Modifier.width(36.dp),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (dayStr.isEmpty()) {
                                            Text(
                                                text = "",
                                                fontSize = 14.sp,
                                                lineHeight = 14.sp,
                                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                                color = TextSecondary
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                            StepperButton(label = "+") {
                                val cur = dayStr.toIntOrNull() ?: 1
                                dayStr = (if (cur >= 31) 1 else cur + 1).toString()
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(0.55f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Время напоминания", fontSize = 11.sp, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().height(38.dp).background(BgInput, RoundedCornerShape(8.dp)).border(1.dp, NotifBorderDark, RoundedCornerShape(8.dp)).padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StepperButton(label = "−") { hour = if (hour <= 0) 23 else hour - 1 }
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                    TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                                }.padding(horizontal = 4.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("%02d".format(hour), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NotifGreenNeon)
                            }
                            StepperButton(label = "+") { hour = if (hour >= 23) 0 else hour + 1 }
                            Text(":", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            StepperButton(label = "−") { minute = if (minute < 5) 55 else minute - 5 }
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                    TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                                }.padding(horizontal = 4.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("%02d".format(minute), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NotifGreenNeon)
                            }
                            StepperButton(label = "+") { minute = if (minute >= 55) 0 else minute + 5 }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("За сколько дней напомнить", fontSize = 11.sp, color = TextSecondary)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AdvanceDayOptions.forEach { (days, label) ->
                            val isSelected = selectedAdvanceDays.contains(days)
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) NotifGreenNeon.copy(alpha = 0.16f) else BgInput)
                                    .border(1.dp, if (isSelected) NotifGreenNeon else NotifBorderDark, RoundedCornerShape(6.dp))
                                    .clickable {
                                        selectedAdvanceDays = if (isSelected) {
                                            if (selectedAdvanceDays.size > 1) selectedAdvanceDays - days else selectedAdvanceDays
                                        } else {
                                            selectedAdvanceDays + days
                                        }
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = if (isSelected) NotifGreenNeon else TextPrimary)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, NotifBorderDark),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            val parsedDay = (dayStr.toIntOrNull() ?: 1).coerceIn(1, 31)
                            val formattedTime = "%02d:%02d".format(hour, minute)
                            val parsedAmount = amountStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                            val finalAdvDays = selectedAdvanceDays.toList().sorted()

                            val item = if (mode == "category") {
                                val cat = selectedCategory.trim()
                                if (cat.isEmpty()) return@Button
                                val finalAmount = categoryPlanAmount(cat).takeIf { it > 0.0 }
                                NotificationItem(
                                    id = initialItem?.id ?: "notif_${System.currentTimeMillis()}",
                                    mode = "category",
                                    category = cat,
                                    name = cat,
                                    amount = finalAmount,
                                    day = parsedDay,
                                    time = formattedTime,
                                    advanceDays = finalAdvDays,
                                    active = initialItem?.active ?: true,
                                    enabled = initialItem?.enabled ?: true
                                )
                            } else {
                                val title = customName.trim().ifBlank { "Напоминание" }
                                NotificationItem(
                                    id = initialItem?.id ?: "notif_${System.currentTimeMillis()}",
                                    mode = "custom",
                                    category = null,
                                    name = title,
                                    amount = parsedAmount,
                                    day = parsedDay,
                                    time = formattedTime,
                                    advanceDays = finalAdvDays,
                                    active = initialItem?.active ?: true,
                                    enabled = initialItem?.enabled ?: true
                                )
                            }
                            onSave(item)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NotifGreenNeon, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text(if (initialItem == null) "Добавить" else "Сохранить", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotifNumericInputBox(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(38.dp).background(BgInput, RoundedCornerShape(8.dp)).border(1.dp, NotifBorderDark, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(fontSize = 13.sp, lineHeight = 13.sp, platformStyle = PlatformTextStyle(includeFontPadding = false), color = TextPrimary),
            cursorBrush = SolidColor(NotifGreenNeon),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 13.sp,
                            lineHeight = 13.sp,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            color = TextSecondary
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun StepperButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(NotifPlateBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
    }
}
