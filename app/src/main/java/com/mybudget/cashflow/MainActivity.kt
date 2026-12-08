package com.mybudget.cashflow

import android.net.Uri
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModelProvider
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

private val GreenAccent = Color(0xFF2EA043)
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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: BudgetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showAddTxDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }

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
                        viewModel.importBackupJson(json)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Scaffold(
        topBar = {
            if (uiState.activeTab != "budget") {
                TopAppBar(
                    title = {
                        Text(
                            text = if (uiState.activeTab == "categories") "Управление статьями" else "Уведомления",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    },
                    actions = {
                        IconButton(onClick = { showBackupDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = GreenAccent)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BgCard)
                )
            }
        },
        bottomBar = {
            Column {
                Divider(color = BorderDark.copy(alpha = 0.6f), thickness = 0.5.dp)
                NavigationBar(
                    modifier = Modifier.height(58.dp),
                    containerColor = BgMain,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = uiState.activeTab == "budget",
                        onClick = { viewModel.switchTab("budget") },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Бюджет", fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GreenAccent,
                            selectedTextColor = GreenAccent,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = Color.Transparent
                        )
                    )
                    NavigationBarItem(
                        selected = uiState.activeTab == "categories",
                        onClick = { viewModel.switchTab("categories") },
                        icon = { Icon(Icons.Default.List, contentDescription = null) },
                        label = { Text("Статьи", fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GreenAccent,
                            selectedTextColor = GreenAccent,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = Color.Transparent
                        )
                    )
                    NavigationBarItem(
                        selected = uiState.activeTab == "notifications",
                        onClick = { viewModel.switchTab("notifications") },
                        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        label = { Text("Уведомления", fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GreenAccent,
                            selectedTextColor = GreenAccent,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = Color.Transparent
                        )
                    )
                }
            }
        },
        containerColor = BgMain
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (uiState.activeTab) {
                "budget" -> BudgetTab(viewModel)
                "categories" -> CategoriesTab(viewModel)
                "notifications" -> NotificationsTab(viewModel)
            }

            if (uiState.activeTab == "budget") {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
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

                    FloatingActionButton(
                        onClick = { showAddTxDialog = true },
                        containerColor = GreenAccent,
                        contentColor = Color.Black,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Добавить операцию", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }

    if (showAddTxDialog) {
        AddTransactionDialog(viewModel = viewModel, onDismiss = { showAddTxDialog = false })
    }

    if (showBackupDialog) {
        BackupDialog(
            onDismiss = { showBackupDialog = false },
            onExport = { exportLauncher.launch("cashflow_backup_${System.currentTimeMillis()}.json") },
            onImport = { importLauncher.launch(arrayOf("application/json", "*/*")) }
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
                                textStyle = TextStyle(fontSize = 13.sp, color = TextPrimary),
                                cursorBrush = SolidColor(GreenAccent),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { innerTextField ->
                                    if (amountStr.isEmpty()) {
                                        Text("0", fontSize = 13.sp, color = TextSecondary)
                                    }
                                    innerTextField()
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
                                textStyle = TextStyle(fontSize = 13.sp, color = TextPrimary),
                                cursorBrush = SolidColor(GreenAccent),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { innerTextField ->
                                    if (comment.isEmpty()) {
                                        Text("Например: магазин", fontSize = 13.sp, color = TextSecondary)
                                    }
                                    innerTextField()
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
fun BackupDialog(onDismiss: () -> Unit, onExport: () -> Unit, onImport: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderColor),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Резервная копия (JSON)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)

                Button(
                    onClick = { onExport(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = AccentGreen),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Экспорт JSON в файл", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onImport(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = AccentBlue),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Импорт JSON из файла", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Закрыть")
                }
            }
        }
    }
}

