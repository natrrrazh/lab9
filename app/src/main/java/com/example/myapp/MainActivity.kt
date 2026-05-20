// BẮT BUỘC: Đổi dòng này thành package thực tế trong Android Studio của em
package com.example.myapp

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Cấu hình bộ giải mã ảnh định dạng văn bản Base64 cho thư viện Coil toàn app
        val imageLoader = coil.ImageLoader.Builder(this)
            .components {
                add(coil.decode.BitmapFactoryDecoder.Factory())
            }
            .build()
        coil.Coil.setImageLoader(imageLoader)

        setContent {
            MaterialTheme {
                MainNavigation()
            }
        }
    }
}

@Composable
fun MainNavigation() {
    val authViewModel: AuthViewModel = viewModel()
    var currentScreen by remember { mutableStateOf("login") }
    val context = LocalContext.current

    val errMsg = authViewModel.errorMessage.value
    LaunchedEffect(errMsg) {
        errMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            authViewModel.errorMessage.value = null
        }
    }

    when (currentScreen) {
        "login" -> LoginScreen(
            viewModel = authViewModel,
            onNavigateToRegister = { currentScreen = "register" },
            onLoginSuccess = { role ->
                currentScreen = if (role == "admin") "admin_home" else "user_home"
            }
        )
        "register" -> RegisterScreen(
            viewModel = authViewModel,
            onRegisterSuccess = { currentScreen = "login" }
        )
        "user_home" -> UserHomeScreen(
            authViewModel = authViewModel,
            onNavigateToLogin = { currentScreen = "login" }
        )
        "admin_home" -> AdminHomeScreen(
            authViewModel = authViewModel,
            onNavigateToLogin = { currentScreen = "login" }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserHomeScreen(authViewModel: AuthViewModel, onNavigateToLogin: () -> Unit) {
    // CHỈNH SỬA CHUẨN: Dùng delegated property "by" để quan sát thay đổi dữ liệu thời gian thực
    val userData by authViewModel.currentUserData
    val context = LocalContext.current
    var isEditingName by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        authViewModel.fetchCurrentUser()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { authViewModel.uploadLocalImageAsBase64(context, it) {} }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trang cá nhân", color = Color.White) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary),
                actions = {
                    TextButton(onClick = { authViewModel.logout(onNavigateToLogin) }) {
                        Text("Thoát 🚪", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Box(contentAlignment = Alignment.BottomEnd) {
                if (userData?.profileImageUrl?.isNotEmpty() == true) {
                    // Ép Coil làm tươi giao diện bỏ qua kẹt bộ nhớ Cache cũ
                    AsyncImage(
                        model = coil.request.ImageRequest.Builder(LocalContext.current)
                            .data(userData!!.profileImageUrl)
                            .crossfade(true)
                            .memoryCachePolicy(coil.request.CachePolicy.DISABLED)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier.size(130.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                } else {
                    Surface(modifier = Modifier.size(130.dp), shape = CircleShape, color = Color.LightGray) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(userData?.name?.take(1) ?: "?", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                IconButton(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    modifier = Modifier.size(35.dp),
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text("+", color = Color.White, fontSize = 20.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))

            Card(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(modifier = Modifier.padding(8.dp)) {
                    InfoRow(label = "Họ và tên", value = userData?.name ?: "Đang tải...")
                    HorizontalDivider()
                    InfoRow(label = "Email", value = userData?.email ?: "Đang tải...")
                    HorizontalDivider()
                    InfoRow(label = "Quyền hạn", value = userData?.role?.uppercase() ?: "Đang tải...")
                    HorizontalDivider()
                    InfoRow(label = "Mã số (UID)", value = (userData?.uid?.take(10) ?: "") + "...")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!isEditingName) {
                Button(onClick = { isEditingName = true; inputName = userData?.name ?: "" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Chỉnh sửa họ tên")
                }
            } else {
                OutlinedTextField(value = inputName, onValueChange = { inputName = it }, label = { Text("Tên mới") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Button(onClick = { authViewModel.updateName(inputName) { isEditingName = false } }) { Text("Lưu") }
                    Spacer(modifier = Modifier.width(10.dp))
                    TextButton(onClick = { isEditingName = false }) { Text("Hủy") }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { authViewModel.logout(onNavigateToLogin) }, modifier = Modifier.weight(1f)) {
                    Text("Đăng xuất")
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(onClick = { authViewModel.deleteUser(onNavigateToLogin) }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red), modifier = Modifier.weight(1f)) {
                    Text("Xóa tài khoản", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, fontWeight = FontWeight.Bold, color = Color.Gray)
        Text(text = value, fontWeight = FontWeight.Normal)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHomeScreen(authViewModel: AuthViewModel, onNavigateToLogin: () -> Unit) {
    val usersList = authViewModel.allUsersList.value
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        authViewModel.listenAllUsersRealtime()
    }

    val filteredUsers = usersList.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
                it.email.contains(searchQuery, ignoreCase = true)
    }

    val totalCount = usersList.size
    val adminCount = usersList.count { it.role == "admin" } + 1
    val userCount = usersList.count { it.role == "user" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hệ Thống Quản Lý (Admin)", color = Color.White) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF311B92)),
                actions = {
                    TextButton(onClick = { authViewModel.logout(onNavigateToLogin) }) {
                        Text("Thoát 🚪", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE7F6))) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Tổng số", fontSize = 11.sp, color = Color.DarkGray)
                        Text("$totalCount", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Admin", fontSize = 11.sp, color = Color.DarkGray)
                        Text("$adminCount", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                    }
                }
                Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("User", fontSize = 11.sp, color = Color.DarkGray)
                        Text("$userCount", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Tìm kiếm theo tên hoặc email... 🔍") },
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            )

            Text(
                text = "Danh sách thành viên tìm thấy (${filteredUsers.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredUsers) { user ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(3.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (user.profileImageUrl.isNotEmpty()) {
                                    AsyncImage(
                                        model = coil.request.ImageRequest.Builder(LocalContext.current)
                                            .data(user.profileImageUrl)
                                            .crossfade(true)
                                            .memoryCachePolicy(coil.request.CachePolicy.DISABLED)
                                            .build(),
                                        contentDescription = null,
                                        modifier = Modifier.size(50.dp).clip(CircleShape)
                                    )
                                } else {
                                    Surface(modifier = Modifier.size(50.dp), shape = CircleShape, color = Color.LightGray) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(user.name.take(1).uppercase(), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(text = user.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(text = user.email, color = Color.Gray, fontSize = 14.sp)
                                    Text(
                                        text = "Quyền: ${user.role.uppercase()}",
                                        color = if (user.role == "admin") Color.Red else Color(0xFF00C853),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = {
                                        val newRole = if (user.role == "admin") "user" else "admin"
                                        authViewModel.updateUserRoleByAdmin(user, newRole)
                                    }
                                ) {
                                    Text(if (user.role == "admin") "Hạ quyền User" else "Nâng lên Admin")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { authViewModel.deleteUserByAdmin(user.uid) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                                ) {
                                    Text("Xóa ❌", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LoginScreen(viewModel: AuthViewModel, onNavigateToRegister: () -> Unit, onLoginSuccess: (String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ĐĂNG NHẬP", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") })
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Mật khẩu") })
        Spacer(modifier = Modifier.height(16.dp))
        if (viewModel.isLoading.value) {
            CircularProgressIndicator()
        } else {
            Button(onClick = { viewModel.login(email.trim(), password.trim(), onLoginSuccess) }) { Text("Đăng nhập") }
            TextButton(onClick = onNavigateToRegister) { Text("Chưa có tài khoản? Đăng ký") }
        }
    }
}

@Composable
fun RegisterScreen(viewModel: AuthViewModel, onRegisterSuccess: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ĐĂNG KÝ", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Họ tên") })
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") })
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Mật khẩu") })
        Spacer(modifier = Modifier.height(16.dp))
        if (viewModel.isLoading.value) {
            CircularProgressIndicator()
        } else {
            Button(onClick = { viewModel.register(email.trim(), password.trim(), name.trim(), onRegisterSuccess) }) { Text("Tạo tài khoản") }
        }
    }
}