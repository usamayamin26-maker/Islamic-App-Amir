package com.jhw.noorquran.data.mapper

import com.jhw.noorquran.data.local.entities.DuaCategoryEntity
import com.jhw.noorquran.data.local.entities.DuaEntity
import com.jhw.noorquran.data.local.entities.HadithCollectionEntity
import com.jhw.noorquran.data.local.entities.HadithEntity
import com.jhw.noorquran.data.local.entities.NameOfAllahEntity
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.utils.HtmlText
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

fun Dua.toEntity() = DuaEntity(
    id = id,
    category = category,
    title = title,
    arabic = arabic,
    transliteration = transliteration,
    translation = translation,
    source = source,
    repeat = repeat,
    reference = reference,
    authenticityNote = authenticityNote,
    sameAs = (sameAs as? JsonPrimitive)?.intOrNull,
)

fun DuaEntity.toDomain() = Dua(
    id = id,
    category = category,
    title = title,
    arabic = arabic,
    transliteration = transliteration,
    translation = translation,
    source = source,
    repeat = repeat,
    reference = reference,
    authenticityNote = authenticityNote,
    sameAs = sameAs?.let(::JsonPrimitive),
)

fun DuaCategory.toEntity(position: Int) = DuaCategoryEntity(id, name, description, count, position)

fun DuaCategoryEntity.toDomain() = DuaCategory(id, name, description, count)

/**
 * Nawawi and Qudsi carry `<br>`: a line break; other HTML is cleaned. The grade stays letter for letter
 * as it came; null or "-" means none, never "Sahih".
 */
fun Hadith.withLineBreaks() = copy(
    arabic = HtmlText.clean(arabic),
    english = HtmlText.clean(english),
    grade = HtmlText.grade(grade),
)

fun Hadith.toEntity(position: Int?) = withLineBreaks().let {
    HadithEntity(it.id, it.collection, it.collectionName, it.number, it.arabic, it.english, it.grade, position)
}

fun HadithEntity.toDomain() = Hadith(id, collection, collectionName, number, arabic, english, grade)

fun HadithCollection.toEntity(position: Int) =
    HadithCollectionEntity(key, name, nameArabic, author, total, position)

fun HadithCollectionEntity.toDomain() = HadithCollection(key, name, nameArabic, author, total)

fun NameOfAllah.toEntity() = NameOfAllahEntity(number, arabic, transliteration, english, meaning)

fun NameOfAllahEntity.toDomain() = NameOfAllah(number, arabic, transliteration, english, meaning)
