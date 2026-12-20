package com.example.feature.home

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.database.DocumentEntity
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.PdfToolId
import com.example.core.model.StorageSummary
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.BrandTitleBlock
import com.example.ui.components.ToolIconSquare
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    favouriteCount: Int,
    recentCount: Int,
    storageSummary: StorageSummary,
    recentDocs: List<DocumentEntity>,
    favouriteDocs: List<DocumentEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenTool: (PdfToolId) -> Unit,
    onOpenAllTools: () -> Unit,
    onOpenFavourites: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenCloudBackup: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onOpenDoc: (DocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) onSearchChange(spoken)
        }
    }

    val primaryTools = remember { PdfToolId.entries.filter { it.isPrimaryHome } }
    val filteredTools = remember(searchQuery, primaryTools) {
        if (searchQuery.isBlank()) primaryTools
        else PdfToolId.entries.filter {
            it != PdfToolId.MORE &&
                (it.title.contains(searchQuery, ignoreCase = true) ||
                    it.subtitle.contains(searchQuery, ignoreCase = true))
        }
    }
    val matchingDocs = remember(searchQuery, recentDocs) {
        if (searchQuery.isBlank()) emptyList()
        else recentDocs.filter { it.name.contains(searchQuery, ignoreCase = true) }.take(5)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 112.dp)
    ) {
        // 1. EXACT HEADER (Menu | 3D PDF Logo | Crown + MS PDF TOOLBOX PRO + MUSTAKIM | Bell | Profile)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("home_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Menu",
                        tint = if (lc.isDark) CreamText else Color(0xFF2B0710),
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))
                BrandLogoMark(size = 46.dp)
                Spacer(modifier = Modifier.width(6.dp))

                BrandTitleBlock(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("home_notification_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = "Notifications",
                            tint = if (lc.isDark) CreamText else Color(0xFF2B0710),
                            modifier = Modifier.size(24.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .align(Alignment.TopEnd)
                                .offset(x = 1.dp, y = (-1).dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF2A3C))
                        )
                    }
                }

                IconButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.testTag("home_profile_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(listOf(BurgundyCrimson, BurgundyDark))
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (lc.isDark) GoldLight.copy(0.85f) else Color(0xFF6B0C20),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "Profile & Cloud Account",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 2. ROUNDED LUXURY SEARCH BAR (with voice mic + scan icon)
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(50.dp)
                    .shadow(
                        elevation = if (lc.isDark) 4.dp else 5.dp,
                        shape = RoundedCornerShape(25.dp),
                        ambientColor = if (lc.isDark) Color.Black else Color(0xFF8C142B).copy(0.16f)
                    )
                    .clip(RoundedCornerShape(25.dp))
                    .background(lc.searchBg)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.horizontalGradient(
                            if (lc.isDark) listOf(GoldLight.copy(0.85f), GoldMetallic.copy(0.45f), GoldLight.copy(0.85f))
                            else listOf(GoldMetallic.copy(0.45f), Color(0xFFE0C3A4), GoldMetallic.copy(0.45f))
                        ),
                        shape = RoundedCornerShape(25.dp)
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = if (lc.isDark) CreamText else Color(0xFF3E0915),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = s.searchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (lc.isDark) SoftCreamText.copy(0.82f) else Color(0xFF6B3E47),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = lc.primaryHeading,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(lc.goldAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("home_search_clear")
                        ) {
                            Icon(Icons.Filled.Close, "Clear search", tint = lc.secondaryText, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, s.searchPlaceholder)
                                }
                                runCatching { voiceLauncher.launch(intent) }
                            },
                            modifier = Modifier.testTag("home_voice_search")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Voice search",
                                tint = if (lc.isDark) CreamText else Color(0xFF4A0A19),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(lc.divider)
                    )
                    IconButton(
                        onClick = { onOpenTool(PdfToolId.SCAN) },
                        modifier = Modifier.testTag("home_quick_scan")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = "Scan Document",
                            tint = if (lc.isDark) GoldLight else Color(0xFF4A0A19),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Instant Search Document Matches (only when searching)
        if (searchQuery.isNotBlank() && matchingDocs.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Matching Files",
                        style = MaterialTheme.typography.labelLarge,
                        color = lc.goldAccent
                    )
                    matchingDocs.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(lc.cardBgTop)
                                .border(1.dp, lc.cardBorder, RoundedCornerShape(12.dp))
                                .clickable { onOpenDoc(doc) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                doc.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = lc.primaryHeading,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                LocalStorageManager.formatBytes(doc.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = lc.secondaryText
                            )
                        }
                    }
                }
            }
        }

        // 3. PREMIUM PROMOTIONAL BANNER CAROUSEL (4 slides with gold dots)
        if (searchQuery.isBlank()) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                val slides = listOf(
                    Triple(s.bannerTitle1, listOf(s.bannerSub1a, s.bannerSub1b, s.bannerSub1c), PdfToolId.COMPRESS),
                    Triple(s.bannerTitle2, listOf(s.bannerSub2a, s.bannerSub2b), PdfToolId.COMPRESS),
                    Triple(s.bannerTitle3, listOf(s.bannerSub3a, s.bannerSub3b), PdfToolId.SCAN),
                    Triple(s.bannerTitle4, listOf(s.bannerSub4a, s.bannerSub4b), PdfToolId.PROTECT),
                )
                val pagerState = rememberPagerState(pageCount = { slides.size })

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    pageSpacing = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val (title, bullets, targetTool) = slides[page]
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .shadow(8.dp, shape, ambientColor = BurgundyRich)
                            .clip(shape)
                            .background(BannerGradientBrush)
                            .border(
                                width = 1.2.dp,
                                brush = GoldGradientBrush,
                                shape = shape
                            )
                            .clickable { onOpenTool(targetTool) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1.25f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                bullets.forEach { line ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = GoldLight,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = line,
                                            fontSize = 11.5.sp,
                                            color = CreamText.copy(0.95f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_banner_pdfs),
                                    contentDescription = "PDF Solutions",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(slides.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (active) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        if (lc.isDark) GoldLight else Color(0xFFB5540E)
                                    } else {
                                        if (lc.isDark) CreamText.copy(0.32f) else Color(0xFF8C142B).copy(0.24f)
                                    }
                                )
                        )
                    }
                }
            }

            // 4. 4-COLUMN INFO STATS CARD (Favourite | Recent | Cloud Backup | Storage Free)
            item {
                Spacer(modifier = Modifier.height(10.dp))
                val statsShape = RoundedCornerShape(16.dp)
                val freeText = LocalStorageManager.formatBytes(storageSummary.freeBytes)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .shadow(if (lc.isDark) 6.dp else 4.dp, statsShape),
                    shape = statsShape,
                    color = if (lc.isDark) Color(0xFF3E0716).copy(0.94f) else PureWhite,
                    border = BorderStroke(
                        1.dp,
                        if (lc.isDark) GoldLight.copy(0.75f) else GoldMetallic.copy(0.32f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatCell(
                            icon = Icons.Filled.Star,
                            iconTint = StatGold,
                            line1 = s.favourite,
                            line2 = "($favouriteCount)",
                            onClick = onOpenFavourites,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_favourite")
                        )
                        VerticalDivider(modifier = Modifier.height(42.dp), color = lc.divider)
                        StatCell(
                            icon = Icons.Filled.History,
                            iconTint = if (lc.isDark) SoftCreamText else StatCrimson,
                            line1 = s.recent,
                            line2 = "($recentCount)",
                            onClick = onOpenRecent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_recent")
                        )
                        VerticalDivider(modifier = Modifier.height(42.dp), color = lc.divider)
                        StatCell(
                            icon = Icons.Filled.Cloud,
                            iconTint = StatCloudBlue,
                            line1 = s.cloudBackup.substringBefore(" "),
                            line2 = s.cloudBackup.substringAfter(" ", ""),
                            onClick = onOpenCloudBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_cloud")
                        )
                        VerticalDivider(modifier = Modifier.height(42.dp), color = lc.divider)
                        StatCell(
                            icon = Icons.Filled.Layers,
                            iconTint = if (lc.isDark) GoldLight else BurgundyCrimson,
                            line1 = s.storage,
                            line2 = "$freeText ${s.freeLabel}",
                            onClick = onOpenStorageSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_storage")
                        )
                    }
                }
            }
        }

        // 5. SECTION HEADING ("PDF টুলসমূহ" / "PDF Tools" + "View All →")
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    tint = if (lc.isDark) GoldLight else BurgundyRich,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = s.pdfToolsHeading,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = lc.primaryHeading,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenAllTools() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("home_view_all_tools"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.viewAll,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (lc.isDark) SoftCreamText else BurgundyRich
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = if (lc.isDark) GoldLight else BurgundyRich,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 6. EXACT 4-COLUMN ROUNDED SQUARE TOOL GRID (3 rows × 4 columns = 12 primary tools)
        val rows = filteredTools.chunked(4)
        items(rows.size) { rowIndex ->
            val rowTools = rows[rowIndex]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowTools.forEach { tool ->
                    HomeToolGridCard(
                        tool = tool,
                        displayLabel = localizedToolLabel(tool, s),
                        onClick = {
                            if (tool == PdfToolId.MORE) onOpenAllTools()
                            else onOpenTool(tool)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowTools.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // 7. RECENT & FAVOURITE DOCUMENTS PREVIEW (below primary 4-col grid when scrolling)
        if (recentDocs.isNotEmpty() && searchQuery.isBlank()) {
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.History, null, tint = lc.goldAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.recent,
                        style = MaterialTheme.typography.titleMedium,
                        color = lc.primaryHeading,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = s.viewAll,
                        style = MaterialTheme.typography.labelLarge,
                        color = lc.goldAccent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenRecent() }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recentDocs.take(8), key = { it.id }) { doc ->
                        CompactDocChip(doc = doc, onClick = { onOpenDoc(doc) })
                    }
                }
            }
        }

        if (favouriteDocs.isNotEmpty() && searchQuery.isBlank()) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Star, null, tint = StatGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.favourite,
                        style = MaterialTheme.typography.titleMedium,
                        color = lc.primaryHeading
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(favouriteDocs.take(8), key = { "fav_${it.id}" }) { doc ->
                        CompactDocChip(doc = doc, onClick = { onOpenDoc(doc) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    line1: String,
    line2: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = line1,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = line1,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = lc.primaryHeading,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (line2.isNotBlank()) {
            Text(
                text = line2,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = lc.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HomeToolGridCard(
    tool: PdfToolId,
    displayLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .aspectRatio(0.84f)
            .shadow(
                elevation = if (lc.isDark) 6.dp else 5.dp,
                shape = shape,
                ambientColor = if (lc.isDark) Color.Black else Color(0xFF8C142B).copy(0.14f)
            )
            .clip(shape)
            .background(
                if (lc.isDark) {
                    Brush.verticalGradient(listOf(Color(0xFF5A0E24), Color(0xFF2B040E)))
                } else {
                    Brush.verticalGradient(listOf(PureWhite, Color(0xFFFFF8F3)))
                }
            )
            .border(
                width = 1.dp,
                color = if (lc.isDark) GoldLight.copy(0.55f) else Color(0xFFE7D0BE),
                shape = shape
            )
            .testTag("tool_card_${tool.name.lowercase()}")
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ToolIconSquare(tool = tool, size = 38.dp, iconSize = 21.dp)
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = displayLabel,
                fontSize = 11.sp,
                lineHeight = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = lc.primaryHeading,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactDocChip(
    doc: DocumentEntity,
    onClick: () -> Unit
) {
    val lc = LocalLuxuryColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .width(196.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lc.cardBgTop, lc.cardBgBottom)))
            .border(1.dp, lc.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(BurgundyCrimson.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PictureAsPdf,
                contentDescription = null,
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = doc.name,
                style = MaterialTheme.typography.labelLarge,
                color = lc.primaryHeading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${doc.pageCount}p • ${LocalStorageManager.formatBytes(doc.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = lc.secondaryText
            )
        }
    }
}

private fun localizedToolLabel(tool: PdfToolId, s: com.example.core.i18n.AppStrings): String = when (tool) {
    PdfToolId.COMPRESS -> s.toolCompress
    PdfToolId.MERGE -> s.toolMerge
    PdfToolId.SPLIT -> s.toolSplit
    PdfToolId.RESIZE -> s.toolResize
    PdfToolId.IMAGE_TO_PDF -> s.toolImgToPdf
    PdfToolId.PDF_TO_IMAGE -> s.toolPdfToImg
    PdfToolId.EDIT -> s.toolEdit
    PdfToolId.SCAN -> s.toolScan
    PdfToolId.PROTECT -> s.toolProtect
    PdfToolId.UNLOCK -> s.toolUnlock
    PdfToolId.SIGN -> s.toolSign
    PdfToolId.MORE -> s.toolMore
    else -> tool.title
}
