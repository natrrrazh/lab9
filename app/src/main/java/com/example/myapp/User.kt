package com.example.myapp

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "user",
    val profileImageUrl: String = "" // Trường này sẽ lưu chuỗi dữ liệu ảnh mã hóa Base64
)