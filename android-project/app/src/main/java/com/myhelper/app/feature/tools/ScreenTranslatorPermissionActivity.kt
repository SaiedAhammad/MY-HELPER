package com.myhelper.app.feature.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle

class ScreenTranslatorPermissionActivity : Activity() {
    private var targetLang: String = "bn"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetLang = intent.getStringExtra(ScreenTranslatorService.EXTRA_TARGET_LANG) ?: "bn"
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(mgr.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAPTURE && resultCode == RESULT_OK && data != null) {
            val serviceIntent = Intent(this, ScreenTranslatorService::class.java).apply {
                action = ScreenTranslatorService.ACTION_START
                putExtra(ScreenTranslatorService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenTranslatorService.EXTRA_RESULT_DATA, data)
                putExtra(ScreenTranslatorService.EXTRA_TARGET_LANG, targetLang)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            }
        }
        finish()
    }

    companion object {
        private const val REQ_CAPTURE = 7102

        fun launch(context: Context, targetLang: String) {
            val i = Intent(context, ScreenTranslatorPermissionActivity::class.java).apply {
                putExtra(ScreenTranslatorService.EXTRA_TARGET_LANG, targetLang)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(i)
        }
    }
}
