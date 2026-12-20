package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.BottomTab
import com.example.core.model.PdfOperationResult
import com.example.core.model.PdfToolId
import com.example.core.storage.LocalStorageManager
import com.example.ui.theme.*

/**
 * Full-bleed luxury Burgundy Red + Metallic Gold background replicating the approved reference
 * in both Dark Mode and Light Mode.
 */
@Composable
fun LuxuryAppBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val lc = LocalLuxuryColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(lc.bgTop, lc.bgMid, lc.bgBottom)
                )
            )
    ) {
        // Ambient crimson glow + flowing gold ribbons (top & bottom corners)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft radial crimson/gold aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(lc.ambientGlow, Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.14f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.5f, h * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(lc.ambientGlow.copy(alpha = lc.ambientGlow.alpha * 0.7f), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.52f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.85f, h * 0.52f)
            )

            // Top-left flowing metallic gold swoosh ribbon
            val topLeftPath = Path().apply {
                moveTo(0f, h * 0.10f)
                cubicTo(w * 0.14f, h * 0.155f, w * 0.30f, h * 0.15f, w * 0.45f, h * 0.17f)
                lineTo(0f, h * 0.175f)
                close()
            }
            drawPath(
                path = topLeftPath,
                brush = Brush.linearGradient(
                    colors = if (lc.isDark) {
                        listOf(GoldBright.copy(0.60f), GoldMetallic.copy(0.32f), Color.Transparent)
                    } else {
                        listOf(GoldLight.copy(0.75f), GoldMetallic.copy(0.45f), Color.Transparent)
                    }
                )
            )

            // Top-right flowing metallic gold swoosh ribbon
            val topRightPath = Path().apply {
                moveTo(w, h * 0.085f)
                cubicTo(w * 0.84f, h * 0.15f, w * 0.68f, h * 0.16f, w * 0.52f, h * 0.175f)
                lineTo(w, h * 0.175f)
                close()
            }
            drawPath(
                path = topRightPath,
                brush = Brush.linearGradient(
                    colors = if (lc.isDark) {
                        listOf(Color.Transparent, GoldMetallic.copy(0.35f), GoldBright.copy(0.68f))
                    } else {
                        listOf(Color.Transparent, GoldMetallic.copy(0.42f), GoldLight.copy(0.78f))
                    }
                )
            )

            // Subtle crisp gold highlight line under header swoosh
            val highlightStroke = Path().apply {
                moveTo(0f, h * 0.148f)
                quadraticTo(w * 0.5f, h * 0.185f, w, h * 0.142f)
            }
            drawPath(
                path = highlightStroke,
                brush = Brush.horizontalGradient(
                    colors = listOf(GoldBright.copy(0.7f), Color.Transparent, GoldBright.copy(0.7f))
                ),
                style = Stroke(width = 2.2f)
            )

            // Bottom gold corner sweep behind navigation bar
            val bottomGlow = Path().apply {
                moveTo(0f, h * 0.83f)
                cubicTo(w * 0.25f, h * 0.89f, w * 0.72f, h * 0.86f, w, h * 0.81f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = bottomGlow,
                brush = Brush.linearGradient(
                    colors = if (lc.isDark) {
                        listOf(GoldMetallic.copy(0.26f), BurgundyCrimson.copy(0.28f), GoldBright.copy(0.38f))
                    } else {
                        listOf(GoldLight.copy(0.38f), BlushSoft.copy(0.45f), GoldLight.copy(0.42f))
                    }
                )
            )
        }
        content()
    }
}

@Composable
fun GoldenCrownGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 48.dp, height = 18.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.88f)
            lineTo(w * 0.06f, h * 0.30f)
            lineTo(w * 0.30f, h * 0.56f)
            lineTo(w * 0.50f, h * 0.12f)
            lineTo(w * 0.70f, h * 0.56f)
            lineTo(w * 0.94f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.88f)
            close()
        }
        drawPath(path = path, brush = GoldGradientBrush)
        drawCircle(GoldBright, radius = 2.6.dp.toPx(), center = Offset(w * 0.50f, h * 0.08f))
        drawCircle(GoldBright, radius = 2.dp.toPx(), center = Offset(w * 0.06f, h * 0.25f))
        drawCircle(GoldBright, radius = 2.dp.toPx(), center = Offset(w * 0.94f, h * 0.25f))
    }
}

@Composable
fun BrandLogoMark(size: Dp = 48.dp) {
    val lc = LocalLuxuryColors.current
    Box(
        modifier = Modifier
            .size(size)
            .shadow(8.dp, RoundedCornerShape(12.dp), ambientColor = GoldMetallic)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = if (lc.isDark) GoldLight.copy(0.6f) else GoldMetallic.copy(0.55f),
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_launcher_pdf),
            contentDescription = "MS PDF TOOLBOX PRO Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun BrandTitleBlock(modifier: Modifier = Modifier) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GoldenCrownGraphic(modifier = Modifier.offset(y = 2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = s.appTitleMs,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                color = if (lc.isDark) CreamText else Color(0xFF420614),
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = s.appTitlePdf,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                color = if (lc.isDark) GoldLight else Color(0xFF9E112D),
                letterSpacing = 0.5.sp
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = s.appTitleToolbox,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (lc.isDark) CreamText else Color(0xFF2B0710),
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (lc.isDark) GoldGradientBrush
                        else Brush.horizontalGradient(listOf(Color(0xFFB5540E), Color(0xFF7D3205)))
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = s.proBadge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = lc.proPillText,
                    letterSpacing = 0.5.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(1.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = s.developedBy,
                fontSize = 10.sp,
                color = lc.secondaryText
            )
            Text(
                text = s.developerName,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (lc.isDark) GoldLight else Color(0xFF7E0B22),
                letterSpacing = 0.5.sp
            )
        }
    }
}

fun toolIconFor(tool: PdfToolId): ImageVector = when (tool) {
    PdfToolId.COMPRESS -> Icons.Filled.Compress
    PdfToolId.MERGE -> Icons.Filled.MergeType
    PdfToolId.SPLIT -> Icons.Filled.CallSplit
    PdfToolId.RESIZE -> Icons.Filled.OpenInFull
    PdfToolId.IMAGE_TO_PDF -> Icons.Filled.Image
    PdfToolId.PDF_TO_IMAGE -> Icons.Filled.PhotoLibrary
    PdfToolId.EDIT -> Icons.Filled.Edit
    PdfToolId.SCAN -> Icons.Filled.DocumentScanner
    PdfToolId.PROTECT -> Icons.Filled.Lock
    PdfToolId.UNLOCK -> Icons.Filled.LockOpen
    PdfToolId.SIGN -> Icons.Filled.Draw
    PdfToolId.MORE -> Icons.Filled.GridView
    PdfToolId.ORGANIZE_PAGES -> Icons.Filled.Reorder
    PdfToolId.ROTATE_CROP -> Icons.Filled.CropRotate
    PdfToolId.TEXT_TO_PDF -> Icons.Filled.TextSnippet
    PdfToolId.PDF_TO_TEXT -> Icons.Filled.Description
    PdfToolId.OFFICE_CONVERT -> Icons.Filled.Article
    PdfToolId.WATERMARK -> Icons.Filled.BrandingWatermark
    PdfToolId.PAGE_NUMBERS -> Icons.Filled.FormatListNumbered
    PdfToolId.OCR_TEXT -> Icons.Filled.Translate
    PdfToolId.ID_PASSPORT -> Icons.Filled.Badge
    PdfToolId.METADATA -> Icons.Filled.Info
    PdfToolId.EXTRACT_IMAGES -> Icons.Filled.Collections
    PdfToolId.REPAIR -> Icons.Filled.Build
    PdfToolId.BATCH_PROCESS -> Icons.Filled.Layers
    PdfToolId.PDF_VIEWER -> Icons.Filled.PictureAsPdf
}

@Composable
fun ToolIconSquare(
    tool: PdfToolId,
    size: Dp = 40.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(listOf(tool.topColor, tool.bottomColor))
            )
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = toolIconFor(tool),
            contentDescription = tool.title,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun LuxuryBottomNavigationBar(
    selectedTab: BottomTab,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = lc.navBarBg,
        border = BorderStroke(1.dp, lc.navBarBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(BottomTab.HOME, s.navHome, Icons.Filled.Home to Icons.Outlined.Home),
                Triple(BottomTab.TOOLS, s.navTools, Icons.Filled.GridView to Icons.Outlined.GridView),
                Triple(BottomTab.FILES, s.navFiles, Icons.Filled.Folder to Icons.Outlined.Folder),
                Triple(BottomTab.HISTORY, s.navHistory, Icons.Filled.History to Icons.Outlined.History),
                Triple(BottomTab.SETTINGS, s.navSettings, Icons.Filled.Settings to Icons.Outlined.Settings),
            )
            items.forEach { (tab, label, icons) ->
                val isSelected = selectedTab == tab
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) lc.activeNavText else lc.inactiveNavTint,
                    animationSpec = spring(),
                    label = "navText"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("nav_${tab.route}")
                        .clip(RoundedCornerShape(16.dp))
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(
                                        if (lc.isDark) ActiveNavPillDarkBrush else ActiveNavPillLightBrush
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (lc.isDark) GoldLight.copy(0.85f) else GoldLight.copy(0.6f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                            } else Modifier
                        )
                        .clickable { onSelect(tab) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) icons.first else icons.second,
                            contentDescription = label,
                            tint = textColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LuxurySubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val lc = LocalLuxuryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = lc.primaryHeading
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = lc.primaryHeading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = lc.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

@Composable
fun LuxuryCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val lc = LocalLuxuryColors.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (lc.isDark) 6.dp else 4.dp,
                shape = shape,
                ambientColor = if (lc.isDark) Color.Black else Color(0xFF9E1B32).copy(alpha = 0.14f)
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lc.cardBgTop, lc.cardBgBottom)))
            .border(1.dp, lc.cardBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding)
    ) {
        Column(content = content)
    }
}

@Composable
fun OperationResultCard(
    result: PdfOperationResult,
    onSaveAs: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current
    val savedDelta = result.originalSizeBytes - result.outputSizeBytes
    val deltaPct = if (result.originalSizeBytes > 0) {
        (savedDelta * 100f / result.originalSizeBytes).toInt()
    } else 0

    LuxuryCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (result.targetMet) StatSuccess.copy(0.2f) else GoldLight.copy(0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (result.targetMet) Icons.Filled.CheckCircle else Icons.Filled.Info,
                    contentDescription = null,
                    tint = if (result.targetMet) StatSuccess else lc.goldAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.outputFileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = lc.primaryHeading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${result.pageCount} page(s) • ${LocalStorageManager.formatBytes(result.outputSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = lc.secondaryText
                )
            }
        }
        if (result.originalSizeBytes > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(lc.bgTop.copy(alpha = 0.45f))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Original", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                    Text(
                        LocalStorageManager.formatBytes(result.originalSizeBytes),
                        style = MaterialTheme.typography.labelLarge,
                        color = lc.primaryHeading
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Change", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                    Text(
                        text = if (deltaPct >= 0) "-$deltaPct%" else "+${-deltaPct}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (deltaPct >= 0) StatSuccess else GoldLight
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Output", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                    Text(
                        LocalStorageManager.formatBytes(result.outputSizeBytes),
                        style = MaterialTheme.typography.labelLarge,
                        color = lc.goldAccent
                    )
                }
            }
        }
        if (result.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = result.note,
                style = MaterialTheme.typography.bodySmall,
                color = if (result.targetMet) lc.secondaryText else GoldLight
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSaveAs,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("result_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                    contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.SaveAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.saveResult, fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("result_share_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, lc.cardBorderStrong)
            ) {
                Icon(Icons.Filled.Share, s.shareResult, tint = lc.primaryHeading, modifier = Modifier.size(18.dp))
            }
            if (result.outputFilePath.endsWith(".pdf", true)) {
                OutlinedButton(
                    onClick = onPrint,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("result_print_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, lc.cardBorderStrong)
                ) {
                    Icon(Icons.Filled.Print, s.printResult, tint = lc.primaryHeading, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun SelectedFilePill(
    name: String,
    sizeBytes: Long,
    pageCount: Int? = null,
    onClear: (() -> Unit)? = null
) {
    val lc = LocalLuxuryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(lc.cardBgTop.copy(alpha = 0.85f))
            .border(1.dp, lc.cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
            contentDescription = null,
            tint = lc.goldAccent,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = lc.primaryHeading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                append(LocalStorageManager.formatBytes(sizeBytes))
                if (pageCount != null && pageCount > 0) append(" • $pageCount page(s)")
            }
            Text(text = meta, style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
        }
        if (onClear != null) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = "Remove", tint = lc.secondaryText, modifier = Modifier.size(18.dp))
            }
        }
    }
}
