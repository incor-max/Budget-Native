package com.mybudget.cashflow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private fun formatMoney(amount: Double, roundNumbers: Boolean): String {
    val symbols = DecimalFormatSymbols(Locale("ru", "RU")).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    }
    val pattern = if (roundNumbers) "#,##0" else "#,##0.00"
    val formatter = DecimalFormat(pattern, symbols)
    return "${formatter.format(amount)} ₽"
}

private val BudgetGreen = Color(0xFF3FB950)
private val BudgetRed = Color(0xFFF85149)
private val BudgetBorder = Color(0xFF30363D)

@Composable
fun BudgetTab(viewModel: BudgetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val roundNumbers by viewModel.roundNumbers.collectAsState()
    val monthData = viewModel.getCurrentMonthData()
    val monthKey = viewModel.getMonthKey(uiState.currentYear, uiState.currentMonth)

    val incomeFacts = remember(uiState.version, monthKey) {
        val map = mutableMapOf<String, Double>()
        monthData.operations.filter { it.type == "income" }.forEach {
            map[it.category] = (map[it.category] ?: 0.0) + it.amount
        }
        map
    }

    val expenseFacts = remember(uiState.version, monthKey) {
        val map = mutableMapOf<String, Double>()
        monthData.operations.filter { it.type == "expense" }.forEach {
            map[it.category] = (map[it.category] ?: 0.0) + it.amount
        }
        map
    }

    var totalIncomePlan = 0.0
    var totalIncomeFact = 0.0
    for (cat in monthData.categories.income) {
        totalIncomePlan += (monthData.plans["income_$cat"] ?: 0.0)
        totalIncomeFact += (incomeFacts[cat] ?: 0.0)
    }

    var totalExpensePlan = 0.0
    var totalExpenseFact = 0.0
    var totalExpenseOverrun = 0.0
    for (cat in monthData.categories.expense) {
        val plan = monthData.plans["expense_$cat"] ?: 0.0
        val fact = expenseFacts[cat] ?: 0.0
        totalExpensePlan += plan
        totalExpenseFact += fact
        if (plan > 0 && fact > plan) totalExpenseOverrun += (fact - plan)
    }

    val rollingBalance = viewModel.calculateRollingBalance(uiState.currentYear, uiState.currentMonth)
    val balanceColor = if (rollingBalance >= 0) BudgetGreen else BudgetRed
    var selectedDetailsCat by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgMain)
            .padding(horizontal = 10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryCard("Доходы", formatMoney(totalIncomeFact, roundNumbers), BudgetGreen, Modifier.weight(1f))
                SummaryCard("Расходы", formatMoney(totalExpenseFact, roundNumbers), BudgetRed, Modifier.weight(1f))
                SummaryCard("Остаток", formatMoney(rollingBalance, roundNumbers), balanceColor, Modifier.weight(1f))
            }
        }
        item {
            BudgetSectionCard(
                title = "Доходы",
                categories = monthData.categories.income,
                type = "income",
                monthKey = monthKey,
                plans = monthData.plans,
                facts = incomeFacts,
                totalPlan = totalIncomePlan,
                totalFact = totalIncomeFact,
                roundNumbers = roundNumbers,
                onPlanChange = { cat, valVal -> viewModel.updatePlan("income", cat, valVal) },
                onCategoryClick = { cat -> selectedDetailsCat = Pair("income", cat) }
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
        item {
            BudgetSectionCard(
                title = "Расходы",
                categories = monthData.categories.expense,
                type = "expense",
                monthKey = monthKey,
                plans = monthData.plans,
                facts = expenseFacts,
                totalPlan = totalExpensePlan,
                totalFact = totalExpenseFact,
                totalOverrun = totalExpenseOverrun,
                roundNumbers = roundNumbers,
                onPlanChange = { cat, valVal -> viewModel.updatePlan("expense", cat, valVal) },
                onCategoryClick = { cat -> selectedDetailsCat = Pair("expense", cat) }
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
        item {
            Spacer(modifier = Modifier.height(68.dp))
        }
    }

    selectedDetailsCat?.let { (type, category) ->
        CategoryDetailsDialog(
            type = type,
            category = category,
            monthData = monthData,
            version = uiState.version,
            roundNumbers = roundNumbers,
            onDismiss = { selectedDetailsCat = null },
            onDeleteOp = { viewModel.deleteTransaction(it) }
        )
    }
}



@Composable
fun SummaryCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = BorderStroke(1.dp, BudgetBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = TextSecondary,
                maxLines = 1,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Text(
                text = value,
                fontSize = 14.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
        }
    }
}

private fun formatPlanInput(value: Double): String {
    if (value <= 0.0) return ""
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        value.toString().replace('.', ',')
    }
}

@Composable
fun PlanInputField(
    initialValue: Double,
    monthKey: String,
    categoryKey: String,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(monthKey, categoryKey) { mutableStateOf(formatPlanInput(initialValue)) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(initialValue, monthKey, categoryKey) {
        if (!isFocused) {
            val currentParsed = text.replace(',', '.').toDoubleOrNull() ?: 0.0
            if (currentParsed != initialValue) {
                text = formatPlanInput(initialValue)
            }
        }
    }

    Box(
        modifier = modifier
            .height(28.dp)
            .background(BgInput, RoundedCornerShape(8.dp))
            .border(1.dp, if (isFocused) BudgetGreen else BudgetBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        BasicTextField(
            value = text,
            onValueChange = { newVal ->
                val filtered = newVal.filter { it.isDigit() || it == '.' || it == ',' }
                if (filtered.count { it == '.' || it == ',' } <= 1) {
                    text = filtered
                    onValueChange(filtered.replace(',', '.').toDoubleOrNull() ?: 0.0)
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(
                fontSize = 12.sp,
                lineHeight = 12.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                color = TextPrimary,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(BudgetGreen),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused },
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = "0",
                            fontSize = 12.sp,
                            lineHeight = 12.sp,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            color = TextSecondary.copy(alpha = 0.6f),
                            textAlign = TextAlign.End
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
fun BudgetSectionCard(
    title: String,
    categories: List<String>,
    type: String,
    monthKey: String,
    plans: Map<String, Double>,
    facts: Map<String, Double>,
    totalPlan: Double,
    totalFact: Double,
    totalOverrun: Double = 0.0,
    roundNumbers: Boolean,
    onPlanChange: (String, Double) -> Unit,
    onCategoryClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = BorderStroke(1.dp, BudgetBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("СТАТЬЯ", fontSize = 10.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.40f))
                Text("ПЛАН", fontSize = 10.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(0.30f))
                Text("ФАКТ", fontSize = 10.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(0.30f))
            }

            HorizontalDivider(thickness = 1.dp, color = Color(0xFF363D47))

            categories.forEach { cat ->
                val plan = plans["${type}_$cat"] ?: 0.0
                val fact = facts[cat] ?: 0.0
                val isOverrun = type == "expense" && plan > 0 && fact > plan

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cat,
                        fontSize = 12.sp,
                        lineHeight = 13.sp,
                        color = AccentBlue,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .weight(0.40f)
                            .padding(end = 6.dp)
                            .clickable { onCategoryClick(cat) },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )

                    PlanInputField(
                        initialValue = plan,
                        monthKey = monthKey,
                        categoryKey = "${type}_$cat",
                        onValueChange = { onPlanChange(cat, it) },
                        modifier = Modifier.weight(0.30f)
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.30f)
                            .padding(start = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = formatMoney(fact, roundNumbers),
                            fontSize = 12.sp,
                            lineHeight = 12.sp,
                            color = if (isOverrun) BudgetRed else TextPrimary,
                            fontWeight = if (isOverrun) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.End,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                        )
                        if (isOverrun) {
                            Text(
                                text = "+${formatMoney(fact - plan, roundNumbers)}",
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.End,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = Color(0xFF363D47))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Итого",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.weight(0.40f)
                )
                Text(
                    text = formatMoney(totalPlan, roundNumbers),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.30f)
                )
                Column(
                    modifier = Modifier
                        .weight(0.30f)
                        .padding(start = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatMoney(totalFact, roundNumbers),
                        fontSize = 12.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (type == "expense") BudgetRed else TextPrimary,
                        textAlign = TextAlign.End,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                    if (type == "expense" && totalOverrun > 0) {
                        Text(
                            text = "+${formatMoney(totalOverrun, roundNumbers)}",
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.End,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                        )
                    }
                }
            }
        }
    }
}



@Composable
fun CategoryDetailsDialog(
    type: String,
    category: String,
    monthData: MonthData,
    version: Long,
    roundNumbers: Boolean,
    onDismiss: () -> Unit,
    onDeleteOp: (String) -> Unit
) {
    val ops = remember(version, type, category) {
        monthData.operations.filter { it.type == type && it.category == category }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BudgetBorder),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .heightIn(max = 460.dp)
                .padding(horizontal = 18.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Статья: $category",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть",
                        tint = TextSecondary,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onDismiss() }
                    )
                }

                if (ops.isEmpty()) {
                    Text(
                        text = "Нет операций",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ops, key = { it.id }) { op ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = BgInput),
                                border = BorderStroke(1.dp, BudgetBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val prefix = if (op.type == "income") "+" else "-"
                                        Text(
                                            text = "$prefix${formatMoney(op.amount, roundNumbers)}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (op.type == "income") BudgetGreen else BudgetRed
                                        )
                                        if (op.comment.isNotBlank()) {
                                            Text(
                                                text = op.comment,
                                                fontSize = 14.sp,
                                                color = TextPrimary
                                            )
                                        }
                                        Text(
                                            text = op.date,
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteOp(op.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Удалить",
                                            tint = BudgetRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                    border = BorderStroke(1.dp, BudgetBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("Закрыть", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                }
            }
        }
    }
}