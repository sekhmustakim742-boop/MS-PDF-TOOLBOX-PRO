package com.example.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.PdfToolCategory
import com.example.core.model.PdfToolId
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ToolIconSquare
import com.example.ui.theme.LocalLuxuryColors

@Composable
fun AllToolsScreen(
    onOpenTool: (PdfToolId) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current
    var filter by remember { mutableStateOf("") }

    val grouped = remember(filter) {
        PdfToolId.entries
            .filter { it != PdfToolId.MORE }
            .filter {
                filter.isBlank() ||
                    it.title.contains(filter, true) ||
                    it.subtitle.contains(filter, true) ||
                    it.category.label.contains(filter, true)
            }
            .groupBy { it.category }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = s.allToolsTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = lc.primaryHeading
            )
            Text(
                text = "25 offline PDF tools by MUSTAKIM",
                style = MaterialTheme.typography.bodySmall,
                color = lc.secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("Filter tools...") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = lc.goldAccent) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = lc.goldAccent,
                    unfocusedBorderColor = lc.cardBorder,
                    focusedTextColor = lc.primaryHeading,
                    unfocusedTextColor = lc.primaryHeading
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("all_tools_search")
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PdfToolCategory.entries.forEach { category ->
                val tools = grouped[category].orEmpty()
                if (tools.isNotEmpty()) {
                    item(key = "cat_${category.name}") {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.goldAccent,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }
                    items(tools, key = { it.name }) { tool ->
                        LuxuryCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("all_tool_${tool.name.lowercase()}"),
                            onClick = { onOpenTool(tool) },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ToolIconSquare(tool = tool, size = 44.dp, iconSize = 23.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tool.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = lc.primaryHeading
                                    )
                                    Text(
                                        text = tool.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = lc.secondaryText
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = lc.goldAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
