package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.CoverKey
import com.example.data.StoryGenre

private val RoseGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF5A1838), Color(0xFFB34B6E), Color(0xFF1F1024))
)
private val AmberGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF4A2410), Color(0xFFD08336), Color(0xFF1B1221))
)
private val TealGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF0D3944), Color(0xFF2B8D86), Color(0xFF121627))
)
private val IndigoGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF23184A), Color(0xFF6B59A3), Color(0xFF100C1F))
)

// Cached subtle sheen overlay (replaces expensive per-card Canvas circles/lines)
private val TopSheenBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.14f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.18f),
    )
)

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
) {
    val drawableRes: Int? = when (coverKey) {
        CoverKey.ROYAL -> R.drawable.img_story_royal_1798104917483
        CoverKey.CYBER -> R.drawable.img_story_cyber_1798104917781
        CoverKey.MYSTERY -> R.drawable.img_story_mystery_1798104916698
        CoverKey.HERO -> R.drawable.img_auth_hero_1798104916087
        CoverKey.GRAD_AMBER,
        CoverKey.GRAD_ROSE,
        CoverKey.GRAD_TEAL,
        CoverKey.GRAD_INDIGO,
        -> null
    }

    if (drawableRes != null) {
        val context = LocalContext.current
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(drawableRes)
        } else {
            null
        }
        val request = remember(context, drawableRes) {
            ImageRequest.Builder(context)
                .data(drawableRes)
                .size(640)
                .crossfade(false)
                .precision(Precision.INEXACT)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = modifier,
        )
    } else {
        val gradient = remember(coverKey) {
            when (coverKey) {
                CoverKey.GRAD_ROSE -> RoseGradient
                CoverKey.GRAD_AMBER -> AmberGradient
                CoverKey.GRAD_TEAL -> TealGradient
                CoverKey.GRAD_INDIGO -> IndigoGradient
                else -> RoseGradient
            }
        }
        val icon = when (genre) {
            StoryGenre.SCHOOL_LOVE -> if (coverKey == CoverKey.GRAD_TEAL) Icons.Rounded.MusicNote else Icons.Rounded.School
            StoryGenre.ROMANCE -> Icons.Rounded.Favorite
            StoryGenre.FANTASY -> Icons.Rounded.AutoAwesome
            StoryGenre.MYSTERY -> Icons.Rounded.WaterDrop
            else -> Icons.Rounded.MenuBook
        }
        Box(
            modifier = modifier.background(gradient),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.fillMaxSize().background(TopSheenBrush))
            if (showCenterIcon) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color(0xFFFFF4E6),
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}
