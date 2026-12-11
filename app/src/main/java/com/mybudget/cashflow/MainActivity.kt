package com.mybudget.cashflow

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModelProvider
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

private val GreenAccent = Color(0xFF1ED760)
private val BorderDark = Color(0xFF30363D)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val budgetViewModel = ViewModelProvider(this)[BudgetViewModel::class.java]
        setContent {
            MaterialTheme(colorScheme = CashFlowDarkColorScheme) {
                MainScreen(viewModel = budgetViewModel)
            }
        }
    }
}


@Composable
fun InAppNotificationBanner(
    message: String,
    isSuccess: Boolean,
    onDismiss: () -> Unit
) {
    LaunchedEffect(message) {
        kotlinx.coroutines.delay(2500)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = true,
            enter = androidx.compose.animation.slideInVertically(
                initialOffsetY = { -it }
            ) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically(
                targetOffsetY = { -it }
            ) + androidx.compose.animation.fadeOut()
        ) {
            val borderColor = if (isSuccess) Color(0xFF22C55E) else Color(0xFFEF4444)
            val iconTint = if (isSuccess) Color(0xFF22C55E) else Color(0xFFEF4444)
            val icon = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Warning

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp)),
                shape = RoundedCornerShape(12.dp),
                color = BgCard,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = message,
                        style = TextStyle(
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: BudgetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showAddTxDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showCopyConfirmDialog by remember { mutableStateOf(false) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var showImportConfirmDialog by remember { mutableStateOf(false) }

    var notificationMessage by remember { mutableStateOf<String?>(null) }
    var notificationIsSuccess by remember { mutableStateOf(true) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(uiState.activeTab) {
        if (uiState.activeTab == "notifications" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val months = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        uri?.let {
            try {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    OutputStreamWriter(os, Charsets.UTF_8).use { it.write(json) }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(uri)?.use { isStream ->
                    BufferedReader(InputStreamReader(isStream, Charsets.UTF_8)).use { reader ->
                        val json = reader.readText()
                        try {
                            val isValid = viewModel.validateImportJson(json)
                            if (isValid) {
                                pendingImportJson = json
                                showBackupDialog = false
                                showImportConfirmDialog = true
                            } else {
                                notificationMessage = "Не удалось восстановить данные: неверный формат файла"
                                notificationIsSuccess = false
                            }
                        } catch (e: Exception) {
                            notificationMessage = "Не удалось восстановить данные: неверный формат файла"
                            notificationIsSuccess = false
                        }
                    }
                } ?: run {
                    notificationMessage = "Не удалось восстановить данные: неверный формат файла"
                    notificationIsSuccess = false
                }
            } catch (e: Exception) {
                e.printStackTrace()
                notificationMessage = "Не удалось восстановить данные: неверный формат файла"
                notificationIsSuccess = false
            }
        }
    }

    Scaffold(
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161B22))
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(thickness = 1.dp, color = Color(0xFF30363D))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactBottomNavItem(
                        label = "Бюджет",
                        selected = uiState.activeTab == "budget",
                        onClick = { viewModel.switchTab("budget") },
                        modifier = Modifier.weight(1f)
                    ) { iconColor ->
                        BudgetNavIcon(color = iconColor, modifier = Modifier.size(23.dp))
                    }
                    CompactBottomNavItem(
                        label = "Статьи",
                        selected = uiState.activeTab == "categories",
                        onClick = { viewModel.switchTab("categories") },
                        modifier = Modifier.weight(1f)
                    ) { iconColor ->
                        CategoriesNavIcon(color = iconColor, modifier = Modifier.size(23.dp))
                    }
                    CompactBottomNavItem(
                        label = "Уведомления",
                        selected = uiState.activeTab == "notifications",
                        onClick = { viewModel.switchTab("notifications") },
                        modifier = Modifier.weight(1f)
                    ) { iconColor ->
                        NotificationsNavIcon(color = iconColor, modifier = Modifier.size(23.dp))
                    }
                }
            }
        },
        containerColor = BgMain
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            androidx.compose.animation.Crossfade(
                targetState = uiState.activeTab,
                animationSpec = androidx.compose.animation.core.tween(100),
                label = "TabCrossfade"
            ) { tab ->
                when (tab) {
                    "budget" -> BudgetTab(viewModel)
                    "categories" -> CategoriesTab(viewModel)
                    "notifications" -> NotificationsTab(viewModel)
                }
            }

            if (uiState.activeTab == "budget" || uiState.activeTab == "categories") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.activeTab == "categories") {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .statusBarsPadding()
                                .width(44.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            StarrySkyDecorativeOverlay(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                                    .padding(top = 8.dp, bottom = 6.dp)
                            )

                            Surface(
                                onClick = { showBackupDialog = true },
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = Color(0xFF161B22),
                                border = BorderStroke(1.dp, BorderDark),
                                shadowElevation = 6.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FloppyDiskIcon(color = Color(0xFF3FB950), modifier = Modifier.size(20.dp))
                                }
                            }

                            Surface(
                                onClick = { showCopyConfirmDialog = true },
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = Color(0xFF161B22),
                                border = BorderStroke(1.dp, BorderDark),
                                shadowElevation = 6.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CircularArrowsIcon(color = Color(0xFF3FB950), modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = CircleShape,
                            color = Color(0xEB1B2026),
                            border = BorderStroke(1.dp, BorderDark),
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.changeMonth(-1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("<", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                                }
                                Text(
                                    text = "${months[uiState.currentMonth]} ${uiState.currentYear}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.changeMonth(1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(">", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .drawBehind {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(Color(0x991ED760), Color.Transparent),
                                                radius = size.minDimension * 0.5f
                                            ),
                                            radius = size.minDimension * 0.5f
                                        )
                                    }
                            )
                            FloatingActionButton(
                                onClick = {
                                    if (uiState.activeTab == "budget") {
                                        showAddTxDialog = true
                                    } else if (uiState.activeTab == "categories") {
                                        showAddCategoryDialog = true
                                    }
                                },
                                containerColor = GreenAccent,
                                contentColor = Color.Black,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(44.dp)
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = if (uiState.activeTab == "budget") "Добавить операцию" else "Добавить статью",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTxDialog) {
        AddTransactionDialog(viewModel = viewModel, onDismiss = { showAddTxDialog = false })
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onAdd = { type, name ->
                viewModel.addCategory(type, name)
                showAddCategoryDialog = false
            }
        )
    }

    if (showCopyConfirmDialog) {
        CopyFromPreviousMonthDialog(
            onDismiss = { showCopyConfirmDialog = false },
            onConfirm = {
                val success = viewModel.copyFromPreviousMonth()
                if (success) {
                    notificationMessage = "Статьи перенесены с прошлого месяца"
                    notificationIsSuccess = true
                } else {
                    notificationMessage = "В прошлом месяце нет статей для переноса"
                    notificationIsSuccess = false
                }
                showCopyConfirmDialog = false
            }
        )
    }

    if (showImportConfirmDialog) {
        ImportConfirmDialog(
            onDismiss = {
                showImportConfirmDialog = false
                pendingImportJson = null
            },
            onConfirm = {
                pendingImportJson?.let { json ->
                    val success = viewModel.importBackupJson(json)
                    if (success) {
                        notificationMessage = "Данные успешно восстановлены"
                        notificationIsSuccess = true
                    } else {
                        notificationMessage = "Не удалось восстановить данные: неверный формат файла"
                        notificationIsSuccess = false
                    }
                }
                showImportConfirmDialog = false
                pendingImportJson = null
            }
        )
    }

    if (showBackupDialog) {
        BackupDialog(
            viewModel = viewModel,
            onDismiss = { showBackupDialog = false },
            onExport = { exportLauncher.launch("cashflow_backup_${System.currentTimeMillis()}.json") },
            onImport = { importLauncher.launch(arrayOf("application/json", "*/*")) }
        )
    }

    notificationMessage?.let { msg ->
        InAppNotificationBanner(
            message = msg,
            isSuccess = notificationIsSuccess,
            onDismiss = { notificationMessage = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTransactionDialog(viewModel: BudgetViewModel, onDismiss: () -> Unit) {
    val monthData = viewModel.getCurrentMonthData()
    var txType by remember { mutableStateOf("expense") }
    var selectedCategory by remember {
        mutableStateOf(monthData.categories.expense.firstOrNull() ?: "")
    }
    var amountStr by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }

    val categories = if (txType == "income") monthData.categories.income else monthData.categories.expense

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderDark),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Новая операция", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BgInput, RoundedCornerShape(10.dp))
                        .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val expenseSelected = txType == "expense"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (expenseSelected) GreenAccent.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (expenseSelected) Modifier.border(1.5.dp, GreenAccent, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable {
                                txType = "expense"
                                selectedCategory = monthData.categories.expense.firstOrNull() ?: ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Расход", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (expenseSelected) GreenAccent else TextSecondary)
                    }

                    val incomeSelected = txType == "income"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (incomeSelected) GreenAccent.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (incomeSelected) Modifier.border(1.5.dp, GreenAccent, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable {
                                txType = "income"
                                selectedCategory = monthData.categories.income.firstOrNull() ?: ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Доход", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (incomeSelected) GreenAccent else TextSecondary)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Статья", fontSize = 11.sp, color = TextSecondary)
                    if (categories.isEmpty()) {
                        Text("Нет доступных статей.", fontSize = 11.sp, color = AccentRed)
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 130.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                categories.forEach { cat ->
                                    val isSelected = selectedCategory == cat
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isSelected) GreenAccent.copy(alpha = 0.16f) else BgInput)
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) GreenAccent else BorderDark,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .clickable { selectedCategory = cat }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = cat,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) GreenAccent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(0.38f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Сумма (₽)", fontSize = 11.sp, color = TextSecondary)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .background(BgInput, RoundedCornerShape(8.dp))
                                .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            BasicTextField(
                                value = amountStr,
                                onValueChange = { newVal ->
                                    val filtered = newVal.filter { it.isDigit() || it == '.' || it == ',' }
                                    if (filtered.count { it == '.' || it == ',' } <= 1) {
                                        amountStr = filtered
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(fontSize = 13.sp, lineHeight = 13.sp, platformStyle = PlatformTextStyle(includeFontPadding = false), color = TextPrimary),
                                cursorBrush = SolidColor(GreenAccent),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (amountStr.isEmpty()) {
                                            Text(
                                                text = "0",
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

                    Column(modifier = Modifier.weight(0.62f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Комментарий", fontSize = 11.sp, color = TextSecondary)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .background(BgInput, RoundedCornerShape(8.dp))
                                .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            BasicTextField(
                                value = comment,
                                onValueChange = { comment = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                textStyle = TextStyle(fontSize = 13.sp, lineHeight = 13.sp, platformStyle = PlatformTextStyle(includeFontPadding = false), color = TextPrimary),
                                cursorBrush = SolidColor(GreenAccent),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (comment.isEmpty()) {
                                            Text(
                                                text = "Например: магазин",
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
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, BorderDark),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            val amount = amountStr.replace(',', '.').toDoubleOrNull() ?: 0.0
                            if (amount > 0 && selectedCategory.isNotBlank()) {
                                viewModel.addTransaction(txType, selectedCategory, amount, comment.trim())
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Добавить", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun BackupDialog(viewModel: BudgetViewModel, onDismiss: () -> Unit, onExport: () -> Unit, onImport: () -> Unit) {
    val roundNumbers by viewModel.roundNumbers.collectAsState()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Резервная копия (JSON)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Button(
                    onClick = { onExport(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = AccentGreen),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Экспорт JSON в файл", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onImport(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = AccentBlue),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Импорт JSON из файла", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Округлять суммы до целых",
                        fontSize = 13.sp,
                        color = Color.White
                    )
                    Switch(
                        checked = roundNumbers,
                        onCheckedChange = { viewModel.toggleRoundNumbers(it) },
                        modifier = Modifier.scale(0.85f),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GreenAccent,
                            checkedTrackColor = GreenAccent.copy(alpha = 0.5f),
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = BgInput
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("Закрыть", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                }

                Text(
                    text = "Версия 2.0.0",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactBottomNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit
) {
    val itemColor = if (selected) Color(0xFF1ED760) else Color(0xFF8B949E)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon(itemColor)
        Text(
            text = label,
            fontSize = 11.sp,
            lineHeight = 11.sp,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            color = itemColor,
            maxLines = 1
        )
    }
}

@Composable
private fun BudgetNavIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val left = size.width * 0.10f
        val top = size.height * 0.18f
        val rectWidth = size.width * 0.80f
        val rectHeight = size.height * 0.64f
        val radius = 2.5.dp.toPx()

        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(rectWidth, rectHeight),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = strokePx)
        )

        val dividerY = top + rectHeight * 0.34f
        drawLine(
            color = color,
            start = Offset(left, dividerY),
            end = Offset(left + rectWidth, dividerY),
            strokeWidth = strokePx
        )
    }
}

@Composable
private fun CategoriesNavIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val dotX = size.width * 0.20f
        val dotRadius = strokePx * 0.62f
        val lineStartX = size.width * 0.36f
        val lineEndX = size.width * 0.84f
        val rows = listOf(0.27f, 0.50f, 0.73f)

        rows.forEach { fraction ->
            val y = size.height * fraction
            drawCircle(
                color = color,
                radius = dotRadius,
                center = Offset(dotX, y)
            )
            drawLine(
                color = color,
                start = Offset(lineStartX, y),
                end = Offset(lineEndX, y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun NotificationsNavIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height

        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.43f, h * 0.10f),
            size = Size(w * 0.14f, h * 0.16f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        val bellPath = Path().apply {
            moveTo(w * 0.19f, h * 0.73f)
            lineTo(w * 0.26f, h * 0.63f)
            lineTo(w * 0.27f, h * 0.44f)
            cubicTo(
                w * 0.27f, h * 0.26f,
                w * 0.37f, h * 0.19f,
                w * 0.50f, h * 0.19f
            )
            cubicTo(
                w * 0.63f, h * 0.19f,
                w * 0.73f, h * 0.26f,
                w * 0.73f, h * 0.44f
            )
            lineTo(w * 0.74f, h * 0.63f)
            lineTo(w * 0.81f, h * 0.73f)
            close()
        }

        drawPath(
            path = bellPath,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        drawCircle(
            color = color,
            radius = strokePx * 0.70f,
            center = Offset(w * 0.50f, h * 0.85f)
        )
    }
}

@Composable
private fun CopyFromPreviousMonthDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderDark),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Перенести статьи и планы с прошлого месяца в текущий?",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, BorderDark),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Перенести", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportConfirmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderDark),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Восстановить данные?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "Все текущие статьи, операции и уведомления будут заменены данными из резервной копии.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, BorderDark),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Text("Восстановить", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
@Composable
private fun FloppyDiskIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height

        val bodyPath = Path().apply {
            moveTo(w * 0.16f, h * 0.14f)
            lineTo(w * 0.72f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.28f)
            lineTo(w * 0.86f, h * 0.86f)
            lineTo(w * 0.16f, h * 0.86f)
            close()
        }
        drawPath(
            path = bodyPath,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawRect(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.34f, h * 0.24f),
            style = Stroke(width = strokePx, join = StrokeJoin.Round)
        )

        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.26f, h * 0.54f),
            size = Size(w * 0.48f, h * 0.32f),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            style = Stroke(width = strokePx)
        )
    }
}

@Composable
private fun CircularArrowsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val pad = w * 0.16f
        val arcSize = Size(w - pad * 2f, h - pad * 2f)

        drawArc(
            color = color,
            startAngle = -150f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        val topArrow = Path().apply {
            moveTo(w * 0.78f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.36f)
            lineTo(w * 0.67f, h * 0.34f)
        }
        drawPath(
            path = topArrow,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawArc(
            color = color,
            startAngle = 30f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        val bottomArrow = Path().apply {
            moveTo(w * 0.22f, h * 0.78f)
            lineTo(w * 0.18f, h * 0.64f)
            lineTo(w * 0.33f, h * 0.66f)
        }
        drawPath(
            path = bottomArrow,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

