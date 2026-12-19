package de.meinestunden.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.meinestunden.app.R

val BrandBlue = Color(0xFF013296)

@Composable
fun BrandLogo(
    modifier: Modifier = Modifier,
    height: Dp = 36.dp
) {
    val isDark = isSystemInDarkTheme()
    val tintColor = if (isDark) Color.White else BrandBlue
    Image(
        painter = painterResource(id = R.drawable.logo_wordmark_white),
        contentDescription = "MeineStunden",
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(tintColor),
        modifier = modifier.height(height)
    )
}

@Composable
fun AppIconBadge(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(BrandBlue),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.launcher_art),
            contentDescription = "App Icon",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp), // ~10% padding
            colorFilter = ColorFilter.tint(Color.White)
        )
    }
}
