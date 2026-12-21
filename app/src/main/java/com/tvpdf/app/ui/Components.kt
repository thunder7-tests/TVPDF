package com.tvpdf.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import com.tvpdf.app.R
import java.util.Locale

fun Long.fmtSize(): String = when {
    this <= 0 -> ""
    this < 1024 * 1024 -> "${this / 1024} KB"
    else -> String.format(Locale.US, "%.1f MB", this / 1048576.0)
}

@Composable
fun TvButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ButtonDefaults.colors(
            containerColor = if (selected) Accent.copy(alpha = 0.3f) else Surface2,
            contentColor = TextMain,
            focusedContainerColor = Accent,
            focusedContentColor = Color.White
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.08f),
        border = ButtonDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White)))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun TvCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(RoundedCornerShape(14.dp)),
        colors = CardDefaults.colors(
            containerColor = Surface1,
            contentColor = TextMain,
            focusedContainerColor = Surface2,
            focusedContentColor = Color.White
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f),
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Accent))),
        content = content
    )
}

@Composable
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    onDone: () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .border(3.dp, if (focused) Accent else Color.Transparent, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus },
            singleLine = true,
            textStyle = TextStyle(color = TextMain, fontSize = 20.sp),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onDone() }, onDone = { onDone() }, onGo = { onDone() })
        )
        if (value.isEmpty()) Text(hint, color = TextDim, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Returns a function that launches the system voice recognizer and delivers the first result. */
@Composable
fun rememberVoiceInput(onText: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onText)
        }
    }
    return {
        try {
            launcher.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            )
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "Voice input isn't available on this TV", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun LogoMark(size: Dp) {
    Box(Modifier.size(size)) {
        Image(painterResource(R.drawable.ic_logo_tile), null, Modifier.fillMaxSize())
        Image(painterResource(R.drawable.ic_logo_fg), null, Modifier.fillMaxSize())
    }
}

@Composable
fun Wordmark() {
    Row {
        Text("TV", color = TextMain, style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold))
        Text("PDF", color = Accent, style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold))
    }
}

@Composable
fun PdfTile(modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Surface2), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Default.PictureAsPdf, null,
            Modifier.size(44.dp), tint = Accent
        )
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.height(8.dp).clip(RoundedCornerShape(4.dp)).background(Surface2)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(Accent))
    }
}
