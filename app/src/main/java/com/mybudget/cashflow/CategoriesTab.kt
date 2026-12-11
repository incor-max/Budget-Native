package com.mybudget.cashflow

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val CatGreenAccent = Color(0xFF3FB950)
private val CatBorderDark = Color(0xFF30363D)
private val CatPlateBg = Color(0xFF0D1117)
private val CatHeaderGray = Color(0xFF8B949E)
private val CatRedCross = Color(0xFFF85149)

@Composable
fun CategoriesTab(viewModel: BudgetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val monthData = remember(uiState.currentYear, uiState.currentMonth, uiState.version) {
        viewModel.getCurrentMonthData()
    }

    var categoryToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // Pair(type, catName)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgMain)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 66.dp, top = 12.dp, bottom = 176.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategorySectionCard(
                title = "Статьи расходов",
                items = monthData.categories.expense,
                onDelete = { catName -> categoryToDelete = "expense" to catName }
            )

            CategorySectionCard(
                title = "Статьи доходов",
                items = monthData.categories.income,
                onDelete = { catName -> categoryToDelete = "income" to catName }
            )
        }
    }

    categoryToDelete?.let { (type, catName) ->
        DeleteCategoryConfirmDialog(
            categoryName = catName,
            onDismiss = { categoryToDelete = null },
            onConfirm = {
                viewModel.deleteCategoryByName(type, catName)
                categoryToDelete = null
            }
        )
    }
}


private data class StarConfig(
    val xRatio: Float,
    val yRatio: Float,
    val radiusDp: Float,
    val colorType: Int, // 0: #2EA043, 1: #8B949E, 2: #E6EDF3
    val animDuration: Int,
    val initialAlpha: Float
)

@Composable
fun StarrySkyDecorativeOverlay(modifier: Modifier = Modifier) {
    val stars = remember {
        listOf(
            StarConfig(0.2f, 0.08f, 1.2f, 1, 2500, 0.3f),
            StarConfig(0.7f, 0.12f, 2.2f, 0, 3700, 0.6f),
            StarConfig(0.4f, 0.18f, 1.5f, 2, 4900, 0.2f),
            StarConfig(0.85f, 0.22f, 2.8f, 1, 2500, 0.5f),
            StarConfig(0.15f, 0.27f, 1.0f, 0, 3700, 0.4f),
            StarConfig(0.55f, 0.31f, 2.0f, 2, 4900, 0.7f),
            StarConfig(0.3f, 0.37f, 1.8f, 1, 2500, 0.25f),
            StarConfig(0.75f, 0.42f, 1.4f, 0, 3700, 0.55f),
            StarConfig(0.1f, 0.48f, 2.5f, 2, 4900, 0.35f),
            StarConfig(0.5f, 0.53f, 1.1f, 1, 2500, 0.65f),
            StarConfig(0.9f, 0.58f, 2.1f, 0, 3700, 0.15f),
            StarConfig(0.25f, 0.63f, 1.6f, 2, 4900, 0.45f),
            StarConfig(0.65f, 0.68f, 2.7f, 1, 2500, 0.75f),
            StarConfig(0.38f, 0.74f, 1.3f, 0, 3700, 0.3f),
            StarConfig(0.8f, 0.78f, 1.9f, 2, 4900, 0.5f),
            StarConfig(0.18f, 0.83f, 2.4f, 1, 2500, 0.2f),
            StarConfig(0.6f, 0.87f, 1.0f, 0, 3700, 0.8f),
            StarConfig(0.45f, 0.92f, 2.2f, 2, 4900, 0.4f),
            StarConfig(0.92f, 0.96f, 1.5f, 1, 2500, 0.6f),
            StarConfig(0.08f, 0.15f, 1.7f, 0, 4900, 0.35f),
            StarConfig(0.52f, 0.25f, 2.3f, 2, 2500, 0.7f),
            StarConfig(0.32f, 0.45f, 1.2f, 1, 3700, 0.45f),
            StarConfig(0.68f, 0.55f, 2.6f, 0, 4900, 0.25f),
            StarConfig(0.22f, 0.70f, 1.6f, 2, 2500, 0.55f),
            StarConfig(0.82f, 0.85f, 1.4f, 1, 3700, 0.3f),
            StarConfig(0.48f, 0.97f, 2.0f, 0, 4900, 0.65f)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "StarrySkyTransition")

    val alpha1 = infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "StarAlpha1"
    ).value

    val alpha2 = infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(3700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "StarAlpha2"
    ).value

    val alpha3 = infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(4900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "StarAlpha3"
    ).value

    val cGreen = Color(0xFF3FB950)
    val cGray = Color(0xFF8B949E)
    val cLight = Color(0xFFE6EDF3)

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                // Do not consume or intercept touches, allow events to pass through
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            stars.forEach { star ->
                val currentAlpha = when (star.animDuration) {
                    2500 -> alpha1
                    3700 -> alpha2
                    else -> alpha3
                }.let { base ->
                    (base * (0.8f + star.initialAlpha * 0.4f)).coerceIn(0.15f, 0.85f)
                }

                val color = when (star.colorType) {
                    0 -> cGreen
                    1 -> cGray
                    else -> cLight
                }.copy(alpha = currentAlpha)

                val cx = star.xRatio * width
                val cy = star.yRatio * height
                val radiusPx = star.radiusDp.dp.toPx()

                drawCircle(
                    color = color,
                    radius = radiusPx,
                    center = androidx.compose.ui.geometry.Offset(cx, cy)
                )
            }
        }
    }
}

@Composable
private fun CategorySectionCard(
    title: String,
    items: List<String>,
    onDelete: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = BorderStroke(1.dp, CatBorderDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = CatHeaderGray
            )

            if (items.isEmpty()) {
                Text(
                    text = "Нет статей",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach { catName ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .background(CatPlateBg, RoundedCornerShape(8.dp))
                                .border(1.dp, CatBorderDark, RoundedCornerShape(8.dp))
                                .padding(start = 12.dp, end = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = catName,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { onDelete(catName) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Удалить статью",
                                    tint = CatRedCross,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteCategoryConfirmDialog(
    categoryName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, CatBorderDark),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Удалить статью?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "Вместе со статьёй «$categoryName» будут безвозвратно удалены все связанные с ней операции.",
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
                        border = BorderStroke(1.dp, CatBorderDark),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = CatRedCross, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Удалить", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AddCategoryDialog(
    initialType: String = "expense",
    onDismiss: () -> Unit,
    onAdd: (type: String, name: String) -> Unit
) {
    var selectedType by remember { mutableStateOf(initialType) }
    var name by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = BorderStroke(1.dp, CatBorderDark),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Новая статья",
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BgInput, RoundedCornerShape(10.dp))
                        .border(1.dp, CatBorderDark, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val expenseSelected = selectedType == "expense"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (expenseSelected) CatGreenAccent.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (expenseSelected) Modifier.border(1.5.dp, CatGreenAccent, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable { selectedType = "expense" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Расход",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (expenseSelected) CatGreenAccent else TextSecondary
                        )
                    }

                    val incomeSelected = selectedType == "income"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (incomeSelected) CatGreenAccent.copy(alpha = 0.16f) else Color.Transparent)
                            .then(if (incomeSelected) Modifier.border(1.5.dp, CatGreenAccent, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable { selectedType = "income" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Доход",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (incomeSelected) CatGreenAccent else TextSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Название статьи", fontSize = 11.sp, color = TextSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .background(BgInput, RoundedCornerShape(8.dp))
                            .border(1.dp, CatBorderDark, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            textStyle = TextStyle(fontSize = 13.sp, lineHeight = 13.sp, platformStyle = PlatformTextStyle(includeFontPadding = false), color = TextPrimary),
                            cursorBrush = SolidColor(CatGreenAccent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (name.isEmpty()) {
                                        Text(
                                            text = "Например: Продукты",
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BgInput, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, CatBorderDark),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = { if (name.isNotBlank()) onAdd(selectedType, name.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = CatGreenAccent, contentColor = Color.Black),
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
