package com.jurisgames.olla.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jurisgames.olla.core.ListItem
import com.jurisgames.olla.core.MealItem
import com.jurisgames.olla.core.RecipeDraft
import com.jurisgames.olla.core.RecipeItem
import com.jurisgames.olla.core.ShopItem
import com.jurisgames.olla.core.accentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// ---- days ------------------------------------------------------------------------------------

fun today(): String = LocalDate.now().toString()

private fun date(d: String): LocalDate? = runCatching { LocalDate.parse(d) }.getOrNull()

/** "Nov 15" (this year) or "Nov 15, 2025". */
fun shortDate(d: String): String {
    val x = date(d) ?: return d
    val p = if (x.year == LocalDate.now().year) (if (Lang.spanish) "d MMM" else "MMM d") else (if (Lang.spanish) "d MMM yyyy" else "MMM d, yyyy")
    return shortName(DateTimeFormatter.ofPattern(p, Lang.locale).format(x))
}

/** A plan row's day: "Today", "Tomorrow", "Mon Nov 30". */
fun dayLabel(d: String): String {
    val x = date(d) ?: return d
    val now = LocalDate.now()
    return when (x) {
        now -> tr("Today")
        now.plusDays(1) -> tr("Tomorrow")
        now.minusDays(1) -> tr("Yesterday")
        else -> shortName(DateTimeFormatter.ofPattern(if (Lang.spanish) "EEEE d MMM" else "EEEE MMM d", Lang.locale).format(x)).replaceFirstChar { it.uppercase(Lang.locale) }
    }
}

/** A day is picked on a calendar (a plan may be for any day). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickDateDialog(initial: String, onPicked: (String) -> Unit, onClose: () -> Unit) {
    val start = date(initial) ?: LocalDate.now()
    val utc = java.time.ZoneOffset.UTC
    val ds = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay().toInstant(utc).toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                ds.selectedDateMillis?.let { onPicked(java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate().toString()) }
                onClose()
            }, modifier = Modifier.testTag("datePickOk")) { Text(tr("OK")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Cancel")) } },
    ) { DatePicker(ds, modifier = Modifier.testTag("datePicker")) }
}

// ---- words -----------------------------------------------------------------------------------

val MEALS = listOf("breakfast" to "Breakfast", "lunch" to "Lunch", "dinner" to "Dinner", "other" to "Other")
fun mealWord(m: String): String = tr(MEALS.find { it.first == m }?.second ?: "Other")

fun servesText(n: Long): String = if (n == 1L) tr("1 serving") else tr("{n} servings", "n" to n) // n>=2 or 0 (not shown)

fun minsText(m: Long): String = when {
    m < 60 -> tr("{n} min", "n" to m)
    m % 60 == 0L -> tr("{h} h", "h" to m / 60)
    else -> tr("{h} h {n} min", "h" to m / 60, "n" to m % 60)
}

/** "4 servings · 35 min" (what is known). */
fun factsLine(r: RecipeItem): String = listOfNotNull(r.serves.takeIf { it > 0 }?.let(::servesText), r.mins.takeIf { it > 0 }?.let(::minsText)).joinToString(" · ")

/** The engine's words about a recipe page, said in the app's words with what to do next. */
fun pageError(e: Throwable): String = when ((e as? com.jurisgames.olla.core.KtException.Failed)?.msg) {
    "not a web address" -> tr("That isn't a web address. It starts with https://")
    "no recipe found on that page" -> tr("No recipe found on that page. Copy the recipe's text there and use Paste a recipe.")
    else -> tr("Couldn't open that page. Check the address and your connection, or copy the recipe's text and use Paste a recipe.")
}

private fun blankDraft() = RecipeDraft("", 0, 0, "", "", emptyList(), "", "")
private fun RecipeItem.toDraft() = RecipeDraft(name, serves, mins, ingredients, steps, tags, source, notes)

// ---- the kitchen screen ----------------------------------------------------------------------

/** Set by the Android activity: keep the screen on while cooking. */
object CookHooks {
    @Volatile var keepScreenOn: ((Boolean) -> Unit)? = null
}

/**
 * A kitchen: title bar, three tabs (Recipes, Week, Shopping list). A recipe opens over the tabs; Back closes it.
 * [chips] goes under the title bar (phones: the other kitchens).
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun KitchenPane(
    env: Env,
    list: ListItem,
    onMenu: (() -> Unit)?,
    listMenu: ListActions,
    snackbar: SnackbarHostState,
    /** Ctrl+N on desktop: a new recipe (Recipes) or the add field (Shopping list). */
    keyAdd: androidx.compose.runtime.MutableState<String?>? = null,
    chips: (@Composable () -> Unit)? = null,
) {
    val node = env.node
    val scope = rememberCoroutineScope()
    val look = LocalLook.current
    val accent = argb(accentColor(look.themeId, list.hue, list.vivid, look.dark))
    val groups = remember(node, env.version) { node.groups() }
    val shared = groups.find { it.id == list.groupId }?.personal == false
    val people = remember(node, env.version, list.id) { if (shared) runCatching { node.people(list.id) }.getOrDefault(emptyList()) else emptyList() }
    var tab by rememberSaveable(list.id) { mutableStateOf("recipes") }
    var openId by rememberSaveable(list.id) { mutableStateOf<String?>(null) }
    var editing by remember(list.id) { mutableStateOf<Pair<String?, RecipeDraft>?>(null) }
    var cooking by rememberSaveable(list.id) { mutableStateOf(false) }
    var adding by remember { mutableStateOf<String?>(null) } // "menu" | "web" | "paste"
    var menuOpen by remember { mutableStateOf(false) }
    var reminders by remember { mutableStateOf(false) }
    val shopping = remember(node, env.version, list.id) { runCatching { node.shopping(list.id) }.getOrDefault(emptyList()) }
    keyAdd?.value?.let { k -> LaunchedEffect(k) { if (tab == "recipes") adding = "menu"; keyAdd.value = null } }
    env.backHandler?.invoke(openId != null || editing != null) { if (editing != null) editing = null else { openId = null; cooking = false } }

    fun undoable(message: String, undo: () -> Unit) {
        snackbar.currentSnackbarData?.dismiss() // the newest change is the one Undo takes back
        scope.launch {
            if (snackbar.showSnackbar(message, actionLabel = tr("Undo"), duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                runCatching(undo).onFailure { System.err.println("undo failed: ${it.message}") }
                env.changed()
            }
        }
    }
    fun say(message: String) { scope.launch { snackbar.showSnackbar(message) } }

    editing?.let { (id, d) ->
        androidx.compose.runtime.CompositionLocalProvider(LocalBack provides env.backHandler) {
            RecipeEditor(d, isNew = id == null, onCancel = { editing = null }) { saved ->
                runCatching { node.setRecipe(list.id, id, saved) }
                    .onSuccess { newId -> editing = null; openId = newId; env.changed() }
                    .onFailure { say(userError(it, tr("Couldn't save. Try again."))) }
            }
        }
        return
    }
    val open = openId?.let { id -> remember(node, env.version, list.id, id) { runCatching { node.recipe(list.id, id) }.getOrNull() } }
    if (openId != null && open == null) openId = null
    if (open != null) {
        RecipeView(env, list, open, cooking, onCook = { cooking = it }, onBack = { openId = null; cooking = false }, onEdit = { editing = open.id to open.toDraft() },
            say = ::say, onDelete = {
                openId = null
                runCatching { node.deleteRecipe(list.id, open.id, false) }
                env.changed()
                undoable(tr("Deleted {name}", "name" to open.name)) { node.deleteRecipe(list.id, open.id, true) }
            })
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onMenu != null) IconButton(onClick = onMenu, modifier = Modifier.testTag("menu")) { Icon(Ic.Menu, tr("Menu")) } else Spacer(Modifier.width(16.dp))
            Text(list.name, style = MaterialTheme.typography.headlineSmall, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("title"))
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) { for (p in people.filter { !it.isMe }.take(4)) Avatar(p) }
            IconButton(onClick = listMenu.share, modifier = Modifier.testTag("share")) { Icon(Ic.PersonAdd, if (shared) tr("Invite") else tr("Share")) }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("listMenu")) { Icon(Ic.More, tr("More")) }
                DropdownMenu(menuOpen, { menuOpen = false }) {
                    @Composable
                    fun item(label: String, tag: String, act: () -> Unit) {
                        DropdownMenuItem(text = { Text(label) }, onClick = { menuOpen = false; act() }, modifier = Modifier.testTag(tag))
                    }
                    item(if (shared) tr("Invite someone") else tr("Share with family…"), "menuShare", listMenu.share)
                    if (PhoneHooks.askNotifications != null) item(tr("Reminders"), "menuReminders") { reminders = true }
                    item(tr("Rename"), "menuRename", listMenu.rename)
                    item(tr("Color and icon"), "styleOpen", listMenu.style)
                    env.onExport?.let { ex ->
                        item(tr("Export the recipes (JSON)"), "exportJson") {
                            runCatching { ex(com.jurisgames.olla.core.exportFileStem("Olla " + list.name) + ".json", "application/json", node.recipesExportJson(list.id).toByteArray(Charsets.UTF_8)) }
                        }
                    }
                    env.onImport?.let { im ->
                        item(tr("Import recipes (an Olla JSON file)"), "importJson") {
                            im { bytes ->
                                val r = runCatching { node.recipesImportJson(list.id, bytes.toString(Charsets.UTF_8)) }
                                env.changed()
                                say(r.fold({ x ->
                                    when {
                                        x.added == 0u && x.same > 0u -> tr("Nothing new: those recipes are already here")
                                        x.added == 1u -> tr("Added 1 recipe")
                                        else -> tr("Added {n} recipes", "n" to x.added)
                                    }
                                }, { tr("That isn't an Olla recipes file.") }))
                            }
                        }
                    }
                    if (shared && people.size > 1) item(tr("Undo someone's changes…"), "menuUndo", listMenu.undo)
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tr("Delete kitchen"), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Ic.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; listMenu.delete() }, modifier = Modifier.testTag("deleteList"),
                    )
                }
            }
        }
        val pad = Modifier.padding(start = if (onMenu != null) 52.dp else 16.dp, end = 16.dp)
        if (shared && people.size <= 1) {
            Row(pad.testTag("waitingJoin"), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Invite made. Waiting for someone to join."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                TextButton(onClick = listMenu.share) { Text(tr("Show invite")) }
            }
        }
        if (shared && people.size > 1) {
            Text(
                tr("Shared with ") + people.filter { !it.isMe }.joinToString { personLabel(it, people) },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = pad.testTag("sharedWith"),
            )
            val sync by androidx.compose.runtime.produceState<com.jurisgames.olla.core.GroupSync?>(null, node, list.groupId, env.version) {
                while (true) {
                    value = runCatching { node.groupSync(list.groupId) }.getOrNull()
                    kotlinx.coroutines.delay(15_000)
                }
            }
            sync?.let { s -> syncLine(s, node.firstRoundDone())?.let { (text, warn) ->
                Text(text, style = MaterialTheme.typography.bodySmall, color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = pad.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }.testTag("syncLine"))
            } }
        }
        chips?.let { Spacer(Modifier.size(4.dp)); it() }
        val toBuy = shopping.count { it.doneMs == 0uL }
        TabRow(selectedTabIndex = listOf("recipes", "week", "shop").indexOf(tab).coerceAtLeast(0)) {
            Tab(tab == "recipes", { tab = "recipes" }, text = { Text(tr("Recipes")) }, modifier = Modifier.testTag("tab-recipes"))
            Tab(tab == "week", { tab = "week" }, text = { Text(tr("Week")) }, modifier = Modifier.testTag("tab-week"))
            Tab(tab == "shop", { tab = "shop" }, text = { Text(if (toBuy > 0) tr("Shopping ({n})", "n" to toBuy) else tr("Shopping")) }, modifier = Modifier.testTag("tab-shop"))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                "week" -> WeekTab(env, list, accent, say = ::say, undoable = ::undoable, openRecipe = { openId = it })
                "shop" -> ShopTab(env, list, shopping, say = ::say, undoable = ::undoable)
                else -> RecipesTab(env, list, accent, onOpen = { openId = it }, onAdd = { adding = "menu" })
            }
        }
    }

    if (reminders) RemindersDialog(env, onClose = { reminders = false })
    when (adding) {
        "menu" -> AlertDialog(
            onDismissRequest = { adding = null },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { adding = null }) { Text(tr("Cancel")) } },
            title = { Text(tr("Add a recipe")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { adding = "web" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("addWeb")) { Text(tr("From a web page")) }
                    OutlinedButton(onClick = { adding = "paste" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("addPaste")) { Text(tr("Paste a recipe")) }
                    OutlinedButton(onClick = { adding = null; editing = null to blankDraft() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("addWrite")) { Text(tr("Write it myself")) }
                }
            },
        )
        "web" -> FromWebDialog(env, PendingShare.url.also { PendingShare.url = null }, onClose = { adding = null }) { d -> adding = null; editing = null to d }
        "paste" -> PasteDialog(onClose = { adding = null }) { d -> adding = null; editing = null to d }
    }
    // a page shared to Olla from the browser (Android share sheet) opens straight in "From a web page"
    if (PendingShare.url != null && adding == null && editing == null) LaunchedEffect(PendingShare.url) { adding = "web" }
}

/** A web address shared to the app (Android's share sheet), waiting for the kitchen screen. */
object PendingShare {
    var url by mutableStateOf<String?>(null)
}

// ---- recipes ---------------------------------------------------------------------------------

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RecipesTab(env: Env, list: ListItem, accent: Color, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val node = env.node
    var q by rememberSaveable(list.id) { mutableStateOf("") }
    var tag by rememberSaveable(list.id) { mutableStateOf("") }
    val all = remember(node, env.version, list.id) { runCatching { node.recipes(list.id) }.getOrDefault(emptyList()) }
    val shown = remember(node, env.version, list.id, q, tag) { if (q.isBlank() && tag.isEmpty()) all else runCatching { node.searchRecipes(list.id, q, tag) }.getOrDefault(emptyList()) }
    val tags = remember(node, env.version, list.id) { runCatching { node.recipeTags(list.id) }.getOrDefault(emptyList()) }
    Column(Modifier.fillMaxSize()) {
        if (all.isEmpty()) {
            Column(Modifier.weight(1f).padding(24.dp).testTag("emptyRecipes"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Your recipes go here"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Add one from a recipe website, paste one from a message, or write your own. The whole family sees them, and any recipe can fill the shopping list."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text(tr("Search recipes or ingredients")) }, leadingIcon = { Icon(Ic.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Ic.Close, tr("Clear")) } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).testTag("recipeSearch"))
            if (tags.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (t in tags.take(20)) FilterChip(tag == t.tag, { tag = if (tag == t.tag) "" else t.tag }, label = { Text("#" + t.tag, maxLines = 1) }, modifier = Modifier.testTag("tag-" + t.tag))
            }
            if (shown.isEmpty()) Text(tr("No recipe has those words."), Modifier.padding(24.dp).weight(1f).testTag("noRecipes"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("recipes")) {
                items(shown, key = { it.id }) { r ->
                    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onOpen(r.id) }.padding(horizontal = 16.dp, vertical = 8.dp).testTag("recipe-" + r.name)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val facts = factsLine(r)
                        val line = listOf(facts, r.tags.joinToString(" ") { "#$it" }).filter { it.isNotEmpty() }.joinToString("  ")
                        if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    HorizontalDivider()
                }
                item { Spacer(Modifier.size(24.dp)) }
            }
        }
        HorizontalDivider()
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 48.dp).testTag("addRecipe")) {
            Icon(Ic.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Add a recipe"))
        }
    }
}

@Composable
private fun FromWebDialog(env: Env, prefill: String?, onClose: () -> Unit, onGot: (RecipeDraft) -> Unit) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(prefill.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf("") }
    fun go() {
        if (busy || url.isBlank()) return
        busy = true; said = tr("Opening the page…")
        scope.launch {
            val link = com.jurisgames.olla.core.firstLink(url) ?: url.trim()
            val r = withContext(Dispatchers.IO) { runCatching { env.node.recipeFromUrl(link) } }
            busy = false
            r.onSuccess(onGot).onFailure { said = pageError(it) }
        }
    }
    LaunchedEffect(prefill) { if (!prefill.isNullOrBlank()) go() }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = ::go, enabled = !busy, modifier = Modifier.testTag("webGo")) { Text(tr("Get the recipe")) } },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Cancel")) } },
        title = { Text(tr("From a web page")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(url, { url = it; said = "" }, singleLine = true, label = { Text(tr("The recipe's web address")) }, placeholder = { Text("https://") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { go() }),
                    modifier = Modifier.fillMaxWidth().testTag("webUrl"))
                Text(tr("This device opens the page itself and reads the recipe on it; nothing goes through us. You can check and change everything before saving."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (said.isNotEmpty()) Text(said, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }.testTag("webSaid"))
            }
        },
    )
}

@Composable
private fun PasteDialog(onClose: () -> Unit, onGot: (RecipeDraft) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onGot(com.jurisgames.olla.core.recipeFromText(text)) }, modifier = Modifier.testTag("pasteGo")) { Text(tr("Next")) } },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Cancel")) } },
        title = { Text(tr("Paste a recipe")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, minLines = 6, placeholder = { Text(tr("The name on the first line, then the ingredients and the steps")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 360.dp).testTag("pasteText"))
                Text(tr("Lines under “Ingredients” and “Steps” go to their places; you can fix anything on the next screen."), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
private fun RecipeEditor(start: RecipeDraft, isNew: Boolean, onCancel: () -> Unit, onSave: (RecipeDraft) -> Unit) {
    var name by remember { mutableStateOf(start.name) }
    var serves by remember { mutableStateOf(if (start.serves > 0) start.serves.toString() else "") }
    var mins by remember { mutableStateOf(if (start.mins > 0) start.mins.toString() else "") }
    var ing by remember { mutableStateOf(start.ingredients) }
    var steps by remember { mutableStateOf(start.steps) }
    var tags by remember { mutableStateOf(start.tags.joinToString(" ")) }
    var source by remember { mutableStateOf(start.source) }
    var notes by remember { mutableStateOf(start.notes) }
    var asked by remember { mutableStateOf(false) }
    val now = RecipeDraft(name.trim(), serves.toLongOrNull()?.coerceIn(0, 100) ?: 0, mins.toLongOrNull()?.coerceIn(0, 10000) ?: 0, ing, steps,
        tags.split(' ', ',').map { it.trim().trimStart('#') }.filter { it.isNotEmpty() }, source.trim(), notes)
    val changed = now != start.copy(name = start.name.trim())
    fun leave() { if (changed && name.isNotBlank()) asked = true else onCancel() }
    LocalBack.current?.invoke(true) { leave() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::leave, modifier = Modifier.testTag("editorBack")) { Icon(Ic.Back, tr("Back")) }
            Text(if (isNew) tr("New recipe") else tr("Edit recipe"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Button(onClick = { if (name.isNotBlank()) onSave(now) }, enabled = name.isNotBlank(), modifier = Modifier.padding(end = 8.dp).testTag("editorSave")) { Text(tr("Save")) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(tr("Name")) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth().testTag("recipeName"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(serves, { v -> serves = v.filter(Char::isDigit).take(3) }, singleLine = true, label = { Text(tr("Servings")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag("recipeServes"))
                OutlinedTextField(mins, { v -> mins = v.filter(Char::isDigit).take(5) }, singleLine = true, label = { Text(tr("Minutes in all")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag("recipeMins"))
            }
            OutlinedTextField(ing, { ing = it }, minLines = 5, label = { Text(tr("Ingredients")) },
                supportingText = { Text(tr("One per line, amount first (“2 cups flour”). A line ending in : is a heading.")) },
                modifier = Modifier.fillMaxWidth().testTag("recipeIngredients"))
            OutlinedTextField(steps, { steps = it }, minLines = 5, label = { Text(tr("Steps")) }, supportingText = { Text(tr("One step per line.")) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth().testTag("recipeSteps"))
            OutlinedTextField(tags, { tags = it }, singleLine = true, label = { Text(tr("Tags")) }, supportingText = { Text(tr("Words to find it by: dinner, quick, vegetarian")) },
                modifier = Modifier.fillMaxWidth().testTag("recipeTags"))
            OutlinedTextField(notes, { notes = it }, minLines = 2, label = { Text(tr("Notes")) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth().testTag("recipeNotes"))
            OutlinedTextField(source, { source = it }, singleLine = true, label = { Text(tr("Where it's from (web address)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth().testTag("recipeSource"))
            Spacer(Modifier.size(24.dp))
        }
    }
    if (asked) AlertDialog(
        onDismissRequest = { asked = false },
        title = { Text(tr("Save this recipe?")) },
        confirmButton = { TextButton(onClick = { asked = false; onSave(now) }, modifier = Modifier.testTag("askSave")) { Text(tr("Save")) } },
        dismissButton = { TextButton(onClick = { asked = false; onCancel() }, modifier = Modifier.testTag("askDiscard")) { Text(tr("Discard")) } },
    )
}

/** Android's Back for full screens inside the kitchen (set by [KitchenPane]'s caller through Env.backHandler). */
val LocalBack = androidx.compose.runtime.staticCompositionLocalOf<(@Composable (Boolean, () -> Unit) -> Unit)?> { null }

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RecipeView(env: Env, list: ListItem, r: RecipeItem, cooking: Boolean, onCook: (Boolean) -> Unit, onBack: () -> Unit, onEdit: () -> Unit, say: (String) -> Unit, onDelete: () -> Unit) {
    val node = env.node
    var want by rememberSaveable(r.id) { mutableStateOf(r.serves) }
    var menuOpen by remember { mutableStateOf(false) }
    var planning by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    val lines = remember(r.ingredients) { r.ingredients.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    val steps = remember(r.steps) { r.steps.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    var doneSteps by rememberSaveable(r.id) { mutableStateOf(setOf<Int>()) }
    var haveIng by rememberSaveable(r.id) { mutableStateOf(setOf<Int>()) }
    if (cooking) DisposableEffect(Unit) { CookHooks.keepScreenOn?.invoke(true); onDispose { CookHooks.keepScreenOn?.invoke(false) } }
    val big = if (cooking) 20.sp else MaterialTheme.typography.bodyLarge.fontSize
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (cooking) onCook(false) else onBack() }, modifier = Modifier.testTag("recipeBack")) { Icon(Ic.Back, tr("Back")) }
            Text(r.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() }.testTag("recipeTitle"))
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("recipeMenu")) { Icon(Ic.More, tr("More")) }
                DropdownMenu(menuOpen, { menuOpen = false }) {
                    DropdownMenuItem(text = { Text(tr("Edit")) }, onClick = { menuOpen = false; onEdit() }, modifier = Modifier.testTag("recipeEdit"))
                    env.onShare?.let { share ->
                        DropdownMenuItem(text = { Text(tr("Share as text")) }, onClick = {
                            menuOpen = false
                            runCatching { node.recipeText(list.id, r.id, tr("Serves"), tr("min"), tr("Ingredients"), tr("Steps")) }.onSuccess(share)
                        }, modifier = Modifier.testTag("recipeShare"))
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(tr("Delete recipe"), color = MaterialTheme.colorScheme.error) }, onClick = { menuOpen = false; onDelete() }, modifier = Modifier.testTag("recipeDelete"))
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val facts = factsLine(r)
            if (facts.isNotEmpty() || r.tags.isNotEmpty()) Text(listOf(facts, r.tags.joinToString(" ") { "#$it" }).filter { it.isNotEmpty() }.joinToString("  "),
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("recipeFacts"))
            if (r.serves > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("servesRow")) {
                Text(tr("Servings"), Modifier.weight(1f))
                IconButton(onClick = { if (want > 1) want-- }, modifier = Modifier.testTag("servesLess")) { Text("−", style = MaterialTheme.typography.titleLarge) }
                Text(want.toString(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(min = 32.dp).testTag("servesWant"))
                IconButton(onClick = { if (want < 100) want++ }, modifier = Modifier.testTag("servesMore")) { Text("+", style = MaterialTheme.typography.titleLarge) }
            }
            if (!cooking) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalButton(onClick = {
                    runCatching { node.addRecipeToList(list.id, r.id, if (r.serves > 0) want else 0) }
                        .onSuccess { n -> env.changed(); say(if (n == 0u) tr("Those are on the shopping list already") else if (n == 1u) tr("Added 1 thing to the shopping list") else tr("Added {n} things to the shopping list", "n" to n)) }
                        .onFailure { say(userError(it, tr("Couldn't save. Try again."))) }
                }, modifier = Modifier.heightIn(min = 48.dp).testTag("toList")) { Text(tr("Add to shopping list")) }
                OutlinedButton(onClick = { planning = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("planIt")) { Text(tr("Plan it")) }
                OutlinedButton(onClick = { onCook(true) }, enabled = steps.isNotEmpty() || lines.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp).testTag("cook")) { Text(tr("Cook")) }
            }
            if (cooking) Text(tr("Cooking: the screen stays on. Tap a step when it's done."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (lines.isNotEmpty()) {
                Text(tr("Ingredients"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
                lines.forEachIndexed { i, l ->
                    if (l.endsWith(":")) Text(l, fontWeight = FontWeight.SemiBold, fontSize = big, modifier = Modifier.padding(top = 4.dp))
                    else {
                        val shown = if (r.serves > 0) com.jurisgames.olla.core.scaleIngredient(l.trimStart('-', '*', '•', ' '), r.serves, want) else l.trimStart('-', '*', '•', ' ')
                        if (cooking) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(i in haveIng, role = Role.Checkbox) { haveIng = if (it) haveIng + i else haveIng - i }.testTag("ing-$i"),
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(i in haveIng, null)
                            Text(shown, fontSize = big, color = if (i in haveIng) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
                        } else Text("• $shown", fontSize = big, modifier = Modifier.testTag("ing-$i"))
                    }
                }
            }
            if (steps.isNotEmpty()) {
                Text(tr("Steps"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
                var k = 0
                steps.forEachIndexed { i, s ->
                    if (s.endsWith(":")) Text(s, fontWeight = FontWeight.SemiBold, fontSize = big, modifier = Modifier.padding(top = 4.dp))
                    else {
                        k++
                        val n = k
                        if (cooking) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(i in doneSteps, role = Role.Checkbox) { doneSteps = if (it) doneSteps + i else doneSteps - i }
                            .padding(vertical = 6.dp).testTag("step-$i"), verticalAlignment = Alignment.Top) {
                            Checkbox(i in doneSteps, null)
                            Text("$n. $s", fontSize = big, color = if (i in doneSteps) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
                        } else Text("$n. $s", fontSize = big, modifier = Modifier.testTag("step-$i"))
                    }
                }
            }
            if (r.notes.isNotBlank()) {
                Text(tr("Notes"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
                Text(r.notes, fontSize = big)
            }
            if (r.source.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri(r.source) } }, modifier = Modifier.heightIn(min = 48.dp).testTag("recipeSourceLink")) {
                Text(tr("From {site}", "site" to (runCatching { java.net.URI(r.source).host?.removePrefix("www.") }.getOrNull() ?: r.source)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.size(32.dp))
        }
    }
    if (planning) MealDialog(env, list, null, today(), presetRecipe = r, onClose = { planning = false }) { msg -> planning = false; say(msg) }
}

// ---- the week --------------------------------------------------------------------------------

@Composable
private fun WeekTab(env: Env, list: ListItem, accent: Color, say: (String) -> Unit, undoable: (String, () -> Unit) -> Unit, openRecipe: (String) -> Unit) {
    val node = env.node
    val thisWeek = remember { com.jurisgames.olla.core.weekStart(today()) }
    var start by rememberSaveable(list.id) { mutableStateOf(thisWeek) }
    val end = com.jurisgames.olla.core.addDays(start, 6L)
    val meals = remember(node, env.version, list.id, start) { runCatching { node.plan(list.id, start, end) }.getOrDefault(emptyList()) }
    val names = remember(node, env.version, list.id) { runCatching { node.recipes(list.id) }.getOrDefault(emptyList()).associate { it.id to it.name } }
    var addOn by remember { mutableStateOf<String?>(null) }
    var openMeal by remember { mutableStateOf<MealItem?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { start = com.jurisgames.olla.core.addDays(start, -7L) }, modifier = Modifier.testTag("weekBack")) { Icon(Ic.Left, tr("Previous week")) }
            Text(shortDate(start) + " – " + shortDate(end), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).testTag("weekTitle"),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { start = com.jurisgames.olla.core.addDays(start, 7L) }, modifier = Modifier.testTag("weekNext")) { Icon(Ic.Right, tr("Next week")) }
        }
        if (start != thisWeek) TextButton(onClick = { start = thisWeek }, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("weekNow")) { Text(tr("Back to this week")) }
        if (meals.isNotEmpty()) ReminderOffer(env)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("week")) {
            for (k in 0 until 7) {
                val day = com.jurisgames.olla.core.addDays(start, k.toLong())
                val todays = meals.filter { it.day == day }
                item(key = "d$day") {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(dayLabel(day), style = MaterialTheme.typography.labelLarge, color = if (day == today()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (day == today()) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f).semantics { heading() }.testTag("day-$day"))
                        TextButton(onClick = { addOn = day }, modifier = Modifier.heightIn(min = 48.dp).testTag("addMeal-$day")) { Text(tr("+ Add")) }
                    }
                }
                items(todays, key = { "m" + it.id }) { m ->
                    val what = if (m.recipeId.isNotEmpty()) names[m.recipeId] ?: tr("A deleted recipe") else m.text
                    val forWho = if (m.serves > 0) " · " + tr("for {n}", "n" to m.serves) else ""
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openMeal = m }.padding(horizontal = 16.dp, vertical = 4.dp).testTag("meal-" + what), verticalAlignment = Alignment.CenterVertically) {
                        Text(mealWord(m.meal), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(88.dp))
                        Text(what + forWho, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                item(key = "s$day") { HorizontalDivider(Modifier.padding(top = 4.dp)) }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
        HorizontalDivider()
        val planned = meals.count { it.recipeId.isNotEmpty() && names.containsKey(it.recipeId) }
        Button(onClick = {
            runCatching { node.addPlanToList(list.id, start, end) }
                .onSuccess { n -> env.changed(); say(if (n == 0u) tr("Nothing new for the shopping list") else if (n == 1u) tr("Added 1 thing to the shopping list") else tr("Added {n} things to the shopping list", "n" to n)) }
                .onFailure { say(userError(it, tr("Couldn't save. Try again."))) }
        }, enabled = planned > 0, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 48.dp).testTag("weekToList")) {
            Text(tr("Shop for this week"))
        }
    }
    addOn?.let { d -> MealDialog(env, list, null, d, presetRecipe = null, onClose = { addOn = null }) { msg -> addOn = null; say(msg) } }
    openMeal?.let { m ->
        val what = if (m.recipeId.isNotEmpty()) names[m.recipeId] ?: tr("A deleted recipe") else m.text
        AlertDialog(
            onDismissRequest = { openMeal = null },
            title = { Text(what) },
            text = { Text(dayLabel(m.day) + " · " + mealWord(m.meal) + (if (m.serves > 0) " · " + tr("for {n}", "n" to m.serves) else "")) },
            confirmButton = {
                Row {
                    if (m.recipeId.isNotEmpty() && names.containsKey(m.recipeId)) TextButton(onClick = { openMeal = null; openRecipe(m.recipeId) }, modifier = Modifier.testTag("mealOpen")) { Text(tr("Open recipe")) }
                    TextButton(onClick = {
                        openMeal = null
                        runCatching { node.deleteMeal(list.id, m.id) }
                        env.changed()
                        undoable(tr("Took {what} off the plan", "what" to what)) { node.restoreMeal(list.id, m) }
                    }, modifier = Modifier.testTag("mealRemove")) { Text(tr("Take off the plan")) }
                }
            },
            dismissButton = { TextButton(onClick = { openMeal = null }) { Text(tr("Close")) } },
        )
    }
}

/** Plan a meal on a day: a recipe (searched by name) or a few words ("Leftovers"), for how many. */
@Composable
private fun MealDialog(env: Env, list: ListItem, meal: MealItem?, day0: String, presetRecipe: RecipeItem?, onClose: () -> Unit, onDone: (String) -> Unit) {
    val node = env.node
    var day by remember { mutableStateOf(day0) }
    var kind by remember { mutableStateOf(meal?.meal ?: "dinner") }
    var pick by remember { mutableStateOf(presetRecipe) }
    var q by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var serves by remember { mutableStateOf(presetRecipe?.serves?.takeIf { it > 0 }?.toString() ?: "") }
    var pickDay by remember { mutableStateOf(false) }
    val all = remember(node, env.version, list.id) { runCatching { node.recipes(list.id) }.getOrDefault(emptyList()) }
    val found = if (q.isBlank()) all.take(8) else all.filter { r -> q.trim().lowercase().split(' ').all { w -> r.name.lowercase().contains(w) } }.take(8)
    fun save() {
        val n = serves.toLongOrNull()?.coerceIn(0, 100) ?: 0
        val r = pick
        if (r == null && text.isBlank()) return
        runCatching { node.addMeal(list.id, day, kind, r?.id ?: "", if (r == null) text.trim() else "", n) }
            .onSuccess { env.changed(); onDone(tr("Planned: {what} · {day}", "what" to (r?.name ?: text.trim()), "day" to dayLabel(day))) }
            .onFailure { onDone(userError(it, tr("Couldn't save. Try again."))) }
    }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = ::save, enabled = pick != null || text.isNotBlank(), modifier = Modifier.testTag("mealSave")) { Text(tr("Plan")) } },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Cancel")) } },
        title = { Text(tr("Plan a meal")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { pickDay = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("mealDay")) { Text(dayLabel(day)) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((k, w) in MEALS) FilterChip(kind == k, { kind = k }, label = { Text(tr(w)) }, modifier = Modifier.testTag("mealKind-$k"))
                }
                val p = pick
                if (p != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (presetRecipe == null) TextButton(onClick = { pick = null }, modifier = Modifier.testTag("mealUnpick")) { Text(tr("Change")) }
                } else {
                    if (all.isNotEmpty()) {
                        OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text(tr("Find a recipe")) }, modifier = Modifier.fillMaxWidth().testTag("mealFind"))
                        for (r in found) Text(r.name, Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { pick = r; if (serves.isEmpty() && r.serves > 0) serves = r.serves.toString() }
                            .padding(vertical = 10.dp).testTag("mealPick-" + r.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedTextField(text, { text = it }, singleLine = true, label = { Text(if (all.isEmpty()) tr("What's for this meal") else tr("Or just write it")) },
                        placeholder = { Text(tr("Leftovers, eating out…")) }, modifier = Modifier.fillMaxWidth().testTag("mealText"))
                }
                OutlinedTextField(serves, { v -> serves = v.filter(Char::isDigit).take(3) }, singleLine = true, label = { Text(tr("For how many (optional)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().testTag("mealServes"))
            }
        },
    )
    if (pickDay) PickDateDialog(day, onPicked = { day = it }, onClose = { pickDay = false })
}

// ---- the shopping list -----------------------------------------------------------------------

@Composable
private fun ShopTab(env: Env, list: ListItem, items: List<ShopItem>, say: (String) -> Unit, undoable: (String, () -> Unit) -> Unit) {
    val node = env.node
    var text by rememberSaveable(list.id) { mutableStateOf("") }
    val toBuy = items.filter { it.doneMs == 0uL }
    val ticked = items.filter { it.doneMs != 0uL }
    fun add() {
        val lines = text.lines().map { it.trim().trimStart('-', '*', '•').trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return
        runCatching { node.addToList(list.id, lines) }.onSuccess { n -> text = ""; env.changed(); if (n == 0u) say(tr("That's on the list already")) }
            .onFailure { say(userError(it, tr("Couldn't save. Try again."))) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text(tr("Add to the list")) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f).testTag("shopAdd"))
            IconButton(onClick = ::add, enabled = text.isNotBlank(), modifier = Modifier.testTag("shopAddGo")) { Icon(Ic.Add, tr("Add")) }
        }
        if (items.isEmpty()) {
            Text(tr("Nothing to buy. Add things here, or from a recipe or the week's plan."), Modifier.padding(24.dp).weight(1f).testTag("emptyShop"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("shop")) {
            items(toBuy, key = { it.id }) { x -> ShopRow(x, done = false, onTick = { runCatching { node.tickItem(list.id, x.id, true) }; env.changed() }, onRemove = {
                runCatching { node.deleteItem(list.id, x.id) }
                env.changed()
                undoable(tr("Removed {name}", "name" to x.name)) { node.restoreItems(list.id, listOf(x)) }
            }) }
            if (ticked.isNotEmpty()) item(key = "ticked") {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (ticked.size == 1) tr("In the cart: 1") else tr("In the cart: {n}", "n" to ticked.size), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).semantics { heading() })
                    TextButton(onClick = {
                        runCatching { node.clearTicked(list.id) }.onSuccess { gone ->
                            env.changed()
                            undoable(if (gone.size == 1) tr("Cleared 1 thing from the list") else tr("Cleared {n} things from the list", "n" to gone.size)) { node.restoreItems(list.id, gone) }
                        }
                    }, modifier = Modifier.heightIn(min = 48.dp).testTag("clearTicked")) { Text(tr("Clear them")) }
                }
            }
            items(ticked, key = { it.id }) { x -> ShopRow(x, done = true, onTick = { runCatching { node.tickItem(list.id, x.id, false) }; env.changed() }, onRemove = {
                runCatching { node.deleteItem(list.id, x.id) }
                env.changed()
                undoable(tr("Removed {name}", "name" to x.name)) { node.restoreItems(list.id, listOf(x)) }
            }) }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun ShopRow(x: ShopItem, done: Boolean, onTick: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // the whole row (words included) is the tick, read as one by a screen reader (U-C14)
        Row(Modifier.weight(1f).heightIn(min = 48.dp).toggleable(done, role = Role.Checkbox) { onTick() }.testTag("item-" + x.name), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(done, null)
            Text(x.name, color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                textDecoration = if (done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onRemove, modifier = Modifier.testTag("itemRemove-" + x.name)) { Icon(Ic.Close, tr("Remove {name}", "name" to x.name), Modifier.size(18.dp)) }
    }
}

// ---- the first screen ------------------------------------------------------------------------

/** Nothing here yet: start a kitchen, join the family's, or link this device to another of one's own. */
@Composable
fun FirstHome(env: Env, onLinkThis: () -> Unit, onJoin: () -> Unit, onMenu: (() -> Unit)?, open: (ListItem) -> Unit) {
    fun start() {
        val node = env.node
        val l = runCatching { node.createList(null, tr("Our kitchen")) }.getOrNull() ?: return
        runCatching { node.setListStyle(l.id, homeHue(0), 1u, null) }
        open(l)
        env.changed()
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onMenu != null) IconButton(onClick = onMenu, modifier = Modifier.testTag("menu")) { Icon(Ic.Menu, tr("Menu")) } else Spacer(Modifier.width(16.dp))
            Text("Olla", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("title"))
        }
        Column(Modifier.weight(1f).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Your recipes, the week's meals and the shopping list, in one place."), style = MaterialTheme.typography.titleMedium)
            Text(tr("Save recipes from any website, plan the week, and the shopping list fills itself. Share it with the family: no account, no ads."),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = ::start, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("firstStart")) { Text(tr("Start")) }
            OutlinedButton(onClick = onJoin, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("firstJoin")) { Text(tr("Join the family's kitchen")) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onLinkThis, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("firstLink")) { Text(tr("Enter a link code")) }
            env.onRestore?.let { r -> TextButton(onClick = r, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("firstRestore")) { Text(tr("Restore from a backup file")) } }
        }
    }
}

/** A new kitchen's color: orange first, then the next of a few distinct hues (changeable in ⋮ › Color). */
fun homeHue(index: Int): Double = listOf(30.0, 150.0, 210.0, 280.0, 340.0)[Math.floorMod(index, 5)]

/** The shared kitchen's sync line and whether it is a warning; null before the first sync round has said anything (U-T4). */
internal fun syncLine(s: com.jurisgames.olla.core.GroupSync, firstRoundDone: Boolean): Pair<String, Boolean>? {
    if (s.onlyHere) return tr("Not sent yet: your newest changes are only on this device.") to true
    if (!firstRoundDone) return null
    val fmt = java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.SHORT).withLocale(Lang.locale)
    val others = s.othersLastMs?.let { tr("the others last synced {when}", "when" to fromMillis(it.toLong()).format(fmt)) }
        ?: tr("the others haven't synced yet")
    return tr("Sent") + " · " + others to false
}
