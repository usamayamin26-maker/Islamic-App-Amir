package com.jhw.noorquran.domain.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class Dua(
    val id: Int,
    val category: String,
    val title: String,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val source: String,
    val repeat: Int = 1,
    val reference: String? = null, // null in 9 duas
    @SerialName("authenticity_note") val authenticityNote: String? = null,
    @SerialName("same_as") val sameAs: JsonElement? = null, // the id of another dua
)

@Serializable
data class DuaCategory(val id: String, val name: String, val description: String = "", val count: Int = 0)

@Serializable
data class DuaList(val categories: List<DuaCategory>, val duas: List<Dua>)

@Serializable
data class Hadith(
    val id: String,
    val collection: String,
    @SerialName("collection_name") val collectionName: String,
    /**
     * As the API writes it: "402", or "402.2" for a second text under one number (Bukhari has 17). The
     * numbers have gaps too: Muslim starts 3, 4, 15, 93.
     */
    @Serializable(with = HadithNumberSerializer::class)
    @SerialName("hadithnumber") val number: String,
    val arabic: String,
    val english: String,
    val grade: String? = null, // null in nawawi and qudsi: show nothing
) {
    /** "bukhari-402.2" is Bukhari's 402.2. */
    companion object {
        fun numberOf(id: String): String = id.substringAfter('-')
        fun collectionOf(id: String): String = id.substringBefore('-')
    }
}

/** The API sends a JSON number, 402 or 402.2; it is kept as the text it is, never as an Int. */
object HadithNumberSerializer : KSerializer<String> {
    override val descriptor = PrimitiveSerialDescriptor("HadithNumber", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val json = decoder as? JsonDecoder ?: return decoder.decodeString()
        return (json.decodeJsonElement() as JsonPrimitive).content
    }

    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

@Serializable
data class HadithCollection(
    val key: String,
    val name: String,
    @SerialName("arabic_name") val nameArabic: String = "",
    val author: String = "",
    @SerialName("total_hadiths") val total: Int,
)

@Serializable
data class HadithCollectionList(val collections: List<HadithCollection>)

@Serializable
data class HadithPage(
    val collection: String,
    val page: Int,
    val limit: Int,
    val total: Int,
    @SerialName("total_pages") val totalPages: Int,
    val hadiths: List<Hadith>,
)

@Serializable
data class HadithSearchResults(val hadiths: List<Hadith>)

@Serializable
data class NameOfAllah(
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val english: String,
    val meaning: String,
)

@Serializable
data class NameOfAllahList(val names: List<NameOfAllah>)

/** `/api/asma-ul-husna/random` */
@Serializable
data class RandomNameOfAllah(val name: NameOfAllah)
