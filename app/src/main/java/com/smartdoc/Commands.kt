package com.smartdoc

/** Rule-based Arabic command engine (not an AI model). */
data class Result(val text: String, val cursor: Int, val action: Action = Action.EDIT)
enum class Action { EDIT, UNDO, REDO, READ, UNKNOWN }

object Commands {
 private const val PART = "[\\p{L}\\p{M}\\p{N}]"
 private val replace = listOf("(.+) بكلمة (.+)", "(.+) (?:إلى|الى) (.+)", "(.+?) ب(?:ـ| )?(.+)")
  .map { Regex("^(?:استبدل|بدل|غير|غيّر) (?:كلمة )?$it$") }

 private fun whole(w: String) = Regex("(?<!$PART)${Regex.escape(w)}(?!$PART)")

 fun run(said: String, text: String, cursor: Int): Result {
  val c = said.trim().trimEnd('.', '،', '؟', '!').replace(Regex("\\s+"), " ")
  val at = cursor.coerceIn(0, text.length)
  fun edit(t: String, pos: Int = t.length) = Result(t, pos.coerceIn(0, t.length))
  val unknown = Result(text, at, Action.UNKNOWN)
  val start = text.lastIndexOf('\n', at - 1).let { if (at == 0) 0 else it + 1 }
  when {
   c == "تراجع" -> return Result(text, at, Action.UNDO)
   c in listOf("أعد", "اعد", "إعادة") -> return Result(text, at, Action.REDO)
   c.matches(Regex("[اإ]قر[أا]( المستند| النص)?")) -> return Result(text, at, Action.READ)
   c == "سطر جديد" -> return edit(text.substring(0, at) + "\n" + text.substring(at), at + 1)
   c.matches(Regex("(اجعله |اجعل السطر )?عنوان(اً|ا)?")) ->
    return if (text.startsWith("# ", start)) unknown else edit(text.substring(0, start) + "# " + text.substring(start), at + 2)
   c.matches(Regex("[أا]زل العنوان")) ->
    return if (text.startsWith("# ", start)) edit(text.removeRange(start, start + 2), at - 2) else unknown
   c.matches(Regex("(احذف|امسح) [آا]خر كلمة")) -> {
    val t = text.trimEnd()
    return if (t.isEmpty()) unknown else edit(t.dropLastWhile { !it.isWhitespace() }.trimEnd())
   }
   c.matches(Regex("(احذف|امسح) [آا]خر سطر")) ->
    return if (text.isEmpty()) unknown else edit(text.trimEnd('\n').substringBeforeLast('\n', ""))
  }
  for (r in replace) {
   val m = r.find(c) ?: continue
   val (old, new) = m.destructured
   if (whole(old).containsMatchIn(text)) return edit(whole(old).replace(text) { new })
  }
  Regex("^(?:احذف|امسح) (?:كلمة )?(.+)$").find(c)?.let {
   val old = it.groupValues[1]
   if (whole(old).containsMatchIn(text)) return edit(whole(old).replace(text, "").replace(Regex(" {2,}"), " "))
  }
  return unknown
 }

 fun dictate(said: String, text: String, from: Int, to: Int): Result {
  val a = text.substring(0, from)
  val piece = (if (a.isEmpty() || a.last().isWhitespace()) "" else " ") + said
  return Result(a + piece + text.substring(to), from + piece.length)
 }
}
