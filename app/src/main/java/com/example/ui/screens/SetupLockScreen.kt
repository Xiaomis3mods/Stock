package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.BusinessSettings
import com.example.data.LicensePlan
import com.example.data.MarketCatalog
import com.example.ui.components.LicensePlanSelector
import com.example.ui.theme.MercaditoTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupLockScreen(
    onVerifyPassword: (String) -> Boolean,
    onCompleteSetup: (
        settings: BusinessSettings,
        adminUsername: String,
        adminDisplayName: String,
        adminPassword: String,
        onError: (String) -> Unit
    ) -> Unit
) {
    val ext = MercaditoTokens.colors
    var unlocked by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ext.heroStart, ext.heroEnd, MaterialTheme.colorScheme.primary)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.cardBorder),
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            AnimatedContent(
                targetState = unlocked,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "setup_lock_step"
            ) { isUnlocked ->
                if (!isUnlocked) {
                    var password by remember { mutableStateOf("") }
                    var showPassword by remember { mutableStateOf(false) }
                    var errorText by remember { mutableStateOf<String?>(null) }

                    fun attemptUnlock() {
                        if (onVerifyPassword(password)) {
                            errorText = null
                            unlocked = true
                        } else {
                            errorText = "Contraseña incorrecta. Verifica e intenta nuevamente."
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Bloqueo de administrador",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Activación de administrador",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Esta pantalla solo aparece en el primer inicio. Ingresa la contraseña única de administrador para configurar el negocio.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorText = null
                            },
                            label = { Text("Contraseña de administrador") },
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
                            keyboardActions = KeyboardActions(onDone = { attemptUnlock() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_password_input")
                        )

                        if (errorText != null) {
                            Text(
                                text = errorText!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }

                        Button(
                            onClick = { attemptUnlock() },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("unlock_admin_button")
                        ) {
                            Text("Desbloquear configuración", style = MaterialTheme.typography.titleSmall)
                        }

                        Text(
                            text = "Validación 100% local · Sin conexión requerida",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                } else {
                    var businessName by remember { mutableStateOf("") }
                    var businessType by remember { mutableStateOf(MarketCatalog.businessTypes.first()) }
                    var customType by remember { mutableStateOf("") }
                    var ownerName by remember { mutableStateOf("") }
                    var phone by remember { mutableStateOf("") }
                    var address by remember { mutableStateOf("") }
                    var currency by remember { mutableStateOf("CUP") }
                    var adminUsername by remember { mutableStateOf("admin") }
                    var adminPassword by remember { mutableStateOf("") }
                    var adminPasswordConfirm by remember { mutableStateOf("") }
                    var showAdminPass by remember { mutableStateOf(false) }
                    var selectedLicensePlan by remember { mutableStateOf(LicensePlan.PRO) }
                    var formError by remember { mutableStateOf<String?>(null) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Configura tu negocio",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Estos datos se guardarán localmente en este equipo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                        }

                        OutlinedTextField(
                            value = businessName,
                            onValueChange = {
                                businessName = it
                                formError = null
                            },
                            label = { Text("Nombre del negocio *") },
                            placeholder = { Text("Ej. Mercado Central, Cafetería Sol...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_business_name_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Tipo de negocio",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MarketCatalog.businessTypes.forEach { type ->
                                    FilterChip(
                                        selected = businessType == type,
                                        onClick = { businessType = type },
                                        label = { Text(type) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }
                            if (businessType == "Otro") {
                                OutlinedTextField(
                                    value = customType,
                                    onValueChange = { customType = it },
                                    label = { Text("Especifica el tipo de negocio") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("Responsable / Propietario (opcional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Teléfono") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("Ubicación") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Moneda principal",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MarketCatalog.currencies.forEach { code ->
                                    FilterChip(
                                        selected = currency == code,
                                        onClick = { currency = code },
                                        label = { Text(if (code == "CUP") "CUP · Peso cubano" else "USD · Dólar") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = ext.cardBorder)

                        // Admin account creation section
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Perfil de administrador",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tendrá acceso total a inventario, ajustes y dependientes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                        }

                        OutlinedTextField(
                            value = adminUsername,
                            onValueChange = {
                                adminUsername = it
                                formError = null
                            },
                            label = { Text("Usuario administrador *") },
                            placeholder = { Text("Ej. admin o carlos") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_admin_username_input")
                        )

                        OutlinedTextField(
                            value = adminPassword,
                            onValueChange = {
                                adminPassword = it
                                formError = null
                            },
                            label = { Text("Contraseña administrador * (mín. 4)") },
                            singleLine = true,
                            visualTransformation = if (showAdminPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showAdminPass = !showAdminPass }) {
                                    Icon(
                                        imageVector = if (showAdminPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showAdminPass) "Ocultar" else "Mostrar"
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_admin_password_input")
                        )

                        OutlinedTextField(
                            value = adminPasswordConfirm,
                            onValueChange = {
                                adminPasswordConfirm = it
                                formError = null
                            },
                            label = { Text("Confirmar contraseña *") },
                            singleLine = true,
                            visualTransformation = if (showAdminPass) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_admin_confirm_input")
                        )

                        HorizontalDivider(color = ext.cardBorder)

                        LicensePlanSelector(
                            selectedPlan = selectedLicensePlan,
                            onSelectPlan = { selectedLicensePlan = it }
                        )

                        if (formError != null) {
                            Text(
                                text = formError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val cleanName = businessName.trim()
                                val cleanUser = adminUsername.trim()
                                val finalType = if (businessType == "Otro" && customType.isNotBlank()) {
                                    customType.trim()
                                } else {
                                    businessType
                                }
                                when {
                                    cleanName.isBlank() -> formError = "Escribe el nombre de tu negocio para continuar."
                                    cleanUser.length < 3 || cleanUser.contains(' ') ->
                                        formError = "El usuario debe tener al menos 3 caracteres y sin espacios."
                                    adminPassword.length < 4 ->
                                        formError = "La contraseña del administrador debe tener al menos 4 caracteres."
                                    adminPassword != adminPasswordConfirm ->
                                        formError = "Las contraseñas no coinciden."
                                    else -> {
                                        val now = System.currentTimeMillis()
                                        onCompleteSetup(
                                            BusinessSettings(
                                                businessName = cleanName,
                                                businessType = finalType,
                                                ownerName = ownerName,
                                                phone = phone,
                                                address = address,
                                                currencySymbol = currency,
                                                isInitialSetupDone = true,
                                                licensePlan = selectedLicensePlan,
                                                licenseActivatedAt = now,
                                                licenseExpiresAt = selectedLicensePlan.computeExpiresAt(now),
                                                licenseLastSeenAt = now,
                                                businessUpdatedAt = now
                                            ),
                                            cleanUser,
                                            ownerName.trim().ifBlank { cleanUser },
                                            adminPassword
                                        ) { err -> formError = err }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("finish_setup_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Crear perfil y entrar", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}
