package com.jhw.noorquran.data.mapper

import com.jhw.noorquran.data.local.entities.BookmarkEntity
import com.jhw.noorquran.data.local.entities.DailyGoalEntity
import com.jhw.noorquran.data.local.entities.TasbeehEntity
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.entities.TasbeehCount
import java.time.LocalDate

fun Bookmark.toEntity() = BookmarkEntity(type, refId, title, arabic, text, savedAt)

fun BookmarkEntity.toDomain() = Bookmark(type, refId, title, arabic, text, savedAt)

fun DailyGoalEntity.toDomain() = DailyGoal(LocalDate.parse(date), target, read)

fun TasbeehEntity.toDomain() = TasbeehCount(LocalDate.parse(day), dhikr, target, count, rounds, inRound)

fun TasbeehCount.toEntity() = TasbeehEntity(day.toString(), dhikr, target, count, rounds, inRound)
