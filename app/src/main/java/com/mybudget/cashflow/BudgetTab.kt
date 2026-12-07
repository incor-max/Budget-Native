package com.mybudget.cashflow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun BudgetTab(viewModel: BudgetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val monthData = viewModel.getCurrentMonthData()

    val incomeFacts = remember(monthData) {
        val map = mutableMapOf<String, Double>()
        monthData.operations.filter { it.type == "income" }.forEach {
            map[it.category] = (map[it.category] ?: 0.0) + it.amount
        }
        map
    }

    val expenseFacts = remember(monthData) {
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
        if (fact > plan) totalExpenseOverrun += (fact - plan)
    }

    val rollingBalance = viewModel.calculateRollingBalance(uiState.currentYear, uiState.currentMonth)
    var selectedDetailsCat by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgMain).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryCard("Доходы", MoneyUtils.format(totalIncomeFact), AccentGreen, Modifier.weight(1f))
                SummaryCard("Расходы", MoneyUtils.format(totalExpenseFact), AccentRed, Modifier.weight(1f))
                SummaryCard("Остаток", MoneyUtils.format(rollingBalance), TextPrimary, Modifier.weight(1f))
            }
        }
        item {
            BudgetSectionCard(
                title = "Доходы", categories = monthData.categories.income, type = "income",
                plans = monthData.plans, facts = incomeFacts, totalPlan = totalIncomePlan, totalFact = totalIncomeFact,
                onPlanChange = { cat, valVal -> viewModel.updatePlan("income", cat, valVal) },
                onCategoryClick = { cat -> selectedDetailsCat = Pair("income", cat) }
            )
        }
        item {
            BudgetSectionCard(
                title = "Расходы", categories = monthData.categories.expense, type = "expense",
                plans = monthData.plans, facts = expenseFacts, totalPlan = totalExpensePlan, totalFact = totalExpenseFact, totalOverrun = totalExpenseOverrun,
                onPlanChange = { cat, valVal -> viewModel.updatePlan("expense", cat, valVal) },
                onCategoryClick = { cat -> selectedDetailsCat = Pair("expense", cat) }
            )
        }
    }

    selectedDetailsCat?.let { (type, category) ->
        CategoryDetailsDialog(type = type, category = category, monthData = monthData, onDismiss = { selectedDetailsCat = null }, onDeleteOp = { viewModel.deleteTransaction(it) })
    }
}


@Composable
fun SummaryCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = BorderStroke(1.dp, BorderColor),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 11.sp, color = TextSecondary, maxLines = 1)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
    }
}

@Composable
fun PlanInputField(initialValue: Double, onValueChange: (Double) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(initialValue) { mutableStateOf(if (initialValue > 0) initialValue.toInt().toString() else "") }

    OutlinedTextField(
        value = text,
        onValueChange = { newVal ->
            if (newVal.all { it.isDigit() }) {
                text = newVal
                onValueChange(newVal.toDoubleOrNull() ?: 0.0)
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = BgInput,
            unfocusedContainerColor = BgInput,
            focusedBorderColor = AccentGreen,
            unfocusedBorderColor = BorderColor,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        ),
        shape = RoundedCornerShape(6.dp),
        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, textAlign = TextAlign.End),
        modifier = modifier.width(80.dp).height(42.dp)
    )
}

@Composable
fun BudgetSectionCard(
    title: String,
    categories: List<String>,
    type: String,
    plans: Map<String, Double>,
    facts: Map<String, Double>,
    totalPlan: Double,
    totalFact: Double,
    totalOverrun: Double = 0.0,
    onPlanChange: (String, Double) -> Unit,
    onCategoryClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = BorderStroke(1.dp, BorderColor),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary, modifier = Modifier.padding(bottom = 8.dp))
            
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("СТАТЬЯ", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.44f))
                Text("ПЛАН", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.28f))
                Text("ФАКТ", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.28f))
            }

            Divider(color = BorderColor, thickness = 1.dp)

            categories.forEach { cat ->
                val plan = plans["${type}_$cat"] ?: 0.0
                val fact = facts[cat] ?: 0.0
                val isOverrun = type == "expense" && fact > plan

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cat,
                        fontSize = 13.sp,
                        color = AccentBlue,
                        modifier = Modifier.weight(0.44f).clickable { onCategoryClick(cat) },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    PlanInputField(
                        initialValue = plan,
                        onValueChange = { onPlanChange(cat, it) },
                        modifier = Modifier.weight(0.28f)
                    )

                    Column(modifier = Modifier.weight(0.28f), horizontalAlignment = Alignment.End) {
                        Text(
                            MoneyUtils.format(fact),
                            fontSize = 13.sp,
                            color = if (isOverrun) AccentRed else TextPrimary,
                            fontWeight = if (isOverrun) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.End
                        )
                        if (isOverrun) {
                            Text("+${MoneyUtils.format(fact - plan)}", fontSize = 11.sp, color = TextSecondary, textAlign = TextAlign.End)
                        }
                    }
                }
                Divider(color = BorderColor.copy(alpha = 0.5f), thickness = 0.5.dp)
            }

            Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("ИТОГО ${title.uppercase()}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(0.44f))
                Text(MoneyUtils.format(totalPlan), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary, textAlign = TextAlign.End, modifier = Modifier.weight(0.28f))
                Column(modifier = Modifier.weight(0.28f), horizontalAlignment = Alignment.End) {
                    Text(
                        MoneyUtils.format(totalFact),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (type == "income") AccentGreen else AccentRed,
                        textAlign = TextAlign.End
                    )
                    if (totalOverrun > 0) {
                        Text("+${MoneyUtils.format(totalOverrun)}", fontSize = 11.sp, color = TextSecondary, textAlign = TextAlign.End)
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
    onDismiss: () -> Unit,
    onDeleteOp: (String) -> Unit
) {
    val ops = monthData.operations.filter { it.type == type && it.category == category }
    val total = ops.sumOf { it.amount }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderColor),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(category, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = TextSecondary)
                    }
                }

                Text("Всего: ${MoneyUtils.format(total)}", fontSize = 13.sp, color = if (type == "income") AccentGreen else AccentRed, modifier = Modifier.padding(bottom = 12.dp))

                if (ops.isEmpty()) {
                    Text("Нет операций", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.padding(vertical = 16.dp))
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 260.dp)) {
                        items(ops) { op ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = BgInput),
                                border = BorderStroke(1.dp, BorderColor),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(MoneyUtils.format(op.amount), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (op.type == "income") AccentGreen else AccentRed)
                                        if (op.comment.isNotBlank()) Text(op.comment, fontSize = 12.sp, color = TextPrimary)
                                        Text(op.date, fontSize = 10.sp, color = TextSecondary)
                                    }
                                    IconButton(onClick = { onDeleteOp(op.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = AccentRed)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BgInput),
                    border = BorderStroke(1.dp, BorderColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Закрыть", color = TextPrimary)
                }
            }
        }
    }
}