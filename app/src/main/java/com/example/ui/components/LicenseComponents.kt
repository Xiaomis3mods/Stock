package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LicensePlan
import com.example.ui.theme.MercaditoTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LicensePlanSelector(
    selectedPlan: LicensePlan,
    onSelectPlan: (LicensePlan) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Duración de la licencia",
    subtitle: String = "Al vencer el tiempo seleccionado, la app se bloqueará sin borrar tus datos hasta renovarla con la contraseña maestra."
) {
    val ext = MercaditoTokens.colors
    val timedPlans = LicensePlan.entries.filter { !it.isPro }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            timedPlans.forEach { plan ->
                val selected = selectedPlan == plan
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPlan(plan) },
                    label = {
                        Text(
                            text = plan.shortLabel,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("license_plan_${plan.code}")
                )
            }
        }

        Surface(
            onClick = { onSelectPlan(LicensePlan.PRO) },
            shape = RoundedCornerShape(14.dp),
            color = if (selectedPlan.isPro) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                ext.cardSurface
            },
            border = BorderStroke(
                width = if (selectedPlan.isPro) 1.5.dp else 1.dp,
                color = if (selectedPlan.isPro) MaterialTheme.colorScheme.primary else ext.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("license_plan_pro")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (selectedPlan.isPro) Icons.Rounded.VerifiedUser else Icons.Rounded.AllInclusive,
                    contentDescription = null,
                    tint = if (selectedPlan.isPro) MaterialTheme.colorScheme.primary else ext.mutedText,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Licencia Pro",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedPlan.isPro) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = "Sin fecha de caducidad · Uso ilimitado en este dispositivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedPlan.isPro) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                            ext.mutedText
                        }
                    )
                }
            }
        }

        if (!selectedPlan.isPro) {
            Text(
                text = "Seleccionado: ${selectedPlan.label}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
