package com.example.comptasx.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.comptasx.data.AuthRepository
import com.example.comptasx.data.TodoRepository
import com.example.comptasx.model.CustomCategory
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskList
import com.example.comptasx.model.UserProfile
import com.example.comptasx.security.PrivateAccess
import com.example.comptasx.security.findFragmentActivity
import com.example.comptasx.ui.screens.LoginScreen
import com.example.comptasx.ui.screens.NewTaskScreen
import com.example.comptasx.ui.screens.SettingsScreen
import com.example.comptasx.ui.screens.SignUpScreen
import com.example.comptasx.ui.screens.TaskDetailScreen
import com.example.comptasx.ui.screens.TaskListScreen
import com.example.comptasx.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit
) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val authRepository = remember { AuthRepository(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance()) }
    val todoRepository = remember { TodoRepository(FirebaseFirestore.getInstance()) }

    var currentUser by remember { mutableStateOf<UserProfile?>(null) }
    var selectedListId by rememberSaveable { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<Task?>(null) }

    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    // Id da lista privada liberada agora ("" = nenhuma). Sobrevive a girar a tela e a ir para
    // segundo plano, mas ao sair dela (ou ir para outra privada) a digital/senha é pedida de novo.
    var unlockedPrivateListId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val active = authRepository.getActiveProfile()
        if (active != null) {
            currentUser = active
            nav.navigate("tasks") { popUpTo("login") { inclusive = true } }
        }
    }

    val uid = currentUser?.uid.orEmpty()
    LaunchedEffect(uid) {
        if (uid.isNotBlank()) {
            todoRepository.seedDefaultCategoriesIfNeeded(uid)
            todoRepository.ensureDefaultPrivateListOnce(uid)
        }
    }

    val lists by remember(uid) {
        if (uid.isBlank()) flowOf(emptyList<TaskList>()) else todoRepository.observeLists(uid)
    }.collectAsState(initial = emptyList())

    val customCategories by remember(uid) {
        if (uid.isBlank()) flowOf(emptyList<CustomCategory>()) else todoRepository.observeCategories(uid)
    }.collectAsState(initial = emptyList())

    // A lista privada nunca fica selecionada sem autenticação
    LaunchedEffect(lists, selectedListId, unlockedPrivateListId) {
        val firstPublic = lists.firstOrNull { !it.privateList }
        val selected = lists.firstOrNull { it.id == selectedListId }
        when {
            lists.isEmpty() -> Unit // ainda carregando: mantém a seleção (ex.: após girar a tela)
            selected == null -> selectedListId = firstPublic?.id.orEmpty()
            selected.privateList && unlockedPrivateListId != selectedListId -> selectedListId = firstPublic?.id.orEmpty()
        }
    }

    // Saiu da lista privada (para qualquer outra): trava de novo
    LaunchedEffect(selectedListId) {
        if (unlockedPrivateListId.isNotEmpty() && unlockedPrivateListId != selectedListId) {
            unlockedPrivateListId = ""
        }
    }

    val selectedList = lists.firstOrNull { it.id == selectedListId }
    val isPrivateSelected = selectedList?.privateList == true
    val isGeneralSelected = selectedList?.title?.trim()?.equals("Geral", ignoreCase = true) == true

    val tasks by remember(uid, selectedListId, isGeneralSelected, isPrivateSelected, unlockedPrivateListId) {
        when {
            uid.isBlank() || selectedListId.isBlank() -> flowOf(emptyList<Task>())
            isPrivateSelected && unlockedPrivateListId != selectedListId -> flowOf(emptyList<Task>())
            isGeneralSelected -> todoRepository.observeAllTasks(uid)
            else -> todoRepository.observeTasks(uid, selectedListId)
        }
    }.collectAsState(initial = emptyList())

    /** Pede digital/senha do celular. Não libera nada por si só. */
    fun authenticateUser(title: String, subtitle: String, onGranted: () -> Unit) {
        val host = activity ?: return
        PrivateAccess.authenticate(
            activity = host,
            title = title,
            subtitle = subtitle,
            onSuccess = onGranted,
            onFailure = { message ->
                if (message != null) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        )
    }

    /** Abre uma lista privada: autentica e, se der certo, libera SÓ essa lista. */
    fun requestPrivateAccess(listId: String, onGranted: () -> Unit) {
        authenticateUser(
            title = "Lista privada",
            subtitle = "Confirme sua identidade para abrir esta lista"
        ) {
            unlockedPrivateListId = listId
            onGranted()
        }
    }

    fun updateListNow(listId: String, newTitle: String, isPrivate: Boolean) {
        // Ajusta a liberação ANTES de gravar: quem está vendo a lista e a torna privada continua nela
        if (isPrivate && selectedListId == listId) unlockedPrivateListId = listId
        if (!isPrivate && unlockedPrivateListId == listId) unlockedPrivateListId = ""
        scope.launch { todoRepository.updateList(uid, listId, newTitle, isPrivate) }
    }

    fun deleteListNow(listId: String) {
        scope.launch {
            if (selectedListId == listId) {
                selectedListId = lists.firstOrNull { it.id != listId && !it.privateList }?.id.orEmpty()
            }
            todoRepository.deleteList(uid, listId)
        }
    }

    NavHost(
        navController = nav,
        startDestination = "login",
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        composable("login") {
            LoginScreen(
                authRepository = authRepository,
                onLoginSuccess = { profile ->
                    currentUser = profile
                    nav.navigate("tasks") { popUpTo("login") { inclusive = true } }
                },
                onCreateAccount = { nav.navigate("signup") }
            )
        }
        composable("signup") {
            SignUpScreen(
                authRepository = authRepository,
                onBack = { nav.popBackStack() },
                onSignUpSuccess = { profile ->
                    currentUser = profile
                    nav.navigate("tasks") { popUpTo("login") { inclusive = true } }
                },
                onGoToLogin = { nav.popBackStack() }
            )
        }
        composable("tasks") {
            TaskListScreen(
                userProfile = currentUser,
                lists = lists,
                selectedListId = selectedListId,
                tasks = tasks,
                customCategories = customCategories,
                onSelectList = { id ->
                    val target = lists.firstOrNull { it.id == id }
                    if (target?.privateList == true) {
                        // Pede digital/senha sempre, a menos que já esteja nela e liberada
                        if (!(id == selectedListId && id == unlockedPrivateListId)) {
                            requestPrivateAccess(id) { selectedListId = id }
                        }
                    } else {
                        unlockedPrivateListId = ""
                        selectedListId = id
                    }
                },
                onCreateList = { title, isPrivate ->
                    if (uid.isNotBlank()) {
                        scope.launch {
                            todoRepository.createList(uid, title, isPrivate).onSuccess { created ->
                                if (created.privateList) {
                                    requestPrivateAccess(created.id) { selectedListId = created.id }
                                } else {
                                    selectedListId = created.id
                                }
                            }
                        }
                    }
                },
                onUpdateList = { listId, newTitle, isPrivate ->
                    val target = lists.firstOrNull { it.id == listId }
                    if (uid.isNotBlank() && listId.isNotBlank() && target != null) {
                        if (target.privateList) {
                            // Editar lista privada exige digital ou senha do celular
                            authenticateUser(
                                title = "Editar lista privada",
                                subtitle = "Confirme sua identidade para salvar as alterações"
                            ) { updateListNow(listId, newTitle, isPrivate) }
                        } else {
                            updateListNow(listId, newTitle, isPrivate)
                        }
                    }
                },
                onDeleteList = { listId ->
                    val target = lists.firstOrNull { it.id == listId }
                    val isGeneral = target?.title?.trim()?.equals("Geral", ignoreCase = true) == true
                    if (!isGeneral && uid.isNotBlank() && listId.isNotBlank()) {
                        if (target != null && target.privateList) {
                            // Excluir lista privada exige digital ou senha do celular, mesmo já liberada
                            authenticateUser(
                                title = "Excluir lista privada",
                                subtitle = "Confirme sua identidade para excluir \"${target.title}\""
                            ) { deleteListNow(listId) }
                        } else {
                            deleteListNow(listId)
                        }
                    }
                },
                onCreateCategory = { name ->
                    if (uid.isNotBlank()) {
                        scope.launch {
                            todoRepository.createCategory(uid, name)
                        }
                    }
                },
                onRenameCategory = { categoryId, newName ->
                    if (uid.isNotBlank() && categoryId.isNotBlank()) {
                        scope.launch {
                            todoRepository.renameCategory(uid, categoryId, newName)
                        }
                    }
                },
                onDeleteCategory = { categoryId ->
                    if (uid.isNotBlank() && categoryId.isNotBlank()) {
                        scope.launch {
                            todoRepository.deleteCategory(uid, categoryId)
                        }
                    }
                },
                onTaskClick = { taskId -> nav.navigate("detail/$taskId") },
                onToggle = { task ->
                    val targetListId = task.listId.ifBlank { selectedListId }
                    if (uid.isNotBlank() && targetListId.isNotBlank()) {
                        scope.launch { todoRepository.toggleTask(uid, targetListId, task) }
                    }
                },
                onAddTask = {
                    editingTask = null
                    nav.navigate("new")
                },
                onOpenSettings = { nav.navigate("settings") }
            )
        }
        composable(
            route = "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { entry ->
            val taskId = entry.arguments?.getString("id")
            if (taskId.isNullOrBlank()) {
                LaunchedEffect(Unit) { nav.popBackStack() }
                return@composable
            }
            val task = tasks.firstOrNull { it.id == taskId }
            if (task == null) {
                LaunchedEffect(taskId) {
                    nav.popBackStack("tasks", inclusive = false)
                }
                return@composable
            }
            TaskDetailScreen(
                task = task,
                onBack = { nav.popBackStack("tasks", inclusive = false) },
                onToggle = {
                    val targetListId = task.listId.ifBlank { selectedListId }
                    if (uid.isNotBlank() && targetListId.isNotBlank()) {
                        scope.launch { todoRepository.toggleTask(uid, targetListId, task) }
                    }
                },
                onEdit = {
                    editingTask = task
                    nav.navigate("new")
                },
                onDelete = { onFinished ->
                    val targetListId = task.listId.ifBlank { selectedListId }
                    if (uid.isBlank() || targetListId.isBlank()) {
                        onFinished()
                        return@TaskDetailScreen
                    }
                    scope.launch {
                        val res = todoRepository.deleteTask(uid, targetListId, task.id)
                        res.onSuccess {
                            nav.popBackStack("tasks", inclusive = false)
                        }.onFailure {
                            onFinished()
                        }
                    }
                }
            )
        }
        composable("new") {
            NewTaskScreen(
                lists = lists.filter { !it.privateList || it.id == unlockedPrivateListId },
                initialListId = selectedListId,
                initialTask = editingTask,
                customCategories = customCategories,
                onBack = {
                    editingTask = null
                    nav.popBackStack()
                },
                onSave = { targetListId, task ->
                    val targetIsPrivate = lists.firstOrNull { it.id == targetListId }?.privateList == true
                    if (uid.isNotBlank() && targetListId.isNotBlank() && (!targetIsPrivate || targetListId == unlockedPrivateListId)) {
                        scope.launch {
                            val result = if (task.id.isBlank()) {
                                todoRepository.addTask(uid, targetListId, task)
                            } else {
                                todoRepository.updateTask(
                                    uid = uid,
                                    listId = targetListId,
                                    task = task,
                                    previousListId = editingTask?.listId
                                )
                            }
                            result.onSuccess {
                                if (!isGeneralSelected) {
                                    selectedListId = targetListId
                                }
                                editingTask = null
                                nav.popBackStack()
                            }
                        }
                    }
                }
            )
        }
        composable("settings") {
            SettingsScreen(
                userProfile = currentUser,
                themeMode = themeMode,
                onThemeChange = onThemeChange,
                onBack = { nav.popBackStack() },
                onLogout = {
                    authRepository.logout()
                    unlockedPrivateListId = ""
                    currentUser = null
                    selectedListId = ""
                    nav.navigate("login") { popUpTo("tasks") { inclusive = true } }
                },
                onDeleteAccount = { password, onResult ->
                    scope.launch {
                        val res = authRepository.deleteAccount(uid, password)
                        res.onSuccess {
                            unlockedPrivateListId = ""
                            currentUser = null
                            selectedListId = ""
                            nav.navigate("login") { popUpTo("tasks") { inclusive = true } }
                        }
                        onResult(res.exceptionOrNull()?.message)
                    }
                }
            )
        }
    }
}