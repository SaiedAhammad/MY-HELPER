package com.myhelper.app.feature.tools

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class PhotoPreset(val id: String, val label: String, val w: Int, val h: Int)

private val PHOTO_PRESETS = listOf(
    PhotoPreset("bd_pp", "BD Passport (45×55)", 450, 550),
    PhotoPreset("us_visa", "US Visa (2×2 in)", 600, 600),
    PhotoPreset("stamp", "Stamp (20×25)", 240, 300)
)

private val BG_SWATCHES = listOf(
    AndroidColor.WHITE,
    AndroidColor.rgb(219, 234, 254),
    AndroidColor.rgb(37, 99, 235),
    AndroidColor.rgb(185, 28, 28)
)

private fun renderPassportBitmap(
    source: Bitmap,
    targetW: Int,
    targetH: Int,
    bgColor: Int,
    tolerance: Int
): Bitmap {
    // Center crop to target aspect ratio
    val srcRatio = source.width.toFloat() / source.height
    val dstRatio = targetW.toFloat() / targetH
    val cropRect = if (srcRatio > dstRatio) {
        val w = (source.height * dstRatio).toInt()
        val x = (source.width - w) / 2
        Rect(x, 0, x + w, source.height)
    } else {
        val h = (source.width / dstRatio).toInt()
        val y = (source.height - h) / 2
        Rect(0, y, source.width, y + h)
    }

    val scaled = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val c = Canvas(scaled)
    c.drawColor(bgColor)
    c.drawBitmap(source, cropRect, Rect(0, 0, targetW, targetH), Paint(Paint.FILTER_BITMAP_FLAG))

    if (tolerance <= 0) return scaled

    val pixels = IntArray(targetW * targetH)
    scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
    val keyR = (AndroidColor.red(pixels[2]) + AndroidColor.red(pixels[targetW - 3])) / 2
    val keyG = (AndroidColor.green(pixels[2]) + AndroidColor.green(pixels[targetW - 3])) / 2
    val keyB = (AndroidColor.blue(pixels[2]) + AndroidColor.blue(pixels[targetW - 3])) / 2

    for (i in pixels.indices) {
        val p = pixels[i]
        val dr = abs(AndroidColor.red(p) - keyR)
        val dg = abs(AndroidColor.green(p) - keyG)
        val db = abs(AndroidColor.blue(p) - keyB)
        if (dr + dg + db < tolerance * 3) {
            pixels[i] = bgColor
        }
    }
    scaled.setPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
    return scaled
}

private fun savePhotoSheet(photo: Bitmap, isSheet: Boolean): File {
    val dir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "MyHelper"
    ).apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outFile = File(dir, if (isSheet) "Passport_A4_Sheet_$stamp.png" else "Passport_$stamp.png")

    val exportBmp = if (!isSheet) photo else {
        val sheet = Bitmap.createBitmap(1600, 2200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(AndroidColor.WHITE)
        val gap = 48
        val startX = (1600 - (photo.width * 3 + gap * 2)) / 2
        val startY = 80
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                val x = startX + c * (photo.width + gap)
                val y = startY + r * (photo.height + gap)
                canvas.drawBitmap(photo, x.toFloat(), y.toFloat(), null)
            }
        }
        sheet
    }
    FileOutputStream(outFile).use { exportBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return outFile
}

@Composable
fun PassportPhotoToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var presetIdx by remember { mutableIntStateOf(0) }
    var bgColor by remember { mutableIntStateOf(BG_SWATCHES[1]) }
    var tolerance by remember { mutableFloatStateOf(32f) }
    var lastFile by remember { mutableStateOf<File?>(null) }

    val preset = PHOTO_PRESETS[presetIdx]

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bmp != null) {
                sourceBitmap = bmp
                lastFile = null
            }
        }
    }

    val rendered = remember(sourceBitmap, presetIdx, bgColor, tolerance) {
        sourceBitmap?.let { renderPassportBitmap(it, preset.w, preset.h, bgColor, tolerance.toInt()) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBn) "ব্যাকগ্রাউন্ড বদলে পাসপোর্ট, ভিসা বা স্ট্যাম্প সাইজের ছবি এবং A4 প্রিন্ট শিট তৈরি করুন।"
            else "Replace photo backgrounds and export Passport, Visa, or Stamp photos and 9-copy A4 sheets.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = { picker.launch("image/*") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isBn) "ছবি বাছুন" else "Pick Portrait Photo")
        }

        if (rendered != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = rendered.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .height(250.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PHOTO_PRESETS.forEachIndexed { idx, p ->
                    FilterChip(
                        selected = presetIdx == idx,
                        onClick = { presetIdx = idx },
                        label = { Text(p.label, fontSize = 10.sp) }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (isBn) "ব্যাকগ্রাউন্ড:" else "BG Color:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                BG_SWATCHES.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(swatch))
                            .border(
                                width = if (bgColor == swatch) 3.dp else 1.dp,
                                color = if (bgColor == swatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { bgColor = swatch }
                    )
                }
            }

            Text(
                if (isBn) "ব্যাকগ্রাউন্ড রিমুভ সেনসিটিভিটি: ${tolerance.toInt()}" else "BG Removal Sensitivity: ${tolerance.toInt()}",
                fontSize = 12.sp
            )
            Slider(value = tolerance, onValueChange = { tolerance = it }, valueRange = 0f..90f)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val f = savePhotoSheet(rendered, isSheet = false)
                        lastFile = f
                        Toast.makeText(context, "Saved: Downloads/MyHelper/${f.name}", Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "১ কপি সেভ" else "Save Single")
                }
                OutlinedButton(
                    onClick = {
                        val f = savePhotoSheet(rendered, isSheet = true)
                        lastFile = f
                        Toast.makeText(context, "Saved Sheet: Downloads/MyHelper/${f.name}", Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.GridOn, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "৯ কপি A4" else "9-Copy A4")
                }
            }

            lastFile?.let { f ->
                OutlinedButton(
                    onClick = {
                        val u = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, u)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(i, f.name))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "শেয়ার করুন" else "Share Photo")
                }
            }
        }
    }
}
