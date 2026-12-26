package com.prabath.peakriff

import com.prabath.peakriff.core.database.SearchQueryFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueryFormatterTest {

    @Test
    fun buildsSafeFtsPrefixQuery() {
        assertEquals("", SearchQueryFormatter.buildFtsPrefixQuery("   "))
        assertEquals("", SearchQueryFormatter.buildFtsPrefixQuery("*** \"\" :"))
        assertEquals("monsoon* echoes*", SearchQueryFormatter.buildFtsPrefixQuery("  monsoon, echoes! "))
        assertEquals("සඳ* පාන*", SearchQueryFormatter.buildFtsPrefixQuery("සඳ පාන"))
    }

    @Test
    fun escapesLikeWildcards() {
        assertEquals("%100\\%\\_mix%", SearchQueryFormatter.buildLikePattern("100%_mix"))
    }
}
