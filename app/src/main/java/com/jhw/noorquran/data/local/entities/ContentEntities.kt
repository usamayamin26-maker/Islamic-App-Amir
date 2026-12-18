package com.jhw.noorquran.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "duas", indices = [Index("category")])
data class DuaEntity(
    @PrimaryKey val id: Int,
    val category: String,
    val title: String,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val source: String,
    val repeat: Int,
    val reference: String?,
    val authenticityNote: String?,
    val sameAs: Int?,
)

@Entity(tableName = "dua_categories")
data class DuaCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val count: Int,
    val position: Int,
)

@Entity(tableName = "names_of_allah")
data class NameOfAllahEntity(
    @PrimaryKey val number: Int,
    val arabic: String,
    val transliteration: String,
    val english: String,
    val meaning: String,
)

@Entity(tableName = "hadith_collections")
data class HadithCollectionEntity(
    @PrimaryKey val key: String,
    val name: String,
    val nameArabic: String,
    val author: String,
    val total: Int,
    val position: Int,
)

/**
 * [position] is the hadith's place in its collection, counted from 0. Pages are cut by it, because the
 * numbers have gaps. Null for a hadith that was opened on its own, outside a page.
 */
@Entity(
    tableName = "hadiths",
    indices = [Index("collection", "number"), Index("collection", "position")],
)
data class HadithEntity(
    @PrimaryKey val id: String,
    val collection: String,
    val collectionName: String,
    /** "402" or "402.2", as the API writes it. */
    val number: String,
    val arabic: String,
    val english: String,
    val grade: String?,
    val position: Int?,
)
