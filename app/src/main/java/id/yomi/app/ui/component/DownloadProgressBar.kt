// path: app/src/main/java/id/yomi/app/ui/component/DownloadProgressBar.kt
package id.yomi.app.ui.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.ui.downloads.ProgressStyle
import id.yomi.app.ui.theme.LocalYomiExtras
import id.yomi.app.ui.theme.YomiTheme

/**
 * Bar progres unduhan: gradasi biru ke ungu (mengunduh), hijau (selesai), kuning (dijeda),
 * abu-abu berdenyut (antre), merah (gagal), dan gradasi berdenyut penuh saat menggabungkan (HLS).
 */
@Composable
fun DownloadProgressBar(
    fraction: Float,
    style: ProgressStyle,
    modifier: Modifier = Modifier,
) {
    val extras = LocalYomiExtras.current
    val colors = MaterialTheme.colorScheme
    val pulse by rememberInfiniteTransition(label = "downloadPulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "pulse",
    )
    val brush: Brush = when (style) {
        ProgressStyle.DOWNLOADING, ProgressStyle.MERGING -> Brush.horizontalGradient(listOf(extras.gradientStart, extras.gradientEnd))
        ProgressStyle.COMPLETED -> SolidColor(extras.success)
        ProgressStyle.PAUSED -> SolidColor(extras.warning)
        ProgressStyle.QUEUED -> SolidColor(extras.queued)
        ProgressStyle.FAILED -> SolidColor(colors.error)
    }
    val shown = when (style) {
        ProgressStyle.MERGING, ProgressStyle.QUEUED, ProgressStyle.COMPLETED -> 1f
        else -> fraction.coerceIn(0f, 1f)
    }
    val alpha = if (style == ProgressStyle.MERGING || style == ProgressStyle.QUEUED) pulse else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surfaceVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(shown)
                .fillMaxHeight()
                .alpha(alpha)
                .background(brush),
        )
    }
}

@Preview(showBackground = true, name = "Semua gaya")
@Composable
private fun DownloadProgressBarPreview() {
    YomiTheme(display = DisplaySettings()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProgressStyle.entries.forEach { DownloadProgressBar(fraction = 0.6f, style = it) }
        }
    }
}
