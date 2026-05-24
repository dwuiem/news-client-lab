package com.example.newsclientlab

data class Article(
    val id: Long,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    val imageUrl: String,
    val publishedAt: String
)
