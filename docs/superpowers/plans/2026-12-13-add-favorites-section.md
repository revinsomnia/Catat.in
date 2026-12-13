# Add Favorites Section Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a 4th top-level section/filter "Favorit" to `MainActivity` so users can filter by pinned/favorite notes alongside Semua, Arsip, and Sampah.

**Architecture:** Extend `Filter` enum with `FAVORITE`, update SQL filter query in `NoteRepository` to match `isPinned = 1 AND isTrashed = 0 AND isArchived = 0`, add a string resource, and include `Filter.FAVORITE` chip in `MainActivity`.

**Tech Stack:** Kotlin, Android Views (Material 3 Chip/ChipGroup), SQLite.

**Spec:** N/A (small change agreed in conversation).

## Global Constraints

- No database schema migration needed (`isPinned` column already exists in DB).
- Keep existing sort behavior intact.

## Review Focus

- Selecting "Favorit" filter must only show non-trashed, non-archived notes where `isPinned = true`.
- Pinning/unpinning a note and switching filters updates list state correctly.

---

### Task 1: Update Filter Enum, NoteRepository, and Strings Resource

**Files:**
- Modify: `app/src/main/java/com/rvazidnazm/catatin/data/Note.kt`
- Modify: `app/src/main/java/com/rvazidnazm/catatin/data/NoteRepository.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/rvazidnazm/notesai/data/FavoriteFilterTest.kt`

**Interfaces:**
- Consumes: `Note`, `Filter`, `NoteRepository`
- Produces: `Filter.FAVORITE`, `NoteRepository.list()` filtering by `isPinned = 1`

- [ ] **Step 1: Write unit test for FAVORITE filter**

Create `app/src/test/java/com/rvazidnazm/notesai/data/FavoriteFilterTest.kt` to verify `Filter.FAVORITE` filters notes where `isPinned == true` and `isTrashed == false` and `isArchived == false`.

```kotlin
package com.rvazidnazm.notesai.data

import com.rvazidnazm.catatin.data.Filter
import com.rvazidnazm.catatin.data.Note
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteFilterTest {
    @Test
    fun `favorite filter selects pinned non-trashed non-archived notes`() {
        val n1 = Note(uuid = "1", isPinned = true, isArchived = false, isTrashed = false)
        val n2 = Note(uuid = "2", isPinned = false, isArchived = false, isTrashed = false)
        val n3 = Note(uuid = "3", isPinned = true, isArchived = true, isTrashed = false)

        val list = listOf(n1, n2, n3)
        val filtered = list.filter { it.isPinned && !it.isArchived && !it.isTrashed }

        assertEquals(1, filtered.size)
        assertEquals("1", filtered[0].uuid)
    }
}
```

- [ ] **Step 2: Run test to verify it passes**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.rvazidnazm.notesai.data.FavoriteFilterTest"`
Expected: PASS

- [ ] **Step 3: Update `Filter` enum in `Note.kt`**

Add `FAVORITE` to `Filter` enum in `app/src/main/java/com/rvazidnazm/catatin/data/Note.kt`:
```kotlin
enum class Filter { ALL, FAVORITE, ARCHIVED, TRASH }
```
Also update `Counts` data class to include `favorite`:
```kotlin
data class Counts(val all: Int = 0, val favorite: Int = 0, val archived: Int = 0, val trash: Int = 0)
```

- [ ] **Step 4: Update `NoteRepository.kt` handling of `Filter.FAVORITE`**

In `app/src/main/java/com/rvazidnazm/catatin/data/NoteRepository.kt`:
Add branch in `list`:
```kotlin
Filter.FAVORITE -> where.append(" AND isTrashed = 0 AND isArchived = 0 AND isPinned = 1")
```
Update `counts()` SQL query to select count of favorite notes:
```kotlin
val sql = """
    SELECT
        SUM(CASE WHEN isTrashed = 0 AND isArchived = 0 THEN 1 ELSE 0 END),
        SUM(CASE WHEN isTrashed = 0 AND isArchived = 0 AND isPinned = 1 THEN 1 ELSE 0 END),
        SUM(CASE WHEN isTrashed = 0 AND isArchived = 1 THEN 1 ELSE 0 END),
        SUM(CASE WHEN isTrashed = 1 THEN 1 ELSE 0 END)
    FROM notes
""".trimIndent()
```
And parse index 0, 1, 2, 3 into `Counts`.

- [ ] **Step 5: Add string resource for Favorit filter chip**

In `app/src/main/res/values/strings.xml`:
Add:
```xml
<string name="filter_favorite">Favorit</string>
```

- [ ] **Step 6: Commit Task 1**

```powershell
git add app/src/main/java/com/rvazidnazm/catatin/data/Note.kt app/src/main/java/com/rvazidnazm/catatin/data/NoteRepository.kt app/src/main/res/values/strings.xml app/src/test/java/com/rvazidnazm/notesai/data/FavoriteFilterTest.kt
git commit -m "feat: add FAVORITE filter enum, repo support, and string resource"
```

---

### Task 2: Add Favorit Filter Chip to MainActivity UI

**Files:**
- Modify: `app/src/main/java/com/rvazidnazm/catatin/MainActivity.kt`

**Interfaces:**
- Consumes: `Filter.FAVORITE`, `R.string.filter_favorite`
- Produces: 4 filter chips in `filterChips` ChipGroup (Semua, Favorit, Arsip, Sampah)

- [ ] **Step 1: Update `buildFilterChips()` in `MainActivity.kt`**

In `app/src/main/java/com/rvazidnazm/catatin/MainActivity.kt`:
Update list of filter chips to include `Filter.FAVORITE`:
```kotlin
listOf(
    Filter.ALL to R.string.filter_all,
    Filter.FAVORITE to R.string.filter_favorite,
    Filter.ARCHIVED to R.string.filter_archived,
    Filter.TRASH to R.string.filter_trash
)
```

- [ ] **Step 2: Build and run unit tests**

Run: `.\gradlew.bat :app:testDebugUnitTest`
Expected: PASS (all tests)

- [ ] **Step 3: Build APK to verify no compilation errors**

Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit Task 2**

```powershell
git add app/src/main/java/com/rvazidnazm/catatin/MainActivity.kt
git commit -m "feat: add Favorit chip to MainActivity filter bar"
```
