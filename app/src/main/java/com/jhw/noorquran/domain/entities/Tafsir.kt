package com.jhw.noorquran.domain.entities

import kotlinx.serialization.Serializable

@Serializable
data class TafsirEdition(
    val key: String,
    val name: String,
    val language: String, // english | arabic
    val author: String = "",
)

@Serializable
data class TafsirEditionList(val tafasir: List<TafsirEdition>)

@Serializable
data class TafsirAyah(val tafsir: Tafsir)

@Serializable
data class Tafsir(
    val key: String,
    val name: String,
    val language: String,
    val text: String,
)

/** The API's four editions. A fixed list, so the tafsir screen opens without a call of its own. */
object TafsirEditions {
    val ALL: List<TafsirEdition> = listOf(
        TafsirEdition("ibn_kathir", "Ibn Kathir (Abridged)", "english"),
        TafsirEdition("maarif", "Ma'arif al-Qur'an", "english"),
        TafsirEdition("muyassar", "Tafsir Muyassar", "arabic"),
        TafsirEdition("ibn_kathir_ar", "Tafsir Ibn Kathir", "arabic"),
    )
}
