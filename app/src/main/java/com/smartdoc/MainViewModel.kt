package com.smartdoc
import android.app.Application
import android.net.Uri
import android.graphics.pdf.PdfDocument
import android.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.*
import kotlinx.coroutines.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
 private val dao = Db.get(app).docs()
 val docs = dao.all()
 var open by mutableStateOf<Doc?>(null); private set
 var value by mutableStateOf(TextFieldValue()); private set
 var failed by mutableStateOf(false)
 private val past = mutableStateListOf<TextFieldValue>()
 private val future = mutableStateListOf<TextFieldValue>()
 val canUndo get() = past.isNotEmpty()
 val canRedo get() = future.isNotEmpty()

 private fun run(block: suspend () -> Unit) = viewModelScope.launch {
  try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true }
 }
 fun show(d: Doc?) { open = d; value = TextFieldValue(d?.body ?: ""); past.clear(); future.clear() }
 fun create(title: String, body: String = "") = run { val d = Doc(title = title, body = body); show(d.copy(id = dao.insert(d))) }
 fun rename(d: Doc, t: String) = run { dao.update(d.copy(title = t, updated = System.currentTimeMillis())) }
 fun duplicate(d: Doc) = run { dao.insert(d.copy(id = 0, title = d.title + " (2)", updated = System.currentTimeMillis())) }
 fun delete(d: Doc) = run { dao.delete(d) }
 private fun save() { val d = open?.copy(body = value.text, updated = System.currentTimeMillis()) ?: return; open = d; run { dao.update(d) } }
 fun edit(v: TextFieldValue) {
  val changed = v.text != value.text
  if (changed) { past.add(value); if (past.size > 100) past.removeAt(0); future.clear() }
  value = v; if (changed) save()
 }
 fun undo() { if (canUndo) { future.add(value); value = past.removeAt(past.lastIndex); save() } }
 fun redo() { if (canRedo) { past.add(value); value = future.removeAt(future.lastIndex); save() } }

 private val resolver get() = getApplication<Application>().contentResolver
 fun importDocx(uri: Uri, title: String) = run {
  val text = withContext(Dispatchers.IO) { resolver.openInputStream(uri)!!.use(Docx::read) }
  create(title, text)
 }
 fun export(uri: Uri, pdf: Boolean) { val text = value.text; run { withContext(Dispatchers.IO) {
  resolver.openOutputStream(uri, "wt")!!.use { if (pdf) writePdf(text, it) else Docx.write(text, it) }
 } } }
 private fun writePdf(text: String, out: java.io.OutputStream) {
  val pdf = PdfDocument(); var n = 0; var y = 40f
  var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create())
  for (line in text.split("\n")) {
   val h = line.startsWith("# "); val t = if (h) line.drop(2) else line
   val paint = TextPaint().apply { textSize = if (h) 20f else 12f; isFakeBoldText = h; isAntiAlias = true }
   val l = StaticLayout.Builder.obtain(t, 0, t.length, paint, 515).build()
   for (i in 0 until l.lineCount) {
    val top = l.getLineTop(i); val height = l.getLineBottom(i) - top
    if (y + height > 802) { pdf.finishPage(page); page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create()); y = 40f }
    val c = page.canvas; c.save(); c.translate(40f, y - top); c.clipRect(0, top, 515, top + height); l.draw(c); c.restore()
    y += height
   }
  }
  pdf.finishPage(page); try { pdf.writeTo(out) } finally { pdf.close() }
 }
}
