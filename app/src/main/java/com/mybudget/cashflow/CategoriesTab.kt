package com.mybudget.cashflow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun CategoriesTab(viewModel: BudgetViewModel) {
    val monthData = viewModel.getCurrentMonthData()
    var selectedType by remember { mutableStateOf("expense") }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgMain).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(BgInput, RoundedCornerShape(8.dp)).border(1.dp, BorderColor, RoundedCornerShape(8.dp)).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = { selectedType = "expense" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedType == "expense") AccentGreenDim else Color.Transparent,
                    contentColor = if (selectedType == "expense") AccentGreen else TextSecondary
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Text("Расходы", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { selectedType = "income" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedType == "income") AccentGreenDim else Color.Transparent,
                    contentColor = if (selectedType == "income") AccentGreen else TextSecondary
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Text("Доходы", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(44.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Добавить статью", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { viewModel.syncPreviousMonthCategories() },
                colors = ButtonDefaults.buttonColors(containerColor = BgCard, contentColor = AccentGreen),
                border = BorderStroke(1.dp, BorderColor),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Text("Синхронизировать", fontWeight = FontWeight.Bold)
            }
        }

        val list = if (selectedType == "income") monthData.categories.income else monthData.categories.expense

        Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = BgCard),
            border = BorderStroke(1.dp, BorderColor),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp).fillMaxSize()) {
                Text(
                    text = if (selectedType == "income") "Статьи доходов" else "Статьи расходов",
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (list.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Нет статей", color = TextSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(list.indices.toList()) { index ->
                            val catName = list[index]
                            Card(
                                colors = CardDefaults.cardColors(containerColor = BgInput),
                                border = BorderStroke(1.dp, BorderColor),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(catName, fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                                    IconButton(onClick = { viewModel.deleteCategory(selectedType, index) }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = AccentRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCategoryDialog(
            type = selectedType,
            onDismiss = { showAddDialog = false },
            onAdd = { name ->
                viewModel.addCategory(selectedType, name)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun AddCategoryDialog(type: String, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            border = BorderStroke(1.dp, BorderColor),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (type == "income") "Новая статья дохода" else "Новая статья расхода",
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Название статьи", color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgInput, unfocusedContainerColor = BgInput,
                        focusedBorderColor = AccentGreen, unfocusedBorderColor = BorderColor,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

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
                        onClick = { if (name.isNotBlank()) onAdd(name.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Добавить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
