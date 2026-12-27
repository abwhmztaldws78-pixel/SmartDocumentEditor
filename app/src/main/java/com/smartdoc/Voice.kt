package com.smartdoc
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.*
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import java.util.Locale

/** On-device speech only: never falls back to a network recognizer. */
@Composable fun VoiceBar(vm: MainViewModel) {
 val ctx = LocalContext.current
 var message by remember { mutableStateOf<Int?>(null) }
 var code by remember { mutableStateOf(0) }
 var heard by remember { mutableStateOf("") }
 var command by remember { mutableStateOf(false) }
 var listening by remember { mutableStateOf(false) }
 val arabic = Locale.getDefault().language == "ar"
 var ready by remember { mutableStateOf(false) }
 val tts = remember { TextToSpeech(ctx) { ready = it == TextToSpeech.SUCCESS } }
 val stt = remember {
  if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx) else null
 }
 DisposableEffect(Unit) { onDispose { stt?.destroy(); tts.shutdown() } }

 fun speak(s: String) {
  val voice = if (ready) tts.voices?.firstOrNull { it.locale.language == (if (arabic) "ar" else "en") && !it.isNetworkConnectionRequired } else null
  if (voice == null) { message = R.string.no_voice; return }
  tts.voice = voice
  s.chunked(3000).forEach { tts.speak(it, TextToSpeech.QUEUE_ADD, null, "doc") }
 }
 fun apply(said: String) {
  heard = said
  val v = vm.value
  val r = if (command) Commands.run(said, v.text, v.selection.max) else Commands.dictate(said, v.text, v.selection.min, v.selection.max)
  when (r.action) {
   Action.UNDO -> vm.undo()
   Action.REDO -> vm.redo()
   Action.READ -> speak(v.text)
   Action.UNKNOWN -> message = R.string.not_understood
   Action.EDIT -> vm.edit(TextFieldValue(r.text, TextRange(r.cursor)))
  }
 }
 fun listen() {
  if (stt == null) { message = R.string.no_stt; return }
  tts.stop(); message = null; code = 0
  val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (arabic) "ar-SA" else "en-US")
  stt.setRecognitionListener(object : RecognitionListener {
   override fun onResults(b: Bundle) { listening = false; b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(::apply) }
   override fun onError(error: Int) {
    listening = false; message = R.string.stt_error; code = error
    // 12 = language not supported, 13 = language not downloaded
    if (Build.VERSION.SDK_INT >= 33 && (error == 12 || error == 13)) stt.triggerModelDownload(request)
   }
   override fun onReadyForSpeech(p: Bundle?) {}
   override fun onBeginningOfSpeech() {}
   override fun onRmsChanged(r: Float) {}
   override fun onBufferReceived(b: ByteArray?) {}
   override fun onEndOfSpeech() {}
   override fun onPartialResults(b: Bundle?) {}
   override fun onEvent(t: Int, b: Bundle?) {}
  })
  listening = true
  stt.startListening(request)
 }
 val permission = rememberLauncherForActivityResult(RequestPermission()) { if (it) listen() else message = R.string.no_mic }
 fun start(asCommand: Boolean) { command = asCommand; permission.launch(Manifest.permission.RECORD_AUDIO) }

 Column {
  Row {
   Button({ start(false) }, enabled = !listening) { Text(stringResource(R.string.dictate)) }
   OutlinedButton({ start(true) }, enabled = !listening) { Text(stringResource(R.string.command)) }
  }
  if (listening) Text(stringResource(R.string.listening))
  if (heard.isNotEmpty()) Text(heard)
  message?.let { Text(stringResource(it) + if (code > 0) " ($code)" else "", color = MaterialTheme.colorScheme.error) }
 }
}
