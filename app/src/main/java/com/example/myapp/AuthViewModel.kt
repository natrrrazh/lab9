// BẮT BUỘC: Đổi dòng này thành package thực tế trong Android Studio của em
package com.example.myapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.AuthResult
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.android.gms.tasks.Task
import java.io.ByteArrayOutputStream
import java.io.InputStream

class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    var currentUserData = mutableStateOf<User?>(null)
    var userRole = mutableStateOf<String?>(null)
    var isLoading = mutableStateOf(false)
    var errorMessage = mutableStateOf<String?>(null)

    // Danh sách lưu toàn bộ người dùng từ bảng "users" để Admin quản lý
    var allUsersList = mutableStateOf<List<User>>(emptyList())

    // Lấy thông tin tài khoản đang đăng nhập từ 1 trong 2 bảng
    fun fetchCurrentUser() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("admins").document(uid).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    currentUserData.value = doc.toObject(User::class.java)
                } else {
                    db.collection("users").document(uid).get()
                        .addOnSuccessListener { userDoc ->
                            currentUserData.value = userDoc.toObject(User::class.java)
                        }
                }
            }
    }

    // Lắng nghe Realtime danh sách bảng "users" dành cho Admin
    fun listenAllUsersRealtime() {
        db.collection("users").addSnapshotListener { snapshot, error ->
            if (error != null) {
                errorMessage.value = "Lỗi tải realtime: ${error.localizedMessage}"
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val users = snapshot.toObjects(User::class.java)
                allUsersList.value = users
            }
        }
    }

    // Admin chuyển đổi quyền: Di chuyển tài khoản giữa bảng "users" và "admins"
    fun updateUserRoleByAdmin(targetUser: User, newRole: String) {
        val updatedUser = targetUser.copy(role = newRole)

        if (newRole == "admin") {
            db.collection("admins").document(targetUser.uid).set(updatedUser)
                .addOnSuccessListener {
                    db.collection("users").document(targetUser.uid).delete()
                }
        } else {
            db.collection("users").document(targetUser.uid).set(updatedUser)
                .addOnSuccessListener {
                    db.collection("admins").document(targetUser.uid).delete()
                }
        }
    }

    // Admin xóa User khỏi bảng "users"
    fun deleteUserByAdmin(targetUid: String) {
        db.collection("users").document(targetUid).delete()
    }

    fun logout(onSuccess: () -> Unit) {
        auth.signOut()
        currentUserData.value = null
        userRole.value = null
        onSuccess()
    }

    // Đăng ký tài khoản (Mặc định vào bảng "users")
    fun register(email: String, pass: String, name: String, onSuccess: () -> Unit) {
        isLoading.value = true
        auth.createUserWithEmailAndPassword(email, pass).addOnCompleteListener { task: Task<AuthResult> ->
            if (task.isSuccessful) {
                val uid = auth.currentUser?.uid ?: ""
                val newUser = User(uid = uid, name = name, email = email, role = "user")

                db.collection("users").document(uid).set(newUser)
                    .addOnSuccessListener {
                        isLoading.value = false
                        onSuccess()
                    }
                    .addOnFailureListener {
                        isLoading.value = false
                        errorMessage.value = "Không thể tạo tài khoản trên Firestore"
                    }
            } else {
                isLoading.value = false
                errorMessage.value = task.exception?.localizedMessage ?: "Đăng ký thất bại"
            }
        }
    }

    // Đăng nhập quét song song cả 2 bảng
    fun login(email: String, pass: String, onNavigate: (String) -> Unit) {
        isLoading.value = true
        auth.signInWithEmailAndPassword(email, pass).addOnCompleteListener { task: Task<AuthResult> ->
            if (task.isSuccessful) {
                val uid = auth.currentUser?.uid ?: ""

                db.collection("admins").document(uid).get()
                    .addOnSuccessListener { document ->
                        if (document.exists()) {
                            isLoading.value = false
                            val role = document.getString("role") ?: "admin"
                            userRole.value = role
                            fetchCurrentUser()
                            onNavigate(role)
                        } else {
                            db.collection("users").document(uid).get()
                                .addOnSuccessListener { userDoc ->
                                    isLoading.value = false
                                    if (userDoc.exists()) {
                                        val role = userDoc.getString("role") ?: "user"
                                        userRole.value = role
                                        fetchCurrentUser()
                                        onNavigate(role)
                                    } else {
                                        errorMessage.value = "Tài khoản không tồn tại trên hệ thống"
                                    }
                                }
                        }
                    }
                    .addOnFailureListener {
                        isLoading.value = false
                        errorMessage.value = "Lỗi kết nối cơ sở dữ liệu"
                    }
            } else {
                isLoading.value = false
                errorMessage.value = task.exception?.localizedMessage ?: "Sai email hoặc mật khẩu"
            }
        }
    }

    fun updateName(newName: String, onSuccess: () -> Unit) {
        val uid = auth.currentUser?.uid ?: return
        val currentRole = currentUserData.value?.role ?: "user"
        val collectionName = if (currentRole == "admin") "admins" else "users"

        isLoading.value = true
        db.collection(collectionName).document(uid).update("name", newName)
            .addOnSuccessListener {
                isLoading.value = false
                fetchCurrentUser()
                onSuccess()
            }
    }

    // BẢN KHẮC PHỤC CHUẨN: Đọc luồng Stream bằng AssetFileDescriptor chống trắng ảnh triệt để
    fun uploadLocalImageAsBase64(context: Context, imageUri: Uri, onSuccess: () -> Unit) {
        try {
            val fileDescriptor = context.contentResolver.openAssetFileDescriptor(imageUri, "r")
            val parcelFileDescriptor = fileDescriptor?.parcelFileDescriptor

            if (parcelFileDescriptor != null) {
                val fileInputStream = android.os.ParcelFileDescriptor.AutoCloseInputStream(parcelFileDescriptor)
                val originalBitmap = BitmapFactory.decodeStream(fileInputStream)
                fileDescriptor.close()

                if (originalBitmap != null) {
                    val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, 150, 150, true)
                    val baos = ByteArrayOutputStream()
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 40, baos)

                    val base64String = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    val uid = auth.currentUser?.uid ?: return

                    val currentRole = currentUserData.value?.role ?: "user"
                    val collectionName = if (currentRole == "admin") "admins" else "users"

                    db.collection(collectionName).document(uid).update("profileImageUrl", base64String)
                        .addOnSuccessListener {
                            fetchCurrentUser()
                            onSuccess()
                        }
                } else {
                    errorMessage.value = "Không thể giải mã dữ liệu ảnh"
                }
            } else {
                errorMessage.value = "Không thể truy cập tệp tin hình ảnh"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            errorMessage.value = "Lỗi: ${e.localizedMessage}"
        }
    }

    fun deleteUser(onSuccess: () -> Unit) {
        val user = auth.currentUser ?: return
        val currentRole = currentUserData.value?.role ?: "user"
        val collectionName = if (currentRole == "admin") "admins" else "users"

        db.collection(collectionName).document(user.uid).delete().addOnSuccessListener {
            user.delete().addOnCompleteListener { onSuccess() }
        }
    }
}