@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.smartdoc
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.appcompat.app.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : AppCompatActivity() {
 override fun onCreate(b: Bundle?) {
  super.onCreate(b)
  setContent {
   AppTheme {
    val vm: MainViewModel = viewModel()
    if (vm.open == null) Home(vm) else Editor(vm)
    if (vm.failed) AlertDialog({ vm.failed = false }, { Btn(R.string.ok) { vm.failed = false } }, text = { Text(s(R.string.error)) })
   }
  }
 }
}

@Composable fun AppTheme(content: @Composable () -> Unit) {
 val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFAFC3FF), secondary = Color(0xFFFFC46B), background = Color(0xFF10131C), surface = Color(0xFF191D29))
 else lightColorScheme(primary = Color(0xFF2B4C9B), secondary = Color(0xFF8A5300), background = Color(0xFFF2F4FA), surface = Color.White)
 MaterialTheme(colors, content = content)
}

@Composable fun Menu(items: List<Pair<Int, () -> Unit>>) {
 var open by remember { mutableStateOf(false) }
 Box {
  IconButton({ open = true }) { Icon(Icons.Filled.MoreVert, s(R.string.more)) }
  DropdownMenu(open, { open = false }) {
   items.forEach { (label, action) -> DropdownMenuItem({ Text(s(label)) }, { open = false; action() }) }
  }
 }
}

@Composable fun Btn(id: Int, enabled: Boolean = true, onClick: () -> Unit) = TextButton(onClick, enabled = enabled) { Text(s(id)) }

@Composable fun Home(vm: MainViewModel) {
 val docs by vm.docs.collectAsState(emptyList())
 var q by remember { mutableStateOf("") }
 var byName by remember { mutableStateOf(false) }
 var renaming by remember { mutableStateOf<Doc?>(null) }
 var deleting by remember { mutableStateOf<Doc?>(null) }
 val name = s(R.string.new_doc)
 val pick = rememberLauncherForActivityResult(OpenDocument()) { it?.let { u -> vm.importDocx(u, "DOCX") } }
 val shown = docs.filter { it.title.contains(q, true) || it.body.contains(q, true) }.let { l -> if (byName) l.sortedBy { it.title } else l }
 Scaffold(
  topBar = { TopAppBar({ Text(s(R.string.app)) }, actions = { Menu(listOf(
   R.string.import_docx to { pick.launch(arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) },
   R.string.sort to { byName = !byName },
   R.string.lang to {
    val ar = java.util.Locale.getDefault().language == "ar"
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (ar) "en" else "ar"))
   })) }) },
  floatingActionButton = { ExtendedFloatingActionButton(text = { Text(s(R.string.new_doc)) }, icon = { Icon(Icons.Filled.Add, null) }, onClick = { vm.create(name) }) }
 ) { pad ->
  Column(Modifier.padding(pad).padding(horizontal = 16.dp)) {
   OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp), leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text(s(R.string.find_docs)) })
   if (docs.isEmpty()) Text(s(R.string.empty), Modifier.padding(32.dp), style = MaterialTheme.typography.headlineSmall)
   LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    items(shown, key = { it.id }) { d ->
     Card({ vm.show(d) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
      Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
       Column(Modifier.weight(1f)) {
        Text(d.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(d.body.take(80), maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
       }
       Menu(listOf(R.string.rename to { renaming = d }, R.string.copy to { vm.duplicate(d) }, R.string.delete to { deleting = d }))
      }
     }
    }
   }
  }
 }
 renaming?.let { d ->
  var t by remember(d) { mutableStateOf(d.title) }
  AlertDialog({ renaming = null }, { Btn(R.string.ok, t.isNotBlank()) { vm.rename(d, t); renaming = null } },
   dismissButton = { Btn(R.string.cancel) { renaming = null } }, text = { OutlinedTextField(t, { t = it }) })
 }
 deleting?.let { d ->
  AlertDialog({ deleting = null }, { Btn(R.string.delete) { vm.delete(d); deleting = null } },
   dismissButton = { Btn(R.string.cancel) { deleting = null } }, text = { Text(d.title) })
 }
}

@Composable fun Editor(vm: MainViewModel) {
 val ctx = LocalContext.current
 var q by remember { mutableStateOf("") }
 val pdf = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { it?.let { u -> vm.export(u, true) } }
 val docx = rememberLauncherForActivityResult(CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { it?.let { u -> vm.export(u, false) } }
 val focus = remember { androidx.compose.ui.focus.FocusRequester() }
 BackHandler { vm.show(null) }
 Scaffold(
  Modifier.imePadding(),
  topBar = { TopAppBar({ Text(vm.open?.title ?: "", maxLines = 1) },
   navigationIcon = { IconButton({ vm.show(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back)) } },
   actions = { Menu(listOf(
    R.string.export_pdf to { pdf.launch("${vm.open?.title}.pdf") },
    R.string.export_docx to { docx.launch("${vm.open?.title}.docx") },
    R.string.share to { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.value.text), null)) })) }) },
  bottomBar = { Surface(tonalElevation = 3.dp) { Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)) { VoiceBar(vm) } } }
 ) { pad ->
  Column(Modifier.padding(pad).padding(horizontal = 12.dp)) {
   Row(verticalAlignment = Alignment.CenterVertically) {
    Btn(R.string.undo, vm.canUndo) { vm.undo() }
    Btn(R.string.redo, vm.canRedo) { vm.redo() }
   }
   OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(s(R.string.find)) },
    trailingIcon = { IconButton({
     if (q.isNotEmpty()) {
      var i = vm.value.text.indexOf(q, vm.value.selection.max, true)
      if (i < 0) i = vm.value.text.indexOf(q, 0, true)
      if (i >= 0) { vm.edit(vm.value.copy(selection = TextRange(i, i + q.length))); focus.requestFocus() }
     }
    }) { Icon(Icons.Filled.Search, s(R.string.search)) } })
   TextField(vm.value, vm::edit, Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp).focusRequester(focus),
    shape = RoundedCornerShape(8.dp), textStyle = TextStyle(fontSize = 18.sp, lineHeight = 30.sp, textDirection = TextDirection.Content),
    colors = TextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
  }
 }
}
