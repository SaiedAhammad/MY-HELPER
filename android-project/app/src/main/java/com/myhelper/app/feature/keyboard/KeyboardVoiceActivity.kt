package com.myhelper.app.feature.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class KeyboardVoiceActivity : ComponentActivity() {
    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                MyHelperInputMethodService.queueVoiceText(spoken)
            }
        }
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val langTag = intent.getStringExtra(EXTRA_LANG_TAG).orEmpty().ifBlank { "bn-BD" }
        val recogIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, when {
                langTag.startsWith("bn") -> "বলুন, লেখা হচ্ছে…"
                langTag.startsWith("ar") -> "تحدث للكتابة…"
                else -> "Speak now…"
            })
        }
        val launched = runCatching {
            speechLauncher.launch(recogIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            Toast.makeText(
                this,
                "Install or enable Google Speech Services for voice typing",
                Toast.LENGTH_LONG
            ).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_LANG_TAG = "extra_lang_tag"
    }
}
