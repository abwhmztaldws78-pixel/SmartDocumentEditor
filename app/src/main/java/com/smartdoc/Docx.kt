package com.smartdoc
import java.io.*
import java.util.zip.*
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** Text plus headings. A line starting with "# " is a heading. */
object Docx {
 private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
 private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
 private const val CT = "application/vnd.openxmlformats-officedocument.wordprocessingml"
 private const val MAX = 10_000_000

 private fun esc(s: String) = s.filter { it == '\t' || (it >= ' ' && it != '\uFFFE' && it != '\uFFFF') }
  .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

 fun write(text: String, out: OutputStream) {
  val body = text.split("\n").joinToString("") { line ->
   val h = line.startsWith("# ")
   val t = if (h) line.drop(2) else line
   val rtl = t.any { it in '\u0590'..'\u08FF' }
   val p = (if (h) "<w:pStyle w:val=\"Heading1\"/>" else "") + (if (rtl) "<w:bidi/>" else "")
   val runs = t.split("\t").joinToString("<w:tab/>") { "<w:t xml:space=\"preserve\">${esc(it)}</w:t>" }
   "<w:p><w:pPr>$p</w:pPr><w:r>${if (rtl) "<w:rPr><w:rtl/></w:rPr>" else ""}$runs</w:r></w:p>"
  }
  ZipOutputStream(out).use { z ->
   fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray()); z.closeEntry() }
   put("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"$CT.document.main+xml\"/><Override PartName=\"/word/styles.xml\" ContentType=\"$CT.styles+xml\"/></Types>")
   fun rels(type: String, target: String) = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"$R/$type\" Target=\"$target\"/></Relationships>"
   put("_rels/.rels", rels("officeDocument", "word/document.xml"))
   put("word/_rels/document.xml.rels", rels("styles", "styles.xml"))
   put("word/styles.xml", "<w:styles xmlns:w=\"$W\"><w:style w:type=\"paragraph\" w:styleId=\"Heading1\"><w:name w:val=\"heading 1\"/><w:rPr><w:b/><w:bCs/><w:sz w:val=\"32\"/><w:szCs w:val=\"32\"/></w:rPr></w:style></w:styles>")
   put("word/document.xml", "<w:document xmlns:w=\"$W\"><w:body>$body</w:body></w:document>")
  }
 }

 fun read(input: InputStream): String {
  ZipInputStream(input).use { z ->
   while (true) {
    val e = z.nextEntry ?: break
    if (e.name != "word/document.xml") continue
    val buf = ByteArrayOutputStream(); val chunk = ByteArray(8192)
    while (true) { val n = z.read(chunk); if (n < 0) break; buf.write(chunk, 0, n); require(buf.size() <= MAX) { "too large" } }
    val bytes = buf.toByteArray()
    require(!String(bytes).contains("<!DOCTYPE")) { "DTD not allowed" }
    val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val ps = f.newDocumentBuilder().parse(bytes.inputStream()).getElementsByTagNameNS(W, "p")
    return (0 until ps.length).joinToString("\n") { i ->
     val all = (ps.item(i) as Element).getElementsByTagNameNS(W, "*")
     val sb = StringBuilder()
     for (j in 0 until all.length) {
      val x = all.item(j) as Element
      when (x.localName) {
       "pStyle" -> if (x.getAttributeNS(W, "val").startsWith("Heading")) sb.insert(0, "# ")
       "t" -> sb.append(x.textContent)
       "tab" -> if ((x.parentNode as Element).localName == "r") sb.append('\t')
       "br" -> sb.append('\n')
      }
     }
     sb.toString()
    }
   }
  }
  error("Not a DOCX file")
 }
}
