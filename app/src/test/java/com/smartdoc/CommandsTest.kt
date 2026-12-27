package com.smartdoc
import org.junit.Assert.assertEquals
import org.junit.Test
class CommandsTest {
 private fun check(said: String, text: String, want: String) = assertEquals(want, Commands.run(said, text, text.length).text)
 @Test fun edits() {
  check("استبدل محمد بأحمد.", "جاء محمد ومحمدان", "جاء أحمد ومحمدان")
  check("احذف آخر كلمة", "واحد اثنان", "واحد")
  check("عنوان", "مقدمة\nالفصل", "مقدمة\n# الفصل")
 }
}
