package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteChannel(
    @PrimaryKey val id: String, // format: "playlistId_streamId_type"
    val playlistId: Long,
    val streamId: String,
    val name: String,
    val type: String, // "live", "movie", "series"
    val categoryId: String,
    val streamUrl: String,
    val iconUrl: String? = null
)
