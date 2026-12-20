package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.CashRegisterSessionEntity
import com.example.data.UserEntity
import com.example.data.UserRole
import com.example.ui.MercaditoUiState
import com.example.ui.components.MarketCard
import com.example.ui.theme.MercaditoTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UsersScreen(
    state: MercaditoUiState,
    onCreateCashier: (username: String, displayName: String, password: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onUpdateUser: (user: UserEntity, displayName: String, newPassword: String?, isActive: Boolean, onResult: (Boolean, String) -> Unit) -> Unit,
    onDeleteUser: (UserEntity) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserEntity?>(null) }
    var userToDelete by remember { mutableStateOf<UserEntity?>(null) }

    val admins = remember(state.users) { state.users.filter { it.role == UserRole.ADMIN } }
    val cashiers = remember(state.users) { state.users.filter { it.role == UserRole.CASHIER } }
    val dtFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }

    if (showCreateDialog) {
        var displayName by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nuevo dependiente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Solo podrá entrar a la Caja para vender y hacer cierre de caja. No podrá modificar productos, precios ni ajustes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it; errorText = null },
                        label = { Text("Nombre del dependiente *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_cashier_name_input")
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; errorText = null },
                        label = { Text("Usuario para iniciar sesión *") },
                        placeholder = { Text("Ej. maria") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_cashier_username_input")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorText = null },
                        label = { Text("Contraseña * (mín. 4)") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPass) "Ocultar" else "Mostrar"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_cashier_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; errorText = null },
                        label = { Text("Confirmar contraseña *") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_cashier_confirm_input")
                    )
                    if (errorText != null) {
                        Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            displayName.trim().isBlank() -> errorText = "Escribe el nombre del dependiente."
                            username.trim().length < 3 || username.trim().contains(' ') ->
                                errorText = "El usuario debe tener al menos 3 caracteres y sin espacios."
                            password.length < 4 -> errorText = "La contraseña debe tener al menos 4 caracteres."
                            password != confirmPassword -> errorText = "Las contraseñas no coinciden."
                            else -> onCreateCashier(username.trim(), displayName.trim(), password) { ok, err ->
                                if (ok) showCreateDialog = false else errorText = err
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_create_cashier_button")
                ) {
                    Text("Crear perfil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancelar") }
            }
        )
    }

    editingUser?.let { target ->
        var displayName by remember(target.id) { mutableStateOf(target.displayName) }
        var newPassword by remember(target.id) { mutableStateOf("") }
        var isActive by remember(target.id) { mutableStateOf(target.isActive) }
        var showPass by remember(target.id) { mutableStateOf(false) }
        var errorText by remember(target.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Editar perfil (${target.username})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it; errorText = null },
                        label = { Text("Nombre visible") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it; errorText = null },
                        label = { Text("Nueva contraseña (opcional)") },
                        placeholder = { Text("Déjalo vacío para mantenerla") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPass) "Ocultar" else "Mostrar"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (target.role == UserRole.CASHIER) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Perfil activo", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Si se desactiva, no podrá iniciar sesión",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                            Switch(checked = isActive, onCheckedChange = { isActive = it })
                        }
                    }
                    if (errorText != null) {
                        Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateUser(
                            target,
                            displayName,
                            newPassword.takeIf { it.isNotBlank() },
                            isActive
                        ) { ok, err ->
                            if (ok) editingUser = null else errorText = err
                        }
                    }
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Cancelar") }
            }
        )
    }

    userToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            title = { Text("¿Eliminar dependiente?") },
            text = {
                Text("Se eliminará el perfil de \"${target.displayName}\" (${target.username}). Sus ventas pasadas se conservarán en el historial.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target)
                        userToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Perfiles y acceso",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Administra tu cuenta y crea dependientes solo para vender en Caja",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        }

        // Active session card + Logout
        state.currentUser?.let { current ->
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column {
                                Text(
                                    text = current.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Sesión activa · ${current.role.label} (${current.username})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("users_logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Salir")
                        }
                    }
                }
            }
        }

        // Current cash register status card (visible to Admin)
        item {
            val active = state.activeCashSession
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (active != null) ext.positiveContainer else ext.mermaContainer,
                border = BorderStroke(
                    1.dp,
                    if (active != null) ext.positive.copy(alpha = 0.3f) else ext.merma.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (active != null) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (active != null) ext.positive else ext.merma,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (active != null) "Caja ABIERTA actualmente" else "Caja CERRADA actualmente",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (active != null) ext.onPositiveContainer else ext.onMermaContainer
                        )
                        Text(
                            text = if (active != null) {
                                "Abierta por ${active.openedByName} (${active.openedByRole.label}) · ${dtFmt.format(Date(active.openedAt))}"
                            } else {
                                "Nadie puede cobrar ventas hasta que se pulse \"Abrir Caja\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = (if (active != null) ext.onPositiveContainer else ext.onMermaContainer).copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Add cashier button
        item {
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("add_cashier_button")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Crear perfil de dependiente", style = MaterialTheme.typography.titleSmall)
            }
        }

        // Admin accounts section
        item {
            Text(
                text = "Administradores (${admins.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        items(admins, key = { "admin_${it.id}" }) { user ->
            val userSession = state.cashRegisterSessions.firstOrNull {
                it.openedByUserId == user.id || it.closedByUserId == user.id
            }
            UserProfileCard(
                user = user,
                latestSession = userSession,
                dateTimeFormatter = dtFmt,
                canDelete = false,
                onEdit = { editingUser = user },
                onDelete = {}
            )
        }

        // Cashier accounts section
        item {
            Text(
                text = "Dependientes (${cashiers.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (cashiers.isEmpty()) {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = ext.mutedText,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Aún no hay dependientes", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Crea un perfil para que tus vendedores solo puedan entrar a Caja y cerrar su turno.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }
            }
        } else {
            items(cashiers, key = { "cashier_${it.id}" }) { user ->
                val userSession = state.cashRegisterSessions.firstOrNull {
                    it.openedByUserId == user.id || it.closedByUserId == user.id
                }
                UserProfileCard(
                    user = user,
                    latestSession = userSession,
                    dateTimeFormatter = dtFmt,
                    canDelete = true,
                    onEdit = { editingUser = user },
                    onDelete = { userToDelete = user }
                )
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun UserProfileCard(
    user: UserEntity,
    latestSession: CashRegisterSessionEntity?,
    dateTimeFormatter: SimpleDateFormat,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = MercaditoTokens.colors
    val isAdmin = user.role == UserRole.ADMIN
    MarketCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isAdmin) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.PointOfSale,
                        contentDescription = null,
                        tint = if (isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (!user.isActive) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ext.mermaContainer
                            ) {
                                Text(
                                    text = "Inactivo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.merma,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Usuario: ${user.username} · ${if (isAdmin) "Acceso total" else "Solo Caja"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    latestSession?.let { sess ->
                        val statusText = if (sess.isOpen && sess.openedByUserId == user.id) {
                            "Caja abierta desde ${dateTimeFormatter.format(Date(sess.openedAt))}"
                        } else if (sess.closedAt != null && sess.closedByUserId == user.id) {
                            "Últ. cierre: ${dateTimeFormatter.format(Date(sess.closedAt))}"
                        } else {
                            "Últ. apertura: ${dateTimeFormatter.format(Date(sess.openedAt))}"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sess.isOpen && sess.openedByUserId == user.id) ext.positive else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Editar ${user.displayName}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar ${user.displayName}",
                            tint = ext.merma
                        )
                    }
                }
            }
        }
    }
}
