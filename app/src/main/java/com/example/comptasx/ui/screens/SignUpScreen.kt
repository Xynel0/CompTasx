package com.example.comptasx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comptasx.data.AuthRepository
import com.example.comptasx.model.UserProfile
import com.example.comptasx.ui.components.AppTextField
import com.example.comptasx.ui.components.AppTopBar
import com.example.comptasx.ui.components.GradientButton
import kotlinx.coroutines.launch

@Composable
fun SignUpScreen(
    authRepository: AuthRepository,
    onBack: () -> Unit,
    onSignUpSuccess: (UserProfile) -> Unit,
    onGoToLogin: () -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val canSubmit = !loading &&
        username.trim().length >= 3 &&
        password.length >= 6 &&
        confirmPassword.isNotEmpty()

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
                    "Escolha seu nome de usuário e senha para acessar suas listas e tarefas.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AppTextField(
                value = username,
                onValueChange = {
                    username = it
                    errorText = null
                },
                label = "Nome de usuário",
                placeholder = "Ex: maria.silva",
                leadingIcon = Icons.Outlined.Person,
                supportingText = "Mínimo de 3 caracteres (letras, números, ., _ ou -)"
            )
            AppTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorText = null
                },
                label = "Senha",
                placeholder = "Mínimo de 6 caracteres",
                leadingIcon = Icons.Outlined.Lock,
                isPassword = true
            )
            AppTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    errorText = null
                },
                label = "Confirmar senha",
                placeholder = "Repita a senha",
                leadingIcon = Icons.Outlined.Lock,
                isPassword = true,
                errorText = errorText
            )
            GradientButton(
                text = if (loading) "Salvando..." else "Criar minha conta",
                onClick = {
                    if (password != confirmPassword) {
                        errorText = "As senhas não coincidem"
                        return@GradientButton
                    }
                    loading = true
                    errorText = null
                    scope.launch {
                        val result = authRepository.signUpWithUsernameAndPassword(username, password)
                        loading = false
                        result.onSuccess(onSignUpSuccess)
                            .onFailure { errorText = it.message ?: "Erro ao cadastrar" }
                    }
                },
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
