package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MovementEntity
import com.example.data.MovementType
import com.example.ui.DailyTrendPoint
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils

@Composable
fun MarketCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MercaditoTokens.colors.cardSurface,
    borderColor: Color = MercaditoTokens.colors.cardBorder,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        content()
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    accentContainer: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MercaditoTokens.colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(18.dp),
            color = MercaditoTokens.colors.cardSurface,
            border = BorderStroke(1.dp, MercaditoTokens.colors.cardBorder)
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(18.dp),
            color = MercaditoTokens.colors.cardSurface,
            border = BorderStroke(1.dp, MercaditoTokens.colors.cardBorder)
        ) {
            content()
        }
    }
}

@Composable
fun MovementRowItem(
    movement: MovementEntity,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    onUndo: (() -> Unit)? = null
) {
    val ext = MercaditoTokens.colors
    val (icon, tint, bg) = when (movement.type) {
        MovementType.SALE -> Triple(Icons.Rounded.ShoppingBag, ext.positive, ext.positiveContainer)
        MovementType.RESTOCK, MovementType.ADJUSTMENT_IN -> Triple(
            Icons.Rounded.AddCircleOutline,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        MovementType.SHRINKAGE -> Triple(Icons.Rounded.WarningAmber, ext.merma, ext.mermaContainer)
        MovementType.ADJUSTMENT_OUT -> Triple(Icons.Rounded.RemoveCircleOutline, ext.warning, ext.warningContainer)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = movement.type.label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = movement.productName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(bg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = movement.type.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
                    )
                }
            }
            val qtySign = if (movement.type.isOutgoing) "-" else "+"
            val reasonPart = if (movement.reason.isNotBlank()) " · ${movement.reason}" else ""
            Text(
                text = "$qtySign${FormatUtils.quantity(movement.quantity)} ${movement.unit} · ${FormatUtils.timeOnly(movement.timestamp)}$reasonPart",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = FormatUtils.currency(movement.totalAmount, currencySymbol),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (movement.type == MovementType.SHRINKAGE) ext.merma else MaterialTheme.colorScheme.onSurface
            )
            when (movement.type) {
                MovementType.SALE -> Text(
                    text = "+${FormatUtils.currency(movement.profit, currencySymbol)} gan.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.positive
                )
                MovementType.SHRINKAGE -> Text(
                    text = "Pérdida",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.merma
                )
                else -> Text(
                    text = movement.type.label.split(" ").first(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
            }
        }
        if (onUndo != null) {
            IconButton(
                onClick = onUndo,
                modifier = Modifier.testTag("undo_movement_${movement.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Undo,
                    contentDescription = "Revertir movimiento",
                    tint = ext.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyMarketState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    showCrateIllustration: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showCrateIllustration) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_crate),
                contentDescription = "Caja de mercado vacía",
                modifier = Modifier
                    .size(136.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MercaditoTokens.colors.cardBorder, RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MercaditoTokens.colors.mutedText,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("empty_state_action_button")
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun WeeklyTrendChart(
    points: List<DailyTrendPoint>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val salesColor = MaterialTheme.colorScheme.primary
    val profitColor = MercaditoTokens.colors.positive
    val mermaColor = MercaditoTokens.colors.merma
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val labelColor = MercaditoTokens.colors.mutedText

    val maxVal = points.maxOfOrNull { maxOf(it.sales, maxOf(kotlin.math.abs(it.netProfit), it.shrinkage)) }
        ?.coerceAtLeast(1.0) ?: 1.0

    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 320),
        label = "chart_grow"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = salesColor, label = "Ventas")
            LegendDot(color = profitColor, label = "Ganancia")
            LegendDot(color = mermaColor, label = "Merma")
        }
        Spacer(Modifier.height(14.dp))

        if (points.all { it.sales == 0.0 && it.shrinkage == 0.0 }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Registra ventas o mermas para ver la gráfica de 7 días",
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val count = points.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val chartHeight = size.height - 8.dp.toPx()

                // Baseline & subtle guides
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartHeight * (1f - frac)
                    drawLine(
                        color = trackColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                points.forEachIndexed { idx, p ->
                    val groupCenter = slotWidth * idx + slotWidth / 2f
                    val barW = (slotWidth * 0.21f).coerceIn(5.dp.toPx(), 12.dp.toPx())
                    val gap = 2.dp.toPx()

                    val salesH = ((p.sales / maxVal).toFloat() * chartHeight * progress).coerceAtLeast(0f)
                    val profitH = ((kotlin.math.max(0.0, p.netProfit) / maxVal).toFloat() * chartHeight * progress).coerceAtLeast(0f)
                    val mermaH = ((p.shrinkage / maxVal).toFloat() * chartHeight * progress).coerceAtLeast(0f)

                    val startX = groupCenter - (barW * 1.5f + gap)
                    drawRoundRect(
                        color = salesColor,
                        topLeft = Offset(startX, chartHeight - salesH),
                        size = Size(barW, salesH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = profitColor,
                        topLeft = Offset(startX + barW + gap, chartHeight - profitH),
                        size = Size(barW, profitH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = mermaColor,
                        topLeft = Offset(startX + (barW + gap) * 2, chartHeight - mermaH),
                        size = Size(barW, mermaH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                points.forEach { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = p.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor
                        )
                        if (p.sales > 0.0) {
                            Text(
                                text = FormatUtils.quantity(p.sales),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MercaditoTokens.colors.mutedText
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            androidx.compose.material3.TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
