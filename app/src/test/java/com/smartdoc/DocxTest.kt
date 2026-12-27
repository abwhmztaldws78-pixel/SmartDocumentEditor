package com.smartdoc
import org.junit.Assert.*
import org.junit.Test
import java.io.*
class DocxTest {
 @Test fun roundTrip() {
  val t = "# عنوان\nمرحبا <&> Hello\n\nعمود\tآخر"
  val o = ByteArrayOutputStream(); Docx.write(t, o)
  assertEquals(t, Docx.read(o.toByteArray().inputStream()))
 }
 @Test(expected = IllegalStateException::class) fun rejectsGarbage() { Docx.read("x".byteInputStream()) }
}
