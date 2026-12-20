package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// --- Burgundy Red + Luxury Gold Brand System ---
val BurgundyAbyss = Color(0xFF190208)
val BurgundyDeep = Color(0xFF2B050F)
val BurgundyDark = Color(0xFF3E0715)
val BurgundyWine = Color(0xFF560A1E)
val BurgundyRich = Color(0xFF700E26)
val BurgundyCrimson = Color(0xFF93122E)
val BurgundyGlow = Color(0xFFB51B3A)

val GoldBright = Color(0xFFFFDF8E)
val GoldLight = Color(0xFFF6C65B)
val GoldMetallic = Color(0xFFDDA236)
val GoldDeep = Color(0xFFA97115)
val GoldBronze = Color(0xFF7D4E09)

val IvoryBg = Color(0xFFFFF8F2)
val IvoryWarm = Color(0xFFFCEEE4)
val BlushSoft = Color(0xFFF9E1D6)
val PureWhite = Color(0xFFFFFFFF)
val WarmCharcoal = Color(0xFF2B0D14)
val MutedWine = Color(0xFF7C4D57)
val CreamText = Color(0xFFFFF6EA)
val SoftCreamText = Color(0xFFE7CFC7)

// --- Vibrant Tool Icon Tile Colors (Matching Approved Reference) ---
val TileCompressTop = Color(0xFFF03B34)
val TileCompressBot = Color(0xFFB90D18)

val TileMergeTop = Color(0xFFA94BF7)
val TileMergeBot = Color(0xFF6B1BB8)

val TileSplitTop = Color(0xFF3A8BFF)
val TileSplitBot = Color(0xFF124AD1)

val TileResizeTop = Color(0xFFFF8C26)
val TileResizeBot = Color(0xFFD94B0A)

val TileImgToPdfTop = Color(0xFF2DD85C)
val TileImgToPdfBot = Color(0xFF0A8F32)

val TilePdfToImgTop = Color(0xFF3D7BFF)
val TilePdfToImgBot = Color(0xFF173EC7)

val TileEditTop = Color(0xFFFF2F87)
val TileEditBot = Color(0xFFB80A52)

val TileScanTop = Color(0xFFA855F7)
val TileScanBot = Color(0xFF6321BE)

val TileProtectTop = Color(0xFFE58A1E)
val TileProtectBot = Color(0xFF914306)

val TileUnlockTop = Color(0xFFFF982E)
val TileUnlockBot = Color(0xFFC95A0A)

val TileSignTop = Color(0xFF3582FF)
val TileSignBot = Color(0xFF1241B5)

val TileMoreTop = Color(0xFF8C7BD6)
val TileMoreBot = Color(0xFF4D3F92)

// Semantic Stats Icon Colors
val StatGold = Color(0xFFFFCE52)
val StatCrimson = Color(0xFFD6324B)
val StatCloudBlue = Color(0xFF1E9BFF)
val StatSuccess = Color(0xFF22C55E)
val StatError = Color(0xFFEF4444)

// Luxury Brushes
val GoldGradientBrush = Brush.linearGradient(
    colors = listOf(GoldBright, GoldLight, GoldMetallic, GoldDeep)
)

val BannerGradientBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF420616), Color(0xFF7B0E2A), Color(0xFF560A1E))
)

val ActiveNavPillDarkBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF8B1633), Color(0xFF4C0A1B))
)

val ActiveNavPillLightBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFFAA193A), Color(0xFF6E0C22))
)
