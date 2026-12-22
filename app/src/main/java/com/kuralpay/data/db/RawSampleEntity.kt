package com.kuralpay.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * The raw text of a notification from an allowlisted UPI app, saved while
 * "Record raw samples" is on. Used to write and test parser rules.
 */
@Entity(
    tableName = "raw_samples",
    indices = [Index("postedAt")],
)
data class RawSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val channelId: String?,
    val category: String?,
    val title: String?,
    /** Combined, normalized text, i.e. exactly what the parser will see. */
    val text: String,
    val postedAt: Long,
)
