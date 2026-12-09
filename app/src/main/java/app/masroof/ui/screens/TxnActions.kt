package app.masroof.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.data.Category
import app.masroof.data.Txn
import app.masroof.data.TxnKind
import app.masroof.sms.SmsParser
import app.masroof.ui.CardBox
import app.masroof.ui.PrimaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.SwipeAction
import app.masroof.ui.SwipeRow
import app.masroof.ui.ToggleRow
import app.masroof.ui.TopBar
import app.masroof.ui.TxnRow
import app.masroof.ui.label
import app.masroof.ui.theme.C
import app.masroof.ui.theme.Fonts
import kotlinx.coroutines.launch

/** The actions a transaction swipe can reveal. */
val SWIPE_ACTIONS = listOf("delete", "edit", "details", "ignore", "none")

@Composable
fun swipeActionLabel(id: String): String = stringResource(
    when (id) {
        "delete" -> R.string.sw_delete
        "edit" -> R.string.sw_edit
        "details" -> R.string.sw_details
        "ignore" -> R.string.sw_ignore
        else -> R.string.sw_none
    }
)

/** Builds the button for one action id, wired to the given callbacks. */
@Composable
fun swipeActionFor(
    id: String, t: Txn,
    onDelete: () -> Unit, onEdit: () -> Unit, onDetails: () -> Unit, onIgnore: () -> Unit,
): SwipeAction? = when (id) {
    "delete" -> SwipeAction(stringResource(R.string.sw_delete), Icons.Outlined.Delete, C.Warn, C.OnPrimary, onDelete)
    "edit" -> SwipeAction(stringResource(R.string.sw_edit), Icons.Outlined.Edit, C.Lime, C.OnAccent, onEdit)
    "details" -> SwipeAction(stringResource(R.string.sw_details), Icons.Outlined.Info, C.Strong, C.OnStrong, onDetails)
    "ignore" -> SwipeAction(
        stringResource(if (t.kind == TxnKind.IGNORED) R.string.swipe_count else R.string.swipe_ignore),
        Icons.Outlined.VisibilityOff, C.Track, C.OnStrong, onIgnore
    )
    else -> null
}

/** Edit a purchase: amount, shop, category and note. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditTxnSheet(t: Txn, cats: List<Category>, onDismiss: () -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var amount by remember(t.id) { mutableStateOf(app.masroof.ui.Money.plain(t.amountMinor).replace(",", "")) }
    var merchant by remember(t.id) { mutableStateOf(t.merchant) }
    var note by remember(t.id) { mutableStateOf(t.note.orEmpty()) }
    var category by remember(t.id) { mutableStateOf(t.categoryId) }
    var error by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = C.Ink, unfocusedBorderColor = C.Line, focusedContainerColor = C.Card, unfocusedContainerColor = C.Card,
    )
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.Ground) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(stringResource(R.string.sw_edit_title), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = Fonts.Display)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                amount, { amount = it; error = false }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.sw_amount)) }, singleLine = true, isError = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                merchant, { merchant = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.sw_shop)) }, singleLine = true,
                shape = RoundedCornerShape(16.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                note, { note = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.sw_note)) },
                shape = RoundedCornerShape(16.dp), colors = fieldColors,
            )
            Text(stringResource(R.string.sw_category), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cats.filter { !it.hidden }.forEach { c -> SelectChip(c.label(), category == c.id) { category = c.id } }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.save), {
                val minor = app.masroof.ui.Money.parse(amount)
                if (minor == null || minor <= 0) { error = true; return@PrimaryButton }
                scope.launch {
                    val changedCategory = category != null && category != t.categoryId
                    repo.dao.updateTxn(
                        t.copy(
                            amountMinor = minor,
                            merchant = merchant.trim().ifBlank { t.merchant },
                            note = note.trim().ifBlank { null },
                            categoryId = category,
                            needsReview = if (changedCategory) false else t.needsReview,
                            reviewReason = if (changedCategory) null else t.reviewReason,
                        )
                    )
                    app.masroof.widget.MasroofWidget.refresh(ctx)
                    onDismiss()
                }
            }, Modifier.fillMaxWidth())
        }
    }
}

/** Settings › Swipe actions. */
@Composable
fun SwipeSettingsScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val prefs by repo.settings.prefs.collectAsState()
    val open = remember { mutableStateOf<Any?>(null) }
    val sample = remember {
        Txn(id = -1, amountMinor = 4850, currency = prefs.currency, merchant = "Carrefour", categoryId = null, kind = TxnKind.EXPENSE, time = System.currentTimeMillis())
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
        TopBar(stringResource(R.string.sw_title), onBack = { nav.popBackStack() })
        Text(stringResource(R.string.sw_body), fontSize = 14.sp, color = C.Muted, modifier = Modifier.padding(bottom = 14.dp))

        Text(stringResource(R.string.sw_try), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        CardBox(padding = 14) {
            val noop = {}
            SwipeRow(
                rowKey = "preview", openKey = open,
                left = swipeActionFor(prefs.swipeLeft, sample, noop, noop, noop, noop),
                right = swipeActionFor(prefs.swipeRight, sample, noop, noop, noop, noop),
                fullSwipe = prefs.swipeFull,
            ) {
                TxnRow(C.Lime, "Carrefour", stringResource(R.string.sw_preview_meta), "−48.50", C.Ink, onClick = {}, showDivider = false)
            }
        }

        Text(stringResource(R.string.sw_left), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        FlowRow2 { SWIPE_ACTIONS.forEach { id -> SelectChip(swipeActionLabel(id), prefs.swipeLeft == id) { repo.settings.update { it.copy(swipeLeft = id) } } } }

        Text(stringResource(R.string.sw_right), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        FlowRow2 { SWIPE_ACTIONS.forEach { id -> SelectChip(swipeActionLabel(id), prefs.swipeRight == id) { repo.settings.update { it.copy(swipeRight = id) } } } }

        Spacer(Modifier.height(18.dp))
        CardBox {
            ToggleRow(stringResource(R.string.sw_full), stringResource(R.string.sw_full_sub), prefs.swipeFull) { on ->
                repo.settings.update { it.copy(swipeFull = on) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}
