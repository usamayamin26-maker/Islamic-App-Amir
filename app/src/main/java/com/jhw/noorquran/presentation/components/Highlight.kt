package com.jhw.noorquran.presentation.components

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import androidx.core.content.ContextCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.SearchText

/** [text] itself, unchanged, with the places where [query] stands on a coloured ground. */
fun Context.highlight(text: String, query: String): CharSequence {
    val result = SpannableString(text)
    SearchText.matches(text, query).forEach { range ->
        val span = BackgroundColorSpan(ContextCompat.getColor(this, R.color.match))
        result.setSpan(span, range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return result
}

/** A long text begins a little before its first match, so the match is within the lines a row has. Never for an ayah. */
fun Context.highlightSnippet(text: String, query: String): CharSequence {
    val first = SearchText.matches(text, query).firstOrNull()?.first ?: 0
    if (first < SNIPPET_FROM) return highlight(text, query)
    val start = text.indexOf(' ', first - SNIPPET_BEFORE).takeIf { it in 0 until first } ?: first
    return highlight("… " + text.substring(start).trimStart(), query)
}

private const val SNIPPET_FROM = 140
private const val SNIPPET_BEFORE = 60
