package com.example.comptasx.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.comptasx.model.TaskStore
import com.example.comptasx.ui.screens.LoginScreen
import com.example.comptasx.ui.screens.NewTaskScreen
import com.example.comptasx.ui.screens.SettingsScreen
import com.example.comptasx.ui.screens.SignUpScreen
import com.example.comptasx.ui.screens.TaskDetailScreen
import com.example.comptasx.ui.screens.TaskListScreen
import com.example.comptasx.ui.theme.ThemeMode

@Composable
fun AppNavigation(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit
) {
    val nav = rememberNavController()
    val store = remember { TaskStore() }

    NavHost(navController = nav, startDestination = "login") {
        composable("login") {
            LoginScreen(
                onLogin = { nav.navigate("tasks") { popUpTo("login") { inclusive = true } } },
                onCreateAccount = { nav.navigate("signup") }
            )
        }
        composable("signup") {
            SignUpScreen(
                onBack = { nav.popBackStack() },
                onSignUp = { nav.navigate("tasks") { popUpTo("login") { inclusive = true } } },
                onGoToLogin = { nav.popBackStack() }
            )
        }
        composable("tasks") {
            TaskListScreen(
                tasks = store.tasks,
                onTaskClick = { id -> nav.navigate("detail/$id") },
                onToggle = { id -> store.toggle(id) },
                onAddTask = { nav.navigate("new") },
                onOpenSettings = { nav.navigate("settings") }
            )
        }
        composable(
            route = "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entry ->
            val id = entry.arguments?.getInt("id") ?: return@composable
            val task = store.byId(id) ?: return@composable
            TaskDetailScreen(
                task = task,
                onBack = { nav.popBackStack() },
                onToggle = { store.toggle(id) },
                onEdit = { /* TODO: tela de edição (pode reaproveitar NewTaskScreen) */ }
            )
        }
        composable("new") {
            NewTaskScreen(
                onBack = { nav.popBackStack() },
                onSave = { task -> store.add(task); nav.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(
                themeMode = themeMode,
                onThemeChange = onThemeChange,
                onBack = { nav.popBackStack() },
                onLogout = { nav.navigate("login") { popUpTo("tasks") { inclusive = true } } }
            )
        }
    }
}