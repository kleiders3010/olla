package com.jurisgames.olla.desktop

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.jurisgames.olla.core.KtNode
import com.jurisgames.olla.core.NodeOptions
import com.jurisgames.olla.core.Platform
import com.jurisgames.olla.core.RecipeDraft
import com.jurisgames.olla.ui.OllaApp
import com.jurisgames.olla.ui.aisleOf
import com.jurisgames.olla.ui.recipeHtml
import com.jurisgames.olla.ui.shopHtml
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

/**
 * The cold review's leftovers (research/ux-review-2026-11-29/olla.md): cook mode brings the next step up after a tick
 * (U-O12), the shopping list is grouped by aisle (U-O17), a recipe and the list can be printed (U-O21), and the days
 * already gone this week wait behind one button (U-O22).
 */
class DesktopReviewLeftoversTest {
    @get:Rule
    val rule = createComposeRule()
    private val nodes = mutableListOf<KtNode>()

    @After
    fun stop() = nodes.forEach { runCatching { it.close() } }

    private fun node(): KtNode {
        val home = Files.createTempDirectory("kt-left").toFile()
        val options = NodeOptions(Platform.DESKTOP, listOf("ws://127.0.0.1:9"), false, false, "127.0.0.1:0", "", "")
        return KtNode.open(File(home, "identity").path, File(home, "data").path, System.getProperty("kt.worker"), options).also { nodes += it }
    }

    private fun waitTag(tag: String) = rule.waitUntil(5_000) { rule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    private fun has(tag: String) = rule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun linesFindTheirAisle() {
        // the way it's sold wins: canned tomatoes are on the pantry shelf, frozen peas in the freezer
        val cases = mapOf("2 tomates" to "Fruit and vegetables", "2 latas de tomate" to "Pantry", "1 kg de pollo" to "Meat and fish",
            "200 g panceta" to "Meat and fish", "1 pan lactal" to "Bread", "leche" to "Dairy and eggs", "6 huevos" to "Dairy and eggs",
            "frozen peas" to "Frozen", "2 cups flour" to "Pantry", "pilas AA" to "Everything else", "1 Cebolla" to "Fruit and vegetables",
            "té verde" to "Pantry", "tomato" to "Fruit and vegetables")
        for ((line, want) in cases) check(aisleOf(line) == want) { "$line -> ${aisleOf(line)}, wanted $want" }
    }

    @Test
    fun printedPagesAreScaledAndGrouped() {
        val n = node()
        val l = n.createList(null, "Ours")
        val id = n.setRecipe(l.id, null, RecipeDraft("Soup", 2, 30, "2 huevos\n1 cup <rice>", "Boil.\nServe.", emptyList(), "", "Hot."))
        val r = n.recipe(l.id, id)!!
        val page = recipeHtml(r, 1)
        check("1 huevo" in page && "1/2 cup &lt;rice&gt;" in page && "<ol><li>Boil.</li><li>Serve.</li></ol>" in page && "Hot." in page) { page }
        n.addToList(l.id, listOf("2 tomates", "leche", "pilas"))
        val shop = shopHtml(l.name, n.shopping(l.id))
        val order = listOf("Fruit and vegetables", "Dairy and eggs", "Everything else").map { shop.indexOf(it) }
        check(order.all { it > 0 } && order == order.sorted()) { "aisles in walking order: $order in $shop" }
    }

    @Test
    fun theListMenuPrintsAndTheShopIsGrouped() {
        val n = node()
        val l = n.createList(null, "Ours")
        File(n.dataDir(), "ui-last-list").writeText(l.id)
        n.addToList(l.id, listOf("2 tomates", "1 kg de pollo", "pilas"))
        var printed: Pair<String, String>? = null
        rule.setContent { OllaApp(n, onPrint = { name, html -> printed = name to html }) }
        waitTag("tab-shop")
        rule.onNodeWithTag("tab-shop").performClick()
        waitTag("aisle-Meat and fish")
        check(has("aisle-Fruit and vegetables") && has("aisle-Everything else")) { "three aisle headings" }
        rule.onNodeWithTag("listMenu").performClick()
        waitTag("printShop")
        rule.onNodeWithTag("printShop").performClick()
        rule.waitUntil(5_000) { printed != null }
        check(printed!!.first == "Ours" && "pollo" in printed!!.second) { "printed ${printed?.first}" } // pinned: the list's name and lines made above
    }

    @Test
    fun cookModeBringsTheNextStepUp() {
        val n = node()
        val l = n.createList(null, "Ours")
        File(n.dataDir(), "ui-last-list").writeText(l.id)
        // a long recipe: without the scroll, step 12 sits far below a desktop test window
        val steps = (1..24).joinToString("\n") { "Step $it: stir the pot slowly and keep watching it so nothing sticks to the bottom of the pan." }
        n.setRecipe(l.id, null, RecipeDraft("Long", 2, 0, (1..12).joinToString("\n") { "$it cups water" }, steps, emptyList(), "", ""))
        rule.setContent { OllaApp(n) }
        waitTag("recipe-Long")
        rule.onNodeWithTag("recipe-Long").performClick()
        waitTag("cook")
        rule.onNodeWithTag("cook").performClick()
        waitTag("stepNow")
        rule.onNodeWithTag("step-0", useUnmergedTree = true).performScrollTo().performClick() // the first tick: scrolled to by hand, past 12 ingredients
        repeat(12) {
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(1_000)
            rule.onNodeWithTag("stepNow").assertIsDisplayed()
            rule.onAllNodes(hasTestTag("stepNow")).fetchSemanticsNodes() // still one current step
            val cur = rule.onAllNodes(hasTestTag("stepNow")).fetchSemanticsNodes().single()
            check(cur.boundsInRoot.top >= 0f) { "the current step is above the window: ${cur.boundsInRoot}" }
            rule.onNodeWithTag("stepNow").performClick()
        }
        rule.waitForIdle()
        rule.onNodeWithTag("stepNow").assertIsDisplayed()
    }

    @Test
    fun aBatchSaysWhatItMakes() {
        val n = node()
        val l = n.createList(null, "Ours")
        File(n.dataDir(), "ui-last-list").writeText(l.id)
        n.setRecipe(l.id, null, RecipeDraft("Cookies", 24, 0, "2 cups flour", "Bake.", emptyList(), "", "", "cookies"))
        // a page's "Makes 24 cookies" and a paste's line both bring the noun
        check(com.jurisgames.olla.core.recipeFromText("Cookies\nMakes 24 cookies\nIngredients\n2 cups flour").makes == "cookies") // pinned: the noun after a yield number is what it makes
        check(com.jurisgames.olla.core.yieldText(1, "cookies") == "1 cookie") // pinned: the noun agrees with one
        rule.setContent { OllaApp(n) }
        waitTag("recipe-Cookies")
        rule.onNodeWithTag("recipe-Cookies").performClick()
        waitTag("servesWant")
        rule.onNodeWithTag("servesWant", useUnmergedTree = true).assertTextEquals("24 cookies")
        repeat(12) { rule.onNodeWithTag("servesLess").performClick() }
        rule.onNodeWithTag("servesWant", useUnmergedTree = true).assertTextEquals("12 cookies")
        val r = n.recipes(l.id).single()
        check(com.jurisgames.olla.ui.factsLine(r) == "Makes 24 cookies") { com.jurisgames.olla.ui.factsLine(r) } // pinned: a batch reads "Makes N noun"
        check("Makes 12 cookies" in recipeHtml(r, 12) && "1 cup flour" in recipeHtml(r, 12)) { recipeHtml(r, 12) }
    }

    @Test
    fun pastDaysWaitBehindOneButton() {
        val n = node()
        val l = n.createList(null, "Ours")
        File(n.dataDir(), "ui-last-list").writeText(l.id)
        rule.setContent { OllaApp(n) }
        waitTag("tab-week")
        rule.onNodeWithTag("tab-week").performClick()
        waitTag("week")
        val start = LocalDate.parse(com.jurisgames.olla.core.weekStart(LocalDate.now().toString()))
        val gone = (0 until 7).map { start.plusDays(it.toLong()) }.filter { it < LocalDate.now() }
        if (gone.isEmpty()) {
            check(!has("pastDays")) { "no button on the first day of the week" }
            return
        }
        check(has("pastDays") && !has("day-${gone.first()}") && has("day-${LocalDate.now()}")) { "past days hidden, today shown" }
        rule.onNodeWithTag("pastDays").performClick()
        waitTag("day-${gone.first()}")
    }

    @Test
    fun sharingCanBeStoppedUntilSomeoneJoins() {
        // U-O8: while nobody has joined, Stop sharing puts the kitchen back on this device alone, recipes kept
        val n = node()
        val l = n.createList(null, "Ours")
        n.setRecipe(l.id, null, RecipeDraft("Soup", 2, 30, "2 huevos", "Boil.", emptyList(), "", ""))
        val shared = n.shareList(l.id)
        check(n.groups().find { it.id == shared.groupId }?.personal == false) { "shared first" }
        File(n.dataDir(), "ui-last-list").writeText(shared.id)
        rule.setContent { OllaApp(n) }
        waitTag("stopShare")
        check(has("waitingJoin")) { "the waiting line shows" }
        rule.onNodeWithTag("stopShare").performClick()
        rule.waitUntil(5_000) { !has("waitingJoin") }
        val now = n.lists().single { it.name == "Ours" }
        check(n.groups().find { it.id == now.groupId }?.personal == true) { "back in the personal group" }
        check(n.recipes(now.id).map { it.name } == listOf("Soup")) { "recipes kept: ${n.recipes(now.id)}" }
    }
}
