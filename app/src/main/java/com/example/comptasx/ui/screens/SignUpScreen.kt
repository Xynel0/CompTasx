package com.example.comptasx.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.comptasx.ui.components.AppTextField
import com.example.comptasx.ui.components.AppTopBar
import com.example.comptasx.ui.components.GradientButton

@Composable
fun SignUpScreen(
    onBack: () -> Unit,
    onSignUp: () -> Unit,
    onGoToLogin: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }

    val mismatch = confirm.isNotEmpty() && confirm != password
    val shortpassword = password.isNotEmpty() && password.length < 6
    val canSubmit = name.isNotBlank() && email.contains("@") && password.length >= 6 && password == confirm

    Scaffold(
        topBar = { AppTopBar(title = "Cadastro", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                Text(
                    "NOVO COMEÇO",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Column {
                Text("Criar Conta", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Comece a organizar sua rotina de forma simples e produtiva.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AppTextField(name, { name = it }, "Nome completo", "Ex: Beatriz Silva", leadingIcon = Icons.Outlined.Person)
            AppTextField(email, { email = it }, "E-mail", "beatriz@exemplo.com", leadingIcon = Icons.Outlined.Mail, keyboardType = KeyboardType.Email)
            AppTextField(
                password, { password = it }, "Senha", "Crie uma senha segura",
                leadingIcon = Icons.Outlined.Lock, isPassword = true,
                errorText = if(shortpassword) "Senha muito curta" else null,
                supportingText = "Mínimo de 6 caracteres")
            AppTextField(
                confirm, { confirm = it }, "Confirmar senha", "Repita sua senha",
                leadingIcon = Icons.Outlined.Lock, isPassword = true,
                errorText = if (mismatch) "As senhas não coincidem" else null
            )
            GradientButton( /* TODO: Adicionar o usuário ao banco de dados*/
                text = "Criar minha conta",
                onClick = onSignUp,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                enabled = canSubmit
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Já possui uma conta?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onGoToLogin) { Text("Entrar", fontWeight = FontWeight.Bold) }
            }
        }
    }
}