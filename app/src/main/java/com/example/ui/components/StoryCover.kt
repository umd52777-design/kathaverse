package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.CoverKey
import com.example.data.StoryGenre

/**
 * Returns a crisp, opaque vertical gradient backdrop for ChatScreen with zero
 * offscreen alpha compositing (prevents blur/haze and frame drops on scroll).
 */
fun storyChatBackdropBrush(coverKey: CoverKey, baseBackground: Color, isDark: Boolean): Brush {
    val accentTop = if (isDark) {
        when (coverKey) {
            CoverKey.GRAD_ROSE -> Color(0xFF2D1626)
            CoverKey.GRAD_AMBER -> Color(0xFF2B1C14)
            CoverKey.GRAD_TEAL -> Color(0xFF12252A)
            CoverKey.GRAD_INDIGO -> Color(0xFF1A1630)
            CoverKey.ROYAL -> Color(0xFF2A1920)
            CoverKey.CYBER -> Color(0xFF10242D)
            CoverKey.MYSTERY -> Color(0xFF18202B)
            CoverKey.HERO -> Color(0xFF281B18)
        }
    } else {
        when (coverKey) {
            CoverKey.GRAD_ROSE -> Color(0xFFF6E7EC)
            CoverKey.GRAD_AMBER -> Color(0xFFF7EEE2)
            CoverKey.GRAD_TEAL -> Color(0xFFE4F1EF)
            CoverKey.GRAD_INDIGO -> Color(0xFFEAE7F5)
            CoverKey.ROYAL -> Color(0xFFF6E8E8)
            CoverKey.CYBER -> Color(0xFFE3F0F4)
            CoverKey.MYSTERY -> Color(0xFFE6ECF2)
            CoverKey.HERO -> Color(0xFFF4ECE3)
        }
    }
    return Brush.verticalGradient(colors = listOf(accentTop, baseBackground, baseBackground))
}

@Composable
fun StoryCoverArt(
    coverKey: CoverKey,
    genre: StoryGenre,
    contentDescription: String,
    modifier: Modifier = Modifier,
    showCenterIcon: Boolean = true,
    sizePx: Int = 420,
) {
    val drawableRes: Int = when (coverKey) {
        CoverKey.ROYAL -> R.drawable.img_story_royal_1798104917483
        CoverKey.CYBER -> R.drawable.img_story_cyber_1798104917781
        CoverKey.MYSTERY -> R.drawable.img_story_mystery_1798104916698
        CoverKey.HERO -> R.drawable.img_auth_hero_1798104916087
        CoverKey.GRAD_ROSE -> R.drawable.img_school_rose_real_1798138948203
        CoverKey.GRAD_AMBER -> R.drawable.img_school_amber_real_1798138949689
        CoverKey.GRAD_TEAL -> R.drawable.img_school_teal_real_1798138950426
        CoverKey.GRAD_INDIGO -> R.drawable.img_school_indigo_real_1798138948175
    }

    val context = LocalContext.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    val request = remember(context, drawableRes, sizePx) {
        ImageRequest.Builder(context)
            .data(drawableRes)
            .size(sizePx)
            .allowRgb565(true)
            .crossfade(false)
            .precision(Precision.INEXACT)
            .memoryCacheKey("cover_${drawableRes}_$sizePx")
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }
    Box(modifier = modifier) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
