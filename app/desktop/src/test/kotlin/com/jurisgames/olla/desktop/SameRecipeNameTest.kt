package com.jurisgames.olla.desktop

import com.jurisgames.olla.ui.sameName
import org.junit.Test

/** APP-RULE 296 (2026-11-29): a new recipe named like one already in the kitchen is asked about before a second copy. */
class SameRecipeNameTest {
    @Test
    fun namesMatchIgnoringCaseAccentsAndSpaces() {
        check(sameName("Flan de la abuela", "  flan de la ABUELA ")) // pinned: case and outer spaces ignored
        check(sameName("Pollo al limón", "pollo al  limon")) // pinned: accents and double spaces ignored
        check(!sameName("Flan", "Flan de coco"))
        check(!sameName("", ""))
    }
}
