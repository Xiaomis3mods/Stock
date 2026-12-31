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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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

@Composable
fun RenewLicenseDialog(
    currentPlan: LicensePlan,
    currentExpiresAt: Long? = null,
    onVerifyMasterPassword: (String) -> Boolean,
    onRenewWithMasterPassword: (masterPassword: String, plan: LicensePlan) -> Boolean,
    onRenewCustomDaysWithMasterPassword: (masterPassword: String, days: Int) -> Boolean = { _, _ -> false },
    onDismiss: () -> Unit
) {
    val ext = MercaditoTokens.colors
    var masterPassword by remember { mutableStateOf("") }
    var verifiedMasterPassword by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var selectedPlan by remember(currentPlan) {
        mutableStateOf(if (currentPlan.isPro) LicensePlan.PRO else LicensePlan.MONTH_1)
    }
    var useManualDays by remember { mutableStateOf(false) }
    var manualDaysInput by remember { mutableStateOf("") }
    var manualDaysError by remember { mutableStateOf<String?>(null) }

    val isUnlocked = verifiedMasterPassword != null
    val parsedManualDays = manualDaysInput.trim().toIntOrNull()
    val validManualDays = parsedManualDays?.takeIf { it in 1..36_500 }

    val nowMillis = remember { System.currentTimeMillis() }
    val extendsActive = !currentPlan.isPro && currentExpiresAt != null && currentExpiresAt > nowMillis
    val previewExpiryMillis = remember(validManualDays, extendsActive, currentExpiresAt, nowMillis) {
        validManualDays?.let { days ->
            val base = if (extendsActive && currentExpiresAt != null) currentExpiresAt else nowMillis
            base + days.toLong() * 86_400_000L
        }
    }

    fun attemptVerify() {
        if (onVerifyMasterPassword(masterPassword)) {
            errorText = null
            verifiedMasterPassword = masterPassword
        } else {
            errorText = "Contraseña maestra incorrecta. Solo el dueño de la aplicación puede renovar la licencia."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isUnlocked) Icons.Rounded.VerifiedUser else Icons.Rounded.LockReset,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(text = if (isUnlocked) "Seleccionar nueva licencia" else "Renovar licencia")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Exclusivo del dueño de la aplicación. Se requiere la contraseña maestra de activación (no la clave del administrador).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    OutlinedTextField(
                        value = masterPassword,
                        onValueChange = {
                            masterPassword = it
                            errorText = null
                        },
                        label = { Text("Contraseña maestra de activación") },
                        singleLine = true,
                        isError = errorText != null,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { attemptVerify() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_renew_master_password_input")
                    )

                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Text(
                        text = "Elige un plan predefinido, la licencia Pro o añade días manualmente sin borrar ningún dato.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !useManualDays,
                            onClick = {
                                useManualDays = false
                                manualDaysError = null
                            },
                            label = { Text("Predefinido") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("settings_renew_mode_preset")
                        )
                        FilterChip(
                            selected = useManualDays,
                            onClick = {
                                useManualDays = true
                                manualDaysError = null
                            },
                            label = { Text("Añadir días manualmente") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("settings_renew_mode_manual")
                        )
                    }

                    if (!useManualDays) {
                        LicensePlanSelector(
                            selectedPlan = selectedPlan,
                            onSelectPlan = { selectedPlan = it },
                            title = "Nuevo período de licencia",
                            subtitle = "Puedes elegir un tiempo predefinido o activar Licencia Pro."
                        )
                    } else {
                        OutlinedTextField(
                            value = manualDaysInput,
                            onValueChange = { raw ->
                                manualDaysInput = raw.filter { it.isDigit() }.take(5)
                                manualDaysError = null
                            },
                            label = { Text("Cantidad de días (1 - 36500)") },
                            placeholder = { Text("Ej: 45") },
                            singleLine = true,
                            isError = manualDaysError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_renew_manual_days_input")
                        )

                        if (manualDaysError != null) {
                            Text(
                                text = manualDaysError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (previewExpiryMillis != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (extendsActive) {
                                            "Se sumarán $validManualDays día(s) a la vigencia actual."
                                        } else {
                                            "La licencia quedará activa por $validManualDays día(s) desde ahora."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Nuevo vencimiento: ${com.example.data.LicenseFormatter.formatDateTime(previewExpiryMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (extendsActive) {
                                    "Los días que añadas se sumarán a tu fecha de vencimiento actual."
                                } else {
                                    "Los días comenzarán a contar desde este momento."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isUnlocked) {
                Button(
                    onClick = { attemptVerify() },
                    modifier = Modifier.testTag("settings_renew_verify_button")
                ) {
                    Text("Validar")
                }
            } else {
                Button(
                    onClick = {
                        val key = verifiedMasterPassword.orEmpty()
                        if (useManualDays) {
                            val days = validManualDays
                            if (days == null) {
                                manualDaysError = "Introduce un número de días entre 1 y 36500."
                                return@Button
                            }
                            if (onRenewCustomDaysWithMasterPassword(key, days)) {
                                onDismiss()
                            } else {
                                verifiedMasterPassword = null
                                errorText = "Contraseña maestra incorrecta."
                            }
                        } else {
                            if (onRenewWithMasterPassword(key, selectedPlan)) {
                                onDismiss()
                            } else {
                                verifiedMasterPassword = null
                                errorText = "Contraseña maestra incorrecta."
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_confirm_renew_license_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (useManualDays) "Añadir días" else "Renovar")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("settings_renew_cancel_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}
