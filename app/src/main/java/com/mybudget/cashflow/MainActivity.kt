package com.mybudget.cashflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = CashFlowDarkColorScheme) {
                MainScreen()
            }
        }

@Composable
fun MainScreen(viewModel: BudgetViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = BgCard) {
                NavigationBarItem(
                    selected = uiState.activeTab == "budget",
                    onClick = { viewModel.switchTab("budget") },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Бюджет") }
                )
                NavigationBarItem(
                    selected = uiState.activeTab == "categories",
                    onClick = { viewModel.switchTab("categories") },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("Статьи") }
                )
                NavigationBarItem(
                    selected = uiState.activeTab == "notifications",
                    onClick = { viewModel.switchTab("notifications") },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    label = { Text("Уведомления") }
                )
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
        }
    }
}

    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: BudgetViewModel = viewModel()) {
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
    Scaffold(
        topBar = {
            if (uiState.activeTab == "budget") {
                TopAppBar(
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.changeMonth(-1) }) {
                                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = TextPrimary)
                            }
                            Text(
                                text = "${months[uiState.currentMonth]} ${uiState.currentYear}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(onClick = { viewModel.changeMonth(1) }) {
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextPrimary)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showBackupDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = AccentGreen)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BgCard)
                )
            } else {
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
                            Icon(Icons.Default.Settings, contentDescription = null, tint = AccentGreen)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BgCard)
                )
            }
        },
        bottomBar = {
            Column {
                if (uiState.activeTab == "budget") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FloatingActionButton(
                            onClick = { showAddTxDialog = true },
                            containerColor = AccentGreen,
                            contentColor = Color.Black,
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                        }
                    }
                }

                NavigationBar(containerColor = BgCard, tonalElevation = 8.dp) {
                    NavigationBarItem(
                        selected = uiState.activeTab == "budget",
                        onClick = { viewModel.switchTab("budget") },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Бюджет") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = AccentGreen, selectedTextColor = AccentGreen, unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary, indicatorColor = BgCardHover)
                    )
                    NavigationBarItem(
                        selected = uiState.activeTab == "categories",
                        onClick = { viewModel.switchTab("categories") },
                        icon = { Icon(Icons.Default.List, contentDescription = null) },
                        label = { Text("Статьи") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = AccentGreen, selectedTextColor = AccentGreen, unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary, indicatorColor = BgCardHover)
                    )

@Composable
fun AddTransactionDialog(viewModel: BudgetViewModel, onDismiss: () -> Unit) {
    val monthData = viewModel.getCurrentMonthData()
    var txType by remember { mutableStateOf("expense") }
    var selectedCategory by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }

    val categories = if (txType == "income") monthData.categories.income else monthData.categories.expense

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderColor),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Новая операция", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)

                Row(
                    modifier = Modifier.fillMaxWidth().background(BgInput, RoundedCornerShape(8.dp)).border(1.dp, BorderColor, RoundedCornerShape(8.dp)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = { txType = "expense"; selectedCategory = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (txType == "expense") AccentRedDim else Color.Transparent, contentColor = if (txType == "expense") AccentRed else TextSecondary),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Расход", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { txType = "income"; selectedCategory = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (txType == "income") AccentGreenDim else Color.Transparent, contentColor = if (txType == "income") AccentGreen else TextSecondary),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Доход", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    placeholder = { Text("Сумма (₽)", color = TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = BgInput, unfocusedContainerColor = BgInput, focusedBorderColor = AccentGreen, unfocusedBorderColor = BorderColor, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Выберите статью:", fontSize = 12.sp, color = TextSecondary)
                if (categories.isEmpty()) {
                    Text("Нет доступных статей.", fontSize = 12.sp, color = AccentRed)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.heightIn(max = 150.dp)) {
                        categories.forEach { cat ->
                            Button(
                                onClick = { selectedCategory = cat },
                                colors = ButtonDefaults.buttonColors(containerColor = if (selectedCategory == cat) AccentGreenDim else BgInput, contentColor = if (selectedCategory == cat) AccentGreen else TextPrimary),
                                border = BorderStroke(1.dp, if (selectedCategory == cat) AccentGreen else BorderColor),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth().height(36.dp)
                            ) {
                                Text(cat, fontSize = 13.sp)
                            }
                        }
                    }
                }

                    NavigationBarItem(

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    placeholder = { Text("Комментарий", color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = BgInput, unfocusedContainerColor = BgInput, focusedBorderColor = AccentGreen, unfocusedBorderColor = BorderColor, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, BorderColor),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Отмена")
                    }

                    Button(
                        onClick = {
                            val amount = amountStr.toDoubleOrNull() ?: 0.0
                            if (amount > 0 && selectedCategory.isNotBlank()) {
                                viewModel.addTransaction(txType, selectedCategory, amount, comment.trim())
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.Bold)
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

                        selected = uiState.activeTab == "notifications",
                        onClick = { viewModel.switchTab("notifications") },
                        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        label = { Text("Уведомления") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = AccentGreen, selectedTextColor = AccentGreen, unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary, indicatorColor = BgCardHover)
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

        }
    }

