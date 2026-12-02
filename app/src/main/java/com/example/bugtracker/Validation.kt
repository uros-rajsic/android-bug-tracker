package com.example.bugtracker

fun validationError(title: String, description: String): String? = when {
 title.isBlank() -> "Title is required"
 title.length > 120 -> "Title must be at most 120 characters"
 description.length > 4000 -> "Description must be at most 4000 characters"
 else -> null
}
