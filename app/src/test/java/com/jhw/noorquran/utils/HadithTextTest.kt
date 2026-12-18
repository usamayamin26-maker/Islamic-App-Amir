package com.jhw.noorquran.utils

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Hadith
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** N7: the API's hadith as the app shows them, and finding a number in a collection with gaps. */
class HadithTextTest {

    @Test
    fun `br is a line break, other tags go, entities are written out`() {
        assertEquals("First line\nsecond line", HtmlText.clean("First line<br>second line"))
        assertEquals("a\nb\nc", HtmlText.clean("a<BR/>b<br />c"))
        assertEquals("He said: \"Fear Allah\" & be kind", HtmlText.clean("<b>He said:</b> &quot;Fear Allah&quot; &amp; be kind"))
        assertEquals("one\n\ntwo", HtmlText.clean("<p>one</p><p>two</p>"))
        assertEquals("&lt; stays as written", HtmlText.clean("&amp;lt; stays as written"))
        assertEquals("no tags", HtmlText.clean("  no tags \n"))
        assertEquals("a\n\nb", HtmlText.clean("a<br><br><br><br>b"))
        assertEquals("", HtmlText.clean("<br>"))
    }

    @Test
    fun `a grade is shown letter for letter, and none is never Sahih`() {
        assertEquals("Sahih Muquf", HtmlText.grade("Sahih Muquf"))
        assertEquals("Hasan Isnaad", HtmlText.grade(" Hasan Isnaad "))
        assertNull(HtmlText.grade(null))
        assertNull(HtmlText.grade(""))
        assertNull(HtmlText.grade("-"))
        assertNull(HtmlText.grade(" - "))
    }

    @Test
    fun `a hadith's number can have a decimal, and its id says where it belongs`() {
        val json = """{"id":"bukhari-402.2","collection":"bukhari","collection_name":"Sahih al-Bukhari",
            |"hadithnumber":402.2,"arabic":"","english":"text","grade":null}""".trimMargin()
        val hadith = SerializingHelper.getJson().decodeFromString<Hadith>(json)
        assertEquals("402.2", hadith.number)
        assertEquals("bukhari", Hadith.collectionOf(hadith.id))
        assertEquals("402.2", Hadith.numberOf(hadith.id))
        assertEquals("7", SerializingHelper.getJson().decodeFromString<Hadith>(json.replace("402.2", "7")).number)
    }

    // ---- paging ----

    /** Muslim's way: 1 to 3, then 15, a decimal, a gap at the end, and a last page of three. */
    private val numbers = (listOf(1, 2, 3) + (15..40) + (42..60)).map { it.toString() }.toMutableList().apply {
        add(indexOf("30") + 1, "30.2")
    }
    private val asked = mutableListOf<Int>()
    private suspend fun page(page: Int): ApiResult<List<String>> {
        asked += page
        val from = HadithPaging.firstPosition(page)
        return ApiResult.Success(numbers.drop(from).take(HadithPaging.PAGE_SIZE))
    }

    @Test
    fun `pages are counted by place, and the short last page is one`() {
        assertEquals(49, numbers.size)
        assertEquals(2, HadithPaging.pages(numbers.size))
        assertEquals(1, HadithPaging.pages(25))
        assertEquals(0, HadithPaging.pages(0))
        assertEquals(1, HadithPaging.pageOf(24))
        assertEquals(2, HadithPaging.pageOf(25))
        assertEquals(25, HadithPaging.firstPosition(2))
    }

    @Test
    fun `every number is found at its place, in few pages`() = runTest {
        numbers.forEachIndexed { index, number ->
            asked.clear()
            assertEquals(number, index, HadithPaging.findPosition(number, numbers.size, ::page).data)
            assertTrue("$number took ${asked.size} pages", asked.size <= 3)
        }
    }

    @Test
    fun `a gap and a number past the end are NOT_FOUND`() = runTest {
        listOf("4", "14", "41", "30.1", "61", "7580").forEach { number ->
            assertEquals(number, ApiError.NOT_FOUND, HadithPaging.findPosition(number, numbers.size, ::page).message)
        }
    }

    @Test
    fun `a page that does not come is its own error`() = runTest {
        val offline = HadithPaging.findPosition("20", numbers.size) { ApiResult.Failure(ApiError.NO_INTERNET) }
        assertEquals(ApiError.NO_INTERNET, offline.message)
    }

    @Test
    fun `what people type is read in their digits`() {
        assertEquals("7", HadithPaging.numberOf(" 7 "))
        assertEquals("7", HadithPaging.numberOf("٧"))
        assertEquals("402.2", HadithPaging.numberOf("۴۰۲٫۲"))
        assertEquals("402.2", HadithPaging.numberOf("402,2"))
        assertEquals("15", HadithPaging.numberOf("১৫"))
        assertEquals("10", HadithPaging.numberOf("10.0"))
        assertNull(HadithPaging.numberOf("0"))
        assertNull(HadithPaging.numberOf("-3"))
        assertNull(HadithPaging.numberOf("abc"))
        assertNull(HadithPaging.numberOf(""))
        assertTrue(HadithPaging.compare("402", "402.2") < 0 && HadithPaging.compare("402.2", "403") < 0)
    }
}
