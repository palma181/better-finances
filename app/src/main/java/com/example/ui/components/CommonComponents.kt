package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalDining
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CategorySpending
import com.example.data.model.CurrencyCode
import com.example.data.model.DateUtils
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinancePeriod
import com.example.data.model.IncomeCategory
import com.example.data.model.PeriodGranularity
import com.example.data.model.TransactionType
import com.example.data.model.formatCurrency
import com.example.ui.theme.LocalFinanceColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodNavigator(
    selectedPeriod: FinancePeriod,
    onSelectGranularity: (PeriodGranularity) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetToToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var slideDirection by remember { mutableIntStateOf(1) }
    val isCurrentPeriod = remember(selectedPeriod) {
        selectedPeriod.includesDate(DateUtils.todayIso())
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                PeriodGranularity.entries.forEachIndexed { index, granularity ->
                    SegmentedButton(
                        selected = selectedPeriod.granularity == granularity,
                        onClick = { onSelectGranularity(granularity) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = PeriodGranularity.entries.size,
                        ),
                        modifier = Modifier.testTag("period_granularity_${granularity.name.lowercase()}"),
                    ) {
                        Text(text = granularity.label)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        slideDirection = -1
                        onPreviousPeriod()
                    },
                    modifier = Modifier.testTag("period_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Período anterior",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedContent(
                        targetState = selectedPeriod,
                        transitionSpec = {
                            (slideInHorizontally(
                                animationSpec = tween(260),
                                initialOffsetX = { fullWidth -> slideDirection * (fullWidth / 3) },
                            ) + fadeIn(animationSpec = tween(220))) togetherWith
                                (slideOutHorizontally(
                                    animationSpec = tween(220),
                                    targetOffsetX = { fullWidth -> -slideDirection * (fullWidth / 3) },
                                ) + fadeOut(animationSpec = tween(180)))
                        },
                        label = "period_label_slide",
                    ) { period ->
                        Text(
                            text = period.formattedTitle(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }

                    if (!isCurrentPeriod) {
                        TextButton(
                            onClick = {
                                slideDirection = 1
                                onResetToToday()
                            },
                            modifier = Modifier.height(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Ir a hoy",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        slideDirection = 1
                        onNextPeriod()
                    },
                    modifier = Modifier.testTag("period_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Período siguiente",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun FinanceProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "progress_anim",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .height(9.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color),
        )
    }
}

@Composable
fun ExpenseDonutChart(
    items: List<CategorySpending>,
    totalExpenses: Double,
    currency: CurrencyCode,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val palette = LocalFinanceColors.current.categoryColors
    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(154.dp)) {
            val strokePx = 18.dp.toPx()
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)

            if (items.isEmpty() || totalExpenses <= 0.0) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            } else {
                var startAngle = -90f
                val gap = if (items.size > 1) 4f else 0f
                items.forEach { entry ->
                    val sweep = (entry.shareOfExpenses * 360f) - gap
                    if (sweep > 0.5f) {
                        drawArc(
                            color = palette[entry.category.colorIndex % palette.size],
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                        )
                    }
                    startAngle += entry.shareOfExpenses * 360f
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatCurrency(totalExpenses, currency),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun categoryColor(category: ExpenseCategory): Color {
    val palette = LocalFinanceColors.current.categoryColors
    return palette[category.colorIndex % palette.size]
}

fun categoryIcon(type: TransactionType, categoryLabel: String): ImageVector {
    if (type == TransactionType.INCOME) {
        return when (IncomeCategory.fromLabel(categoryLabel)) {
            IncomeCategory.SUELDO -> Icons.Rounded.Work
            IncomeCategory.VENTAS -> Icons.Rounded.Sell
            IncomeCategory.OTROS_INGRESOS -> Icons.Rounded.AttachMoney
        }
    }
    return when (ExpenseCategory.fromLabel(categoryLabel)) {
        ExpenseCategory.COMIDA -> Icons.Rounded.LocalDining
        ExpenseCategory.TRANSPORTE -> Icons.Rounded.DirectionsCar
        ExpenseCategory.CASA -> Icons.Rounded.Home
        ExpenseCategory.SERVICIOS -> Icons.Rounded.Bolt
        ExpenseCategory.SALUD -> Icons.Rounded.Favorite
        ExpenseCategory.OCIO -> Icons.Rounded.SportsEsports
        ExpenseCategory.ROPA -> Icons.Rounded.Checkroom
        ExpenseCategory.EDUCACION -> Icons.Rounded.School
        ExpenseCategory.OTROS -> Icons.Rounded.MoreHoriz
    }
}

@Composable
fun CategoryIconBadge(
    type: TransactionType,
    categoryLabel: String,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val tint = if (type == TransactionType.INCOME) {
        financeColors.income
    } else {
        categoryColor(ExpenseCategory.fromLabel(categoryLabel))
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = categoryIcon(type, categoryLabel),
            contentDescription = categoryLabel,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
