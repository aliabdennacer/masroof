package app.masroof.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.masroof.R
import app.masroof.data.Category
import app.masroof.data.RuleSource
import app.masroof.ui.CardBox
import app.masroof.ui.Pill
import app.masroof.ui.SecondaryButton
import app.masroof.ui.SelectChip
import app.masroof.ui.TopBar
import app.masroof.ui.label
import app.masroof.ui.theme.C
import app.masroof.ui.pressable
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(nav: NavHostController) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val cats by remember { repo.dao.categories() }.collectAsState(initial = emptyList())
    val rules by remember { repo.dao.rules() }.collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(0) }
    var adding by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TopBar(stringResource(R.string.categories), onBack = { nav.popBackStack() })
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip(stringResource(R.string.categories) + " · ${cats.size}", tab == 0) { tab = 0 }
            SelectChip(stringResource(R.string.rules) + " · ${rules.size}", tab == 1) { tab = 1 }
        }
        Spacer(Modifier.height(12.dp))
        if (tab == 0) {
            CardBox(Modifier.padding(horizontal = 16.dp)) {
                val ordered = cats.filter { it.parentId == null }.flatMap { p -> listOf(p) + cats.filter { it.parentId == p.id } } + cats.filter { c -> c.parentId != null && cats.none { it.id == c.parentId } }
                ordered.forEachIndexed { i, c ->
                    Row(Modifier.fillMaxWidth().pressable { nav.navigate(app.masroof.Routes.categoryEdit(c.id)) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (c.parentId != null) Spacer(Modifier.width(20.dp))
                        app.masroof.ui.IconTile(c.icon, Color(c.color), 34)
                        Spacer(Modifier.width(12.dp))
                        Text(c.label() + if (c.hidden) "  ·  " + stringResource(R.string.hidden) else "", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${rules.count { it.categoryId == c.id }}", fontSize = 12.sp, color = C.Muted)
                    }
                    if (i < ordered.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                }
            }
            SecondaryButton("+ " + stringResource(R.string.new_category), onClick = { nav.navigate(app.masroof.Routes.categoryEdit(0)) }, modifier = Modifier.padding(16.dp))
        } else {
            Text(stringResource(R.string.rules_body), fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(10.dp))
            CardBox(Modifier.padding(horizontal = 16.dp)) {
                val sorted = rules.sortedWith(compareBy({ it.source == RuleSource.BUILT_IN }, { it.pattern }))
                sorted.forEachIndexed { i, r ->
                    val cat = cats.firstOrNull { it.id == r.categoryId }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.pattern, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                            Text(
                                stringResource(
                                    when (r.source) {
                                        RuleSource.BUILT_IN -> R.string.src_builtin
                                        RuleSource.USER -> R.string.src_user
                                        RuleSource.LEARNED -> R.string.src_learned
                                    }
                                ), fontSize = 12.sp, color = C.Muted
                            )
                        }
                        if (cat != null) Pill(cat.label(), Color(cat.color).copy(alpha = 0.14f), Color(cat.color))
                        IconButton(onClick = { scope.launch { repo.dao.deleteRule(r) } }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete), tint = C.Muted)
                        }
                    }
                    if (i < sorted.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.new_category)) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, label = { Text(stringResource(R.string.category_name)) }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = name.trim()
                    if (n.isNotEmpty()) scope.launch {
                        repo.dao.insertCategory(Category(name = n, nameAr = n, color = 0xFF26357A, sort = cats.size))
                    }
                    adding = false
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
