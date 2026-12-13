package com.rvazidnazm.notesai.data

import com.rvazidnazm.catatin.data.Filter
import com.rvazidnazm.catatin.data.sqlWhere
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteFilterTest {
    @Test
    fun `favorite filter only selects pinned notes outside archive and trash`() {
        assertEquals(
            "isTrashed = 0 AND isArchived = 0 AND isPinned = 1",
            Filter.FAVORITE.sqlWhere(),
        )
    }
}
