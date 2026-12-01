package com.example.uthauth

import android.os.Bundle
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.uthauth.ui.theme.UthauthTheme
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.style.TextOverflow
import java.util.Calendar
import android.app.DatePickerDialog
import androidx.compose.foundation.horizontalScroll
import java.text.SimpleDateFormat
import java.util.Locale
import android.Manifest
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            Toast.makeText(
                this,
                if (granted) "Đã bật thông báo 🔔"
                else "Bạn chưa cấp quyền thông báo",
                Toast.LENGTH_SHORT
            ).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            UthauthTheme {
                val prefs = remember {
                    getSharedPreferences("app_settings", MODE_PRIVATE)
                }

                var showPermissionDialog by remember {
                    mutableStateOf(
                        Build.VERSION.SDK_INT >= 33 &&
                                !prefs.getBoolean("notification_asked", false) &&
                                checkSelfPermission(
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                    )
                }
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        AppNav()
                    }
                }

                if (showPermissionDialog) {
                    NotificationPermissionDialog(
                        onAllow = {
                            prefs.edit()
                                .putBoolean("notification_asked", true)
                                .apply()

                            showPermissionDialog = false

                            if (Build.VERSION.SDK_INT >= 33) {
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            }
                        },
                        onSkip = {
                            prefs.edit()
                                .putBoolean("notification_asked", true)
                                .apply()

                            showPermissionDialog = false
                        }
                    )
                }
            }
        }
    }
}


@Composable
fun NotificationPermissionDialog(
    onAllow: () -> Unit,
    onSkip: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onSkip,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,

        icon = {
            Text(
                text = "🔔",
                fontSize = 52.sp
            )
        },

        title = {
            Text(
                text = "Bật thông báo",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },

        text = {
            Text(
                text = "Cho phép UTH SmartTasks gửi thông báo để nhắc nhở công việc đúng giờ nhé!",
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                color = Color.Gray
            )
        },

        confirmButton = {
            Button(
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF3355FF)
                )
            ) {
                Text("Cho phép")
            }
        },

        dismissButton = {
            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Để sau")
            }
        }
    )
}


@Composable
fun AppNav() {
    val nav = rememberNavController()
    val vm: AuthViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTask by remember{
        mutableStateOf<Task?>(null)
    }
    val tasks = remember {mutableStateListOf<Task> ()}
    DisposableEffect(Unit) {
        val stop = TaskRepo.listen { list ->
            tasks.clear()
            tasks.addAll(list)
        }

        onDispose { stop() }
    }
    val start = if (vm.currentUser() != null) "home" else "login"

    NavHost(navController = nav, startDestination = start) {
        composable("login") {
            LoginScreen(vm) {
                nav.navigate("home") { popUpTo("login") { inclusive = true } }
            }
        }
        composable("home") {
            val user = vm.currentUser()

            HomeScreen(
                name = user?.displayName ?: "",
                onProfile = {
                    nav.navigate("profile")
                },
                onTaskClick = { task ->
                    selectedTask = task
                    nav.navigate("task_detail")
                }
            )
        }
        composable("profile") {
            val user = vm.currentUser()
            ProfileScreen(
                name = user?.displayName ?: "",
                email = user?.email ?: "",
                tasks = tasks,
                onBack = { nav.popBackStack() },
                onLogout = {
                    scope.launch {
                        vm.signOut()
                        try {
                            CredentialManager.create(context)
                                .clearCredentialState(ClearCredentialStateRequest())
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                        nav.navigate("login") { popUpTo("home") { inclusive = true } }
                    }
                }
            )
        }
        composable ("task_detail") {
            selectedTask?.let{ task ->
                TaskDetailScreen(
                    task = task,
                    onBack = {
                        nav.popBackStack()
                    }
                )
            }
        }
    }



//    Button(
//        onClick = {
//            val calendar = java.util.Calendar.getInstance().apply {
//                add(java.util.Calendar.MINUTE, 2)
//            }
//
//            val date = java.text.SimpleDateFormat(
//                "dd/MM/yyyy",
//                java.util.Locale.getDefault()
//            ).format(calendar.time)
//
//            val time = java.text.SimpleDateFormat(
//                "HH:mm",
//                java.util.Locale.getDefault()
//            ).format(calendar.time)
//
//            TaskAlarmScheduler.schedule(
//                context = context,
//                taskId = "test-reminder",
//                title = "Thông báo thử từ UTH SmartTasks",
//                date = date,
//                time = time
//            )
//        }
//    ) {
//        Text("🔔 Thử thông báo")
//    }

}


//màn đăng ký gg
@Composable
fun LoginScreen(vm: AuthViewModel, onLoggedIn: () -> Unit) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val webClientId = stringResource(R.string.default_web_client_id)

    LaunchedEffect(state) {
        if (state is AuthUiState.Success) {
            Toast.makeText(context, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
            onLoggedIn()
        }
    }

    fun signIn() {
        //Toast.makeText(context, "Đã bấm nút", Toast.LENGTH_SHORT).show()
        scope.launch {
            try {
                val option = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val result = CredentialManager.create(context).getCredential(context, request)
                val token = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                vm.signInWithIdToken(token)
            } catch (e: Exception) {
                vm.onError(e.message ?: "Đăng nhập lỗi")
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp)
            .navigationBarsPadding()
            .statusBarsPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Spacer(modifier = Modifier.height(90.dp))
        val logoBlue = Color(0xFF3355FF)

        Box(
            modifier = Modifier
                .size(88.dp)
                .background(logoBlue, RoundedCornerShape(19.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(58.dp)) {
                val w = size.width
                val stroke = w * 0.082f

                val y1 = size.height * 0.34f
                val y2 = size.height * 0.68f

                val cx = w * 0.20f
                val r = w * 0.16f

                drawCircle(
                    color = Color.White,
                    radius = r,
                    center = Offset(cx, y1)
                )

                val tick = Path().apply {
                    moveTo(cx - r * 0.45f, y1)
                    lineTo(cx - r * 0.1f, y1 + r * 0.4f)
                    lineTo(cx + r * 0.5f, y1 - r * 0.35f)
                }
                drawPath(
                    path = tick,
                    color = logoBlue,
                    style = Stroke(
                        width = w * 0.055f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.50f, y1),
                    end = Offset(w * 0.92f, y1),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )

                drawCircle(
                    color = Color.White,
                    radius = w * 0.109f,
                    center = Offset(cx, y2),
                    style = Stroke(width = stroke)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.50f, y2),
                    end = Offset(w * 0.92f, y2),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(Modifier.height(25.dp))

        Text("Chào mừng đến với UTH Todo", fontSize = 32.sp, fontWeight = FontWeight.Bold,
             lineHeight = 40.sp)

        //Spacer(Modifier.height(14.dp))

        Text("Đăng nhập để lưu công việc và đồng bộ trên mọi thiết bị của bạn",
            fontSize = 14.sp,
            textAlign = TextAlign.Left)

        Spacer(Modifier.height(100.dp))

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {

            Button(
                onClick = { signIn() },
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.Gray),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFFFFF),
                    contentColor = Color.Black
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color.White, CircleShape)
                            .border(1.dp, Color.Black, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("G", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Tiếp tục với Google", fontSize = 15.sp, fontWeight = FontWeight.Bold)

                }
            }
            Spacer(Modifier.height(8.dp))


            Text("hoặc")
            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = { })
            {
                Text("Dùng thử không cần tài khoản", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
            if (state is AuthUiState.Error) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFCDD2)),
                    modifier = Modifier.fillMaxWidth()
                ) { Text((state as AuthUiState.Error).message, Modifier.padding(16.dp)) }
            }
        }
    }
}
data class Task(
    val title: String = "",
    val tag: String = "",
    val time: String = "",
    val date: String = "",
    val done: Boolean = false,
    val id: String = "",
    val completedAt: Long = 0L,
    val note: String = "",
    val reminderEnabled: Boolean = true,
    val priority: String = "Vừa"
)
@Composable
fun HomeTab(
    name: String,
    tasks: MutableList<Task>,
    onProfile: () -> Unit,
    onSeeAll: () -> Unit,
    onTaskClick: (Task) -> Unit
){
    val blue = Color(0xFF3355FF)
    val doneCount = tasks.count { it.done }
    val percent = if (tasks.isEmpty()) 0 else doneCount * 100 / tasks.size
    val message = when {
        percent >= 100 -> "Xong hết rồi, giỏi quá!"
        percent >= 50 -> "Đã hơn nửa chặng rồi, cố lên!"
        else -> "Bắt đầu thôi nào!"
    }
    var greeting by remember { mutableStateOf(AppConfig.greeting()) }
    LaunchedEffect(Unit) {
        AppConfig.fetch { greeting = AppConfig.greeting() }
    }
    val context = LocalContext.current
    val categories = listOf(
        Triple("🎓", "Học tập", 0),
        Triple("🏠", "Cuộc sống", 0),
        Triple("💼", "Làm việc", 0),
        Triple("💪", "Sức khỏe", 0),
        Triple("🎮", "Giải trí", 0),
        Triple("📌", "Khác", 0)
    )


    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 110.dp)
        ) {
            // Hàng đầu: avatar + lời chào
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color(0xFFDCE4FF), CircleShape)
                        .clickable { onProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = blue)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Hôm nay", fontSize = 12.sp, color = Color.Gray)
                    Text("$greeting $name!", fontSize = 20.sp, fontWeight = FontWeight.Bold)                }
            }
            Spacer(Modifier.height(20.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = blue),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tiến độ hôm nay", color = Color.White.copy(alpha = 0.8f))
                        Text(
                            "$doneCount/${tasks.size} việc",
                            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold
                        )
                        Text(message, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier.size(64.dp),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            strokeWidth = 6.dp
                        )
                        Text("$percent%", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))


            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                categories.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (emoji, category, _) ->
                            val count = tasks.count {
                                it.tag == category && !it.done
                            }

                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(125.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    Color(0xFFE0E0E0)
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 22.sp
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    Text(
                                        text = category,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(Modifier.height(6.dp))

                                    Text(
                                        text = "$count việc còn lại",
                                        fontSize = 11.sp,
                                        color = Color.Gray,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Việc hôm nay", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Xem tất cả", color = blue, fontSize = 13.sp, modifier = Modifier.clickable { onSeeAll() })
            }
            Spacer(Modifier.height(8.dp))

            for (task in tasks) {
                Box(
                    modifier = Modifier.clickable {
                        onTaskClick(task)
                    }
                ) {
                    TaskItem(task) {
                        TaskRepo.toggle(context, task)
                    }
                }
            }
            if (tasks.isEmpty()) {
                Text("Chưa có việc nào, bấm + để thêm", color = Color.Gray)
            }
        }

       // HomeBottomBar(Modifier.align(Alignment.BottomCenter))
    }
}
@Composable
fun HomeScreen(
    name: String,
    onProfile: () -> Unit,
    onTaskClick: (Task) -> Unit) {
    val tasks = remember { mutableStateListOf<Task>() }
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val taskVm: TaskViewModel = viewModel()
    DisposableEffect(Unit) {
        val stop = TaskRepo.listen { list ->
            tasks.clear()
            tasks.addAll(list)
        }
        onDispose { stop() }
    }

    Box(Modifier.fillMaxSize()) {
        when (tab) {
            0 -> HomeTab(
                name = name,
                tasks = tasks,
                onProfile = onProfile,
                onSeeAll = { tab = 1 },
                onTaskClick = onTaskClick
            )            1 -> ListTab(
                tasks = tasks,
                onTaskClick = onTaskClick)
            2 -> NotifTab()
            3 -> SettingsTab(onProfile)
        }
        HomeBottomBar(
            selected = tab,
            onSelect = { tab = it },
            onAdd = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }


    if (showAdd) {
        AddTaskDialog(
            vm = taskVm,
            onDismiss = {
                showAdd = false
                taskVm.resetForm()
            },
            onSaved = {
                showAdd = false
                taskVm.resetForm()

                Toast.makeText(
                    context,
                    "Đã thêm công việc!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

}

@Composable
fun ListTab(
    tasks: MutableList<Task>,
    onTaskClick: (Task) -> Unit
) {
    var filter by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember {
        mutableStateOf("Tất cả")
    }
    val context = LocalContext.current
    val options = listOf("Tất cả", "Chưa xong", "Đã xong")
    val categories = listOf("Tất cả",
        "Học tập",
        "Cuộc sống",
        "Làm việc",
        "Sức khỏe",
        "Giải trí",
        "Khác")

    val shown = tasks.filter { task ->
        val matchStatus = when (filter) {
            1 -> !task.done
            2 -> task.done
            else -> true
        }

        val matchSearch = task.title.contains(
            search,
            ignoreCase = true
        ) || task.tag.contains(
            search,
            ignoreCase = true
        ) || task.time.contains(
            search,
            ignoreCase = true
        )

        val matchCategory =
            selectedCategory == "Tất cả" ||
                    task.tag == selectedCategory

        matchStatus && matchSearch && matchCategory
    }

    val pendingTasks = shown.filter { !it.done }
    val completedTasks = shown.filter { it.done }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 24.dp,
                bottom = 110.dp
            )
    ) {
        Text(
            text = "Danh sách công việc",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Tìm công việc...") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(16.dp))


        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { category ->
                Chip(
                    category,
                    selectedCategory == category
                ) {
                    selectedCategory = category
                }
            }
        }


        Spacer(Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { index, label ->
                Chip(label, filter == index) {
                    filter = index
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Nhóm CẦN LÀM
        if (filter != 2) {
            Text(
                text = "CẦN LÀM (${pendingTasks.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray
            )

            Spacer(Modifier.height(12.dp))

            if (pendingTasks.isEmpty()) {
                Text(
                    text = "Không có công việc cần làm",
                    color = Color.Gray
                )
            } else {
                pendingTasks.forEach { task ->
                    Box(
                        modifier = Modifier.clickable {
                            onTaskClick(task)
                        }
                    ) {
                        TaskItem(task) {
                            TaskRepo.toggle(context, task)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Nhóm ĐÃ XONG
        if (filter != 1) {
            Text(
                text = "ĐÃ XONG (${completedTasks.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray
            )

            Spacer(Modifier.height(12.dp))

            if (completedTasks.isEmpty()) {
                Text(
                    text = "Chưa có công việc hoàn thành",
                    color = Color.Gray
                )
            } else {
                completedTasks.forEach { task ->
                    Box(
                        modifier = Modifier.clickable {
                            onTaskClick(task)
                        }
                    ) {
                        TaskItem(task) {
                            TaskRepo.toggle(context, task)
                        }
                    }
                }
            }
        }
    }
}







@Composable
fun NotifTab(
    vm: NotificationViewModel = viewModel()
) {
    val blue = Color(0xFF3455FF)
    val background = Color(0xFFF7F7FC)

    var selectedFilter by remember {
        mutableIntStateOf(0)
    }

    var now by remember {
        mutableStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val formatter = remember {
        SimpleDateFormat(
            "dd/MM/yyyy HH:mm",
            Locale.getDefault()
        ).apply {
            isLenient = false
        }
    }

    fun getDueTime(task: Task): Long? {
        return try {
            formatter.parse(
                "${task.date} ${task.time}"
            )?.time
        } catch (e: Exception) {
            null
        }
    }

    val upcomingTasks = vm.tasks.filter { task ->
        val due = getDueTime(task)

        !task.done &&
                task.reminderEnabled &&
                due != null &&
                due <= now + 86_400_000L
    }.sortedByDescending {
        getDueTime(it) ?: 0L
    }

    val filteredTasks = upcomingTasks.filter { task ->
        val overdue = (getDueTime(task) ?: 0L) < now

        when (selectedFilter) {
            1 -> overdue
            2 -> !overdue
            else -> true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 30.dp,
                bottom = 100.dp
            )
    ) {
        // Thương hiệu và tiêu đề
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "UTH",
                        color = blue,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(
                        "SmartTasks",
                        fontSize = 14.sp,
                        color = Color(0xFF626778),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    "Thông báo",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF171923)
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "Cập nhật nhắc việc và trạng thái công việc",
                    fontSize = 12.sp,
                    color = Color(0xFF777C8C),
                    lineHeight = 18.sp
                )
            }

            NotificationBellArt(
                modifier = Modifier.size(88.dp),
                bellColor = Color(0xFFFFC857)
            )
        }

        Spacer(Modifier.height(24.dp))

        // Bộ lọc thông báo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Tất cả",
                "Quá hạn",
                "Sắp tới"
            ).forEachIndexed { index, label ->

                val selected = selectedFilter == index

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (selected) blue
                            else Color.White
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) blue
                            else Color(0xFFE1E3ED),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable {
                            selectedFilter = index
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (selected) Color.White
                        else Color(0xFF555B70)
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (filteredTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                NotificationEmptyView()
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                filteredTasks.forEach { task ->

                    val overdue =
                        (getDueTime(task) ?: 0L) < now

                    NotificationTaskCard(
                        task = task,
                        overdue = overdue
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}


@Composable
fun NotificationTaskCard(
    task: Task,
    overdue: Boolean
) {
    val accent = if (overdue)
        Color(0xFFE64B55)
    else
        Color(0xFF3455FF)

    val softColor = if (overdue)
        Color(0xFFFFE5E9)
    else
        Color(0xFFE5EAFF)

    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(
                1.dp,
                accent.copy(alpha = 0.18f),
                shape
            )
            .heightIn(min = 94.dp)
    ) {
        // Đường màu bên trái
        Box(
            modifier = Modifier
                .matchParentSize()
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(
                        softColor,
                        RoundedCornerShape(15.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (overdue)
                        Icons.Default.Warning
                    else
                        Icons.Default.Notifications,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(27.dp)
                )
            }

            Spacer(Modifier.width(13.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = task.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF171923)
                )

                Spacer(Modifier.height(5.dp))

                Box(
                    modifier = Modifier
                        .background(
                            softColor,
                            RoundedCornerShape(20.dp)
                        )
                        .padding(
                            horizontal = 10.dp,
                            vertical = 3.dp
                        )
                ) {
                    Text(
                        text = if (overdue)
                            "Đã quá hạn"
                        else
                            "Sắp đến hạn",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(7.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = Color(0xFF85899B),
                        modifier = Modifier.size(14.dp)
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(
                        "${task.date} · ${task.time}",
                        fontSize = 11.sp,
                        color = Color(0xFF777C8C)
                    )
                }
            }
        }
    }
}


@Composable
fun NotificationBellArt(
    modifier: Modifier = Modifier,
    bellColor: Color = Color(0xFF3455FF)
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize(0.88f)
                .background(
                    Color(0xFFE5EAFF),
                    RoundedCornerShape(
                        topStart = 45.dp,
                        topEnd = 65.dp,
                        bottomStart = 65.dp,
                        bottomEnd = 35.dp
                    )
                )
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .size(12.dp)
                .background(
                    Color(0xFFD2DCFF),
                    CircleShape
                )
        )

        Icon(
            imageVector = Icons.Default.Notifications,
            contentDescription = null,
            tint = bellColor,
            modifier = Modifier.fillMaxSize(0.62f)
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(9.dp)
                .background(
                    Color(0xFF8198FF),
                    CircleShape
                )
        )
    }
}



@Composable
fun NotificationEmptyView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NotificationBellArt(
            modifier = Modifier.size(190.dp),
            bellColor = Color(0xFF5479FF)
        )

        Spacer(Modifier.height(26.dp))

        Text(
            text = "Chưa có thông báo nào",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF171923),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Khi có việc sắp đến hạn, quá hạn hoặc lời nhắc, bạn sẽ thấy chúng ở đây.",
            fontSize = 14.sp,
            color = Color(0xFF777C8C),
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
    }
}




@Composable
fun SettingsTab(onProfile: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var remindersEnabled by remember {
        mutableStateOf(NotificationSettings.isEnabled(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                remindersEnabled =
                    NotificationSettings.isEnabled(context)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            "Cài đặt",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))

        // Thông tin cá nhân
        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onProfile() }
        ) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Thông tin cá nhân",
                    Modifier.weight(1f)
                )

                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.LightGray
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "🔔 Nhắc nhở công việc",
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        "Nhận thông báo khi đến giờ làm việc",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }

                Switch(
                    checked = remindersEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            NotificationSettings.setEnabled(
                                context, true
                            )

                            if (!NotificationManagerCompat
                                    .from(context)
                                    .areNotificationsEnabled()
                            ) {
                                NotificationSettings
                                    .openSystemSettings(context)
                            }
                        } else {
                            NotificationSettings.setEnabled(
                                context, false
                            )
                        }

                        remindersEnabled =
                            NotificationSettings.isEnabled(context)
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                throw RuntimeException("Test Crashlytics")
            }
        ) {
            Text("Test crash")
        }
    }
}





@Composable
fun AddTaskDialog(
    vm: TaskViewModel,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val blue = Color(0xFF3355FF)

    var showTimePicker by remember {
        mutableStateOf(false)
    }

    val categories = listOf(
        "Học tập", "Cuộc sống", "Làm việc",
        "Sức khỏe", "Giải trí", "Khác"
    )

    Dialog(
        onDismissRequest = {
            if (!vm.isSaving) onDismiss()
        }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !vm.isSaving
                    ) {
                        Text("Hủy", color = blue)
                    }

                    Text(
                        "Việc mới",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.width(48.dp))
                }

                Spacer(Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement =
                        Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = vm.title,
                        onValueChange = vm::updateTitle,
                        placeholder = {
                            Text("Tên công việc")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = vm.note,
                        onValueChange = vm::updateNote,
                        placeholder = {
                            Text("Ghi chú (không bắt buộc)")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Nhóm công việc",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )

                    categories.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { category ->
                                val selected = vm.tag == category

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .border(
                                            1.dp,
                                            if (selected) blue
                                            else Color(0xFFE0E0E0),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .background(
                                            if (selected)
                                                Color(0xFFE8EDFF)
                                            else Color.White,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            vm.updateTag(category)
                                        },
                                    contentAlignment =
                                        Alignment.Center
                                ) {
                                    Text(
                                        category,
                                        fontSize = 11.sp,
                                        color = if (selected)
                                            blue else Color.DarkGray,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        "Thời gian thực hiện",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )

                    // Ngày và giờ chung một hàng

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                Color(0xFFE0E0E0),
                                RoundedCornerShape(12.dp)
                            )
                            .height(52.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Đồng hồ bên trái
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { showTimePicker = true }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(text = "🕒", fontSize = 18.sp)

                            if (vm.timeSelected) {
                                Spacer(Modifier.width(6.dp))
                                Text(vm.time, fontSize = 13.sp)
                            }
                        }

                        VerticalDivider(
                            modifier = Modifier.height(28.dp),
                            color = Color(0xFFE0E0E0)
                        )

                        // Lịch bên phải
                        Row(
                            modifier = Modifier
                                .weight(1.3f)
                                .fillMaxHeight()
                                .clickable {
                                    val calendar = Calendar.getInstance()

                                    DatePickerDialog(
                                        context,
                                        { _, year, month, day ->
                                            vm.updateDate(
                                                "%02d/%02d/%04d".format(
                                                    day, month + 1, year
                                                )
                                            )
                                        },
                                        calendar.get(Calendar.YEAR),
                                        calendar.get(Calendar.MONTH),
                                        calendar.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "📅",
                                fontSize = 16.sp
                            )

                            Spacer(Modifier.width(6.dp))

                            Text(
                                vm.date,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }


                    // Nhắc việc
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "🔔 Nhắc tôi",
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Thông báo khi đến giờ",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }

                        Switch(
                            checked = vm.reminderEnabled,
                            onCheckedChange =
                                vm::updateReminder
                        )
                    }

                    Text(
                        "Mức ưu tiên",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Thấp", "Vừa", "Cao")
                            .forEach { priority ->
                                val selected =
                                    vm.priority == priority

                                OutlinedButton(
                                    onClick = {
                                        vm.updatePriority(priority)
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding =
                                        PaddingValues(
                                            horizontal = 4.dp
                                        ),
                                    colors =
                                        ButtonDefaults.outlinedButtonColors(
                                            containerColor =
                                                if (selected)
                                                    Color(0xFFE8EDFF)
                                                else Color.White,
                                            contentColor =
                                                if (selected)
                                                    blue
                                                else Color.DarkGray
                                        ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) blue
                                        else Color(0xFFE0E0E0)
                                    )
                                ) {
                                    Text(
                                        priority,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                    }

                    vm.errorMessage?.let { message ->
                        Text(
                            message,
                            color = Color.Red,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Nút lưu cố định bên dưới
                Button(
                    onClick = {
                        vm.addTask(context, onSaved)
                    },
                    enabled =
                        vm.title.isNotBlank() && !vm.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = blue
                    )
                ) {
                    Text(
                        if (vm.isSaving)
                            "Đang lưu..."
                        else "Lưu công việc"
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        TimeWheelPicker(
            initialTime = vm.time,
            onDismiss = {
                showTimePicker = false
            },
            onConfirm = {
                vm.updateTime(it)
                vm.markTimeSelected()
                showTimePicker = false
            }
        )
    }
}


@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) Color(0xFF3355FF) else Color(0xFFEEEEEE), RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 13.sp, color = if (selected) Color.White else Color.Black)
    }
}
@Composable
fun TaskItem(task: Task, onToggle: () -> Unit) {
    val blue = Color(0xFF3355FF)
    val isStudy = task.tag == "Học tập"
    val chipBg = if (isStudy) Color(0xFFE3E9FF) else Color(0xFFFFE8D1)
    val chipText = if (isStudy) blue else Color(0xFFE65100)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Ô tick hình tròn
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(if (task.done) blue else Color.White, CircleShape)
                    .border(1.5.dp, if (task.done) blue else Color(0xFFBDBDBD), CircleShape)
                    .clickable { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                if (task.done) {
                    Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    color = if (task.done) Color.Gray else Color.Black
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .background(chipBg, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(task.tag, fontSize = 11.sp, color = chipText, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(task.time, fontSize = 12.sp, color = Color.Gray)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.LightGray)
        }
    }
}

@Composable
fun HomeBottomBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BarItem(Icons.Default.Home, "Trang chủ", selected == 0) { onSelect(0) }
                BarItem(Icons.AutoMirrored.Filled.List, "Danh sách", selected == 1) { onSelect(1) }
                Spacer(Modifier.width(56.dp))
                BarItem(Icons.Default.Notifications, "Thông báo", selected == 2) { onSelect(2) }
                BarItem(Icons.Default.Settings, "Cài đặt", selected == 3) { onSelect(3) }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            containerColor = Color(0xFF3355FF),
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.padding(bottom = 32.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Thêm việc")
        }
    }
}

@Composable
fun BarItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Color(0xFF3355FF) else Color.Gray
    Column(
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = color)
        Text(label, fontSize = 11.sp, color = color)
    }
}


@Composable
fun ProfileScreen(
    name: String,
    email: String,
    tasks: List<Task>,
    onBack: () -> Unit,
    onLogout: () -> Unit) {
    val blue = Color(0xFF3355FF)
    val red =  Color(0xFFE53935)

    val words = name.trim().split(" ").filter {it.isNotEmpty()}
    val initials = when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1)
        else -> words.first().take(1) + words.last().take(1)
    }.uppercase()

    val totalTasks = tasks.size
    val completedTasks = tasks.count {it.done}

    val completionRate = if( totalTasks == 0){
        0
    }else{
        completedTasks * 100 / totalTasks
    }
    val days = listOf("T2","T3","T4","T5","T6","T7","CN")
    val values = listOf(3,5,2,4,6,1,2)
    val maxValue = values.max()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth()){
            Text(
                "Cá nhân",
                color = blue,
                modifier = Modifier.align (Alignment.CenterStart).clickable{onBack()}
            )
            Text(
                "Hồ sơ",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier.size(88.dp).background(Color(0xFFDCE4FF), CircleShape),
            contentAlignment = Alignment.Center){
            Text(initials, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = blue)
        }
        Spacer(Modifier.height(12.dp))
        Text(name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(email, fontSize = 13.sp, color = Color.Gray)
        Spacer(Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                Modifier.weight(1f),
                "$completedTasks",
                "Hoàn thành")
            StatCard(
                Modifier.weight(1f),
                "$totalTasks",
                "Tổng việc")
            StatCard(
                Modifier.weight(1f),
                "$completionRate%",
                "Tỉ lệ")
        }
        Spacer(Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ){
            Column(Modifier.padding(16.dp)) {
                Text("Tuần này", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().height(130.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ){
                    for ((i,day) in days.withIndex()){
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .width(20.dp)
                                    .height((90 * values[i] / maxValue).dp)
                                    .background(blue, RoundedCornerShape(6.dp))
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(day, fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, red),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = red,
                contentColor = Color.White)
        ) {
            Text("Đăng xuất", fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
fun StatCard(modifier: Modifier, value: String, label: String){
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 12.sp, color = Color.Gray)
        }
    }
}

@Composable
fun TimeWheelPicker(
    initialTime: String = " ",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parts = initialTime.split(":")

    var hour by remember(initialTime) {
        mutableIntStateOf(
            (parts.getOrNull(0)?.toIntOrNull() ?: 8)
                .coerceIn(0, 23)
        )
    }

    var minute by remember(initialTime) {
        mutableIntStateOf(
            (parts.getOrNull(1)?.toIntOrNull() ?: 0)
                .coerceIn(0, 59)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn thời gian") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "%02d:%02d".format(hour, minute),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF3355FF)
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    TimeWheelColumn(
                        values = (0..23).toList(),
                        selected = hour,
                        onSelect = { hour = it },
                        modifier = Modifier.weight(1f)
                    )

                    Text(":", fontSize = 28.sp)

                    TimeWheelColumn(
                        values = (0..59).toList(),
                        selected = minute,
                        onSelect = { minute = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        "%02d:%02d".format(hour, minute)
                    )
                }
            ) {
                Text("Xác nhận")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun TimeWheelColumn(
    values: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 48.dp

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = selected
    )

    val flingBehavior =
        androidx.compose.foundation.gestures.snapping
            .rememberSnapFlingBehavior(
                lazyListState = listState
            )

    LaunchedEffect(listState, values) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val center = (
                    layout.viewportStartOffset +
                            layout.viewportEndOffset
                    ) / 2

            layout.visibleItemsInfo.minByOrNull { item ->
                kotlin.math.abs(
                    item.offset + item.size / 2 - center
                )
            }?.index
        }.collect { index ->
            if (index != null) {
                values.getOrNull(index)?.let(onSelect)
            }
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        modifier = modifier.height(180.dp),
        contentPadding = PaddingValues(vertical = 66.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        itemsIndexed(values) { index, value ->
            val active = value == selected

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .background(
                        if (active) Color(0xFFE8EDFF)
                        else Color.Transparent,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        onSelect(value)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "%02d".format(value),
                    fontSize = if (active) 24.sp else 19.sp,
                    fontWeight = if (active)
                        FontWeight.Bold
                    else
                        FontWeight.Normal,
                    color = if (active)
                        Color(0xFF3355FF)
                    else
                        Color.Gray
                )
            }
        }
    }
}
