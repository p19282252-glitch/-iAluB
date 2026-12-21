package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssemblyStep
import com.example.data.model.BomCategory
import com.example.data.model.BomItem
import com.example.data.model.BuildDifficulty
import com.example.data.model.HardwareBlueprint
import com.example.data.model.SignalType
import com.example.ui.components.BlueprintGridBackground
import com.example.ui.components.InteractiveSchematicCanvas
import com.example.ui.components.MechanicalCadOrthographicView
import com.example.ui.components.signalColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.viewmodel.AdvisorUiState
import com.example.ui.viewmodel.GenerationState
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

private enum class WorkspaceTab(val label: String, val icon: ImageVector) {
  INFO("INFO", Icons.Filled.Info),
  BOM("BOM", Icons.AutoMirrored.Filled.ListAlt),
  WIRING("WIRING", Icons.Filled.AccountTree),
  MECH("MECH", Icons.Filled.ViewInAr),
  STEPS("STEPS", Icons.Filled.Build),
  CODE("CODE", Icons.Filled.Code),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlueprintWorkspaceScreen(
  blueprint: HardwareBlueprint?,
  generationState: GenerationState,
  advisorState: AdvisorUiState,
  onNavigateBack: () -> Unit,
  onToggleStarred: (HardwareBlueprint) -> Unit,
  onToggleBomSourced: (HardwareBlueprint, String) -> Unit,
  onToggleStepCompleted: (HardwareBlueprint, Long) -> Unit,
  onRefineBlueprint: (HardwareBlueprint, String) -> Unit,
  onClearGenerationState: () -> Unit,
  onAskAdvisor: (HardwareBlueprint, String) -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTab by remember { mutableIntStateOf(0) }
  var showRefineSheet by remember { mutableStateOf(false) }
  var showAdvisorSheet by remember { mutableStateOf(false) }

  BlueprintGridBackground {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.90f),
          ),
          navigationIcon = {
            IconButton(
              onClick = onNavigateBack,
              modifier = Modifier.testTag("workspace_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back_desc),
              )
            }
          },
          title = {
            Text(
              text = blueprint?.title ?: stringResource(R.string.loading_blueprint),
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          actions = {
            if (blueprint != null) {
              IconButton(
                onClick = { onToggleStarred(blueprint) },
                modifier = Modifier.testTag("workspace_star_button"),
              ) {
                Icon(
                  imageVector = if (blueprint.starred) Icons.Filled.Star else Icons.Filled.StarOutline,
                  contentDescription = stringResource(R.string.star_blueprint_desc),
                  tint = if (blueprint.starred) LocalBlueprintColors.current.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = { showRefineSheet = true },
                modifier = Modifier.testTag("workspace_refine_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.AutoFixHigh,
                  contentDescription = stringResource(R.string.refine_blueprint_desc),
                )
              }
              IconButton(
                onClick = {
                  val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, blueprint.title)
                    putExtra(Intent.EXTRA_TEXT, blueprint.toExportMarkdown())
                  }
                  context.startActivity(Intent.createChooser(sendIntent, "Export Blueprint Spec"))
                },
                modifier = Modifier.testTag("workspace_share_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Share,
                  contentDescription = stringResource(R.string.export_blueprint_desc),
                )
              }
            }
          },
        )
      },
      floatingActionButton = {
        if (blueprint != null) {
          ExtendedFloatingActionButton(
            onClick = { showAdvisorSheet = true },
            icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
            text = { Text(stringResource(R.string.ask_advisor_cta)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("open_advisor_fab"),
          )
        }
      },
    ) { innerPadding ->
      if (blueprint == null) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          SecondaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
            edgePadding = 12.dp,
          ) {
            WorkspaceTab.entries.forEachIndexed { index, tab ->
              Tab(
                selected = selectedTab == index,
                onClick = { selectedTab = index },
                modifier = Modifier.testTag("tab_${tab.label.lowercase()}"),
                text = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = tab.icon,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(tab.label, style = MaterialTheme.typography.labelMedium)
                  }
                },
              )
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .widthIn(max = 860.dp)
              .fillMaxWidth(),
          ) {
            when (WorkspaceTab.entries[selectedTab]) {
              WorkspaceTab.INFO -> InfoTabContent(blueprint)
              WorkspaceTab.BOM -> BomTabContent(
                blueprint = blueprint,
                onToggleSourced = { itemId -> onToggleBomSourced(blueprint, itemId) },
                onSourcePart = { item ->
                  val query = URLEncoder.encode(item.searchQuery.ifBlank { item.name }, "UTF-8")
                  val uri = Uri.parse("https://www.digikey.com/en/products/result?keywords=$query")
                  context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                },
              )
              WorkspaceTab.WIRING -> WiringTabContent(blueprint)
              WorkspaceTab.MECH -> MechTabContent(blueprint)
              WorkspaceTab.STEPS -> StepsTabContent(
                blueprint = blueprint,
                onToggleCompleted = { stepNumber -> onToggleStepCompleted(blueprint, stepNumber) },
              )
              WorkspaceTab.CODE -> CodeTabContent(
                blueprint = blueprint,
                onCopyCode = {
                  clipboardManager.setText(AnnotatedString(blueprint.firmwareCode))
                  scope.launch {
                    snackbarHostState.showSnackbar("Firmware copied to clipboard")
                  }
                },
              )
            }
          }
        }
      }
    }
  }

  if (showRefineSheet && blueprint != null) {
    RefineBlueprintSheet(
      blueprint = blueprint,
      generationState = generationState,
      onDismiss = {
        onClearGenerationState()
        showRefineSheet = false
      },
      onSubmitRefinement = { prompt ->
        onRefineBlueprint(blueprint, prompt)
      },
    )
  }

  if (showAdvisorSheet && blueprint != null) {
    AdvisorChatSheet(
      blueprint = blueprint,
      advisorState = advisorState,
      onDismiss = { showAdvisorSheet = false },
      onSendQuestion = { q -> onAskAdvisor(blueprint, q) },
    )
  }
}

@Composable
private fun InfoTabContent(blueprint: HardwareBlueprint) {
  val ext = LocalBlueprintColors.current
  val totalCost = blueprint.totalEstimatedCostUsd.coerceAtLeast(0.01)
  val electronicsRatio = (blueprint.electronicsCostUsd / totalCost).toFloat().coerceIn(0f, 1f)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 92.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("System Architecture", style = MaterialTheme.typography.titleLarge)
          Text(
            text = blueprint.summary,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
          ) {
            Text(
              text = "Prompt: \"${blueprint.prompt}\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    }

    // Core Spec Grid
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        MetricCard(
          label = "MCU / Compute",
          value = blueprint.mcuName,
          icon = Icons.Filled.Memory,
          modifier = Modifier.weight(1f),
        )
        MetricCard(
          label = "Power Bus",
          value = blueprint.powerSource,
          icon = Icons.Filled.Bolt,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        MetricCard(
          label = "Complexity",
          value = BuildDifficulty.safeFrom(blueprint.difficulty).label,
          icon = Icons.Filled.Build,
          modifier = Modifier.weight(1f),
        )
        MetricCard(
          label = "Est. Build Time",
          value = "${String.format(Locale.US, "%.1f", blueprint.estimatedTimeHours)} hrs",
          icon = Icons.Filled.Info,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Cost Breakdown Card
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Estimated Budget", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "$${String.format(Locale.US, "%.2f", blueprint.totalEstimatedCostUsd)}",
              style = MaterialTheme.typography.headlineSmall,
              color = ext.success,
            )
          }
          LinearProgressIndicator(
            progress = { electronicsRatio },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = ext.warning.copy(alpha = 0.7f),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Electronics: $${String.format(Locale.US, "%.2f", blueprint.electronicsCostUsd)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Mechanical: $${String.format(Locale.US, "%.2f", blueprint.mechanicalCostUsd)}",
              style = MaterialTheme.typography.labelMedium,
              color = ext.warning,
            )
          }
        }
      }
    }

    if (blueprint.designNotes.isNotEmpty()) {
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Engineering Design Notes", style = MaterialTheme.typography.titleMedium)
            blueprint.designNotes.forEach { note ->
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(
                  text = note,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricCard(
  label: String,
  value: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun BomTabContent(
  blueprint: HardwareBlueprint,
  onToggleSourced: (String) -> Unit,
  onSourcePart: (BomItem) -> Unit,
) {
  val ext = LocalBlueprintColors.current
  val sourcedCount = blueprint.sourcedCount
  val totalCount = blueprint.bomItems.size.coerceAtLeast(1)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 92.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Parts Sourced: $sourcedCount / ${blueprint.bomItems.size}",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "$${String.format(Locale.US, "%.2f", blueprint.totalEstimatedCostUsd)}",
              style = MaterialTheme.typography.titleMedium,
              color = ext.success,
            )
          }
          LinearProgressIndicator(
            progress = { sourcedCount.toFloat() / totalCount.toFloat() },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    items(blueprint.bomItems, key = { it.id }) { item ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
          containerColor = if (item.sourced) {
            ext.successContainer.copy(alpha = 0.35f)
          } else {
            MaterialTheme.colorScheme.surfaceContainer
          },
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Checkbox(
            checked = item.sourced,
            onCheckedChange = { onToggleSourced(item.id) },
            modifier = Modifier.testTag("bom_checkbox_${item.id}"),
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(4.dp),
              ) {
                Text(
                  text = "${item.quantity}x",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
              Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (item.specs.isNotBlank()) {
              Text(
                text = item.specs,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = BomCategory.safeFrom(item.category).label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "$${String.format(Locale.US, "%.2f", item.unitPriceUsd)} ea",
                style = MaterialTheme.typography.labelMedium,
                color = ext.success,
              )
            }
          }
          IconButton(
            onClick = { onSourcePart(item) },
            modifier = Modifier.testTag("source_part_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.OpenInNew,
              contentDescription = stringResource(R.string.source_part_desc, item.name),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WiringTabContent(blueprint: HardwareBlueprint) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 92.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = "Interactive Schematic (Pinch / Drag to Inspect)",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    item {
      InteractiveSchematicCanvas(
        nodes = blueprint.wiringNodes,
        connections = blueprint.wiringConnections,
      )
    }

    item {
      Text(
        text = "Pin-to-Pin Netlist (${blueprint.wiringConnections.size} connections)",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    items(blueprint.wiringConnections) { conn ->
      val wireColor = signalColor(conn.signalType)
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            color = wireColor.copy(alpha = 0.18f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, wireColor.copy(alpha = 0.6f)),
          ) {
            Text(
              text = SignalType.safeFrom(conn.signalType).label,
              style = MaterialTheme.typography.labelMedium,
              color = wireColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${conn.fromNode}.${conn.fromPin}  →  ${conn.toNode}.${conn.toPin}",
              style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (conn.note.isNotBlank()) {
              Text(
                text = conn.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MechTabContent(blueprint: HardwareBlueprint) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 92.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = "2D Orthographic Enclosure Blueprint",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    item {
      MechanicalCadOrthographicView(blueprint = blueprint)
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CadDimBox("WIDTH (X)", "${blueprint.enclosureWidthMm.toInt()} mm", Modifier.weight(1f))
        CadDimBox("DEPTH (Y)", "${blueprint.enclosureDepthMm.toInt()} mm", Modifier.weight(1f))
        CadDimBox("HEIGHT (Z)", "${blueprint.enclosureHeightMm.toInt()} mm", Modifier.weight(1f))
      }
    }

    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Fabrication & Enclosure Spec", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Material / Print Profile: ${blueprint.enclosureMaterial.ifBlank { "PETG / 0.2mm" }}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = blueprint.enclosureSummary.ifBlank { "Custom snap-fit enclosure sized for PCB and battery clearance." },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun CadDimBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun StepsTabContent(
  blueprint: HardwareBlueprint,
  onToggleCompleted: (Long) -> Unit,
) {
  val ext = LocalBlueprintColors.current
  val completed = blueprint.completedStepsCount
  val total = blueprint.assemblySteps.size.coerceAtLeast(1)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 92.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Assembly Progress: $completed / ${blueprint.assemblySteps.size} Steps",
            style = MaterialTheme.typography.titleMedium,
          )
          LinearProgressIndicator(
            progress = { completed.toFloat() / total.toFloat() },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    items(blueprint.assemblySteps, key = { it.stepNumber }) { step ->
      AssemblyStepCard(
        step = step,
        onToggle = { onToggleCompleted(step.stepNumber) },
      )
    }
  }
}

@Composable
private fun AssemblyStepCard(
  step: AssemblyStep,
  onToggle: () -> Unit,
) {
  val ext = LocalBlueprintColors.current
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(
      containerColor = if (step.completed) {
        ext.successContainer.copy(alpha = 0.3f)
      } else {
        MaterialTheme.colorScheme.surfaceContainer
      },
    ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Checkbox(
          checked = step.completed,
          onCheckedChange = { onToggle() },
          modifier = Modifier.testTag("step_checkbox_${step.stepNumber}"),
        )
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = "STEP ${step.stepNumber}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        Text(
          text = step.title,
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
        )
      }

      Text(
        text = step.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (step.toolsNeeded.isNotBlank()) {
        Text(
          text = "Tools: ${step.toolsNeeded}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (step.safetyNote.isNotBlank()) {
        Surface(
          color = ext.warningContainer,
          shape = MaterialTheme.shapes.small,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.Warning,
              contentDescription = null,
              tint = ext.warning,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = step.safetyNote,
              style = MaterialTheme.typography.bodySmall,
              color = ext.warning,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CodeTabContent(
  blueprint: HardwareBlueprint,
  onCopyCode: () -> Unit,
) {
  val codeBg = LocalBlueprintColors.current.codeSurface
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp, 16.dp, 16.dp, 92.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = blueprint.firmwareLanguage.ifBlank { "Arduino C++" },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
      OutlinedButton(
        onClick = onCopyCode,
        modifier = Modifier.testTag("copy_firmware_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.ContentCopy,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Copy Firmware")
      }
    }

    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      color = codeBg,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      LazyColumn(
        contentPadding = PaddingValues(14.dp),
      ) {
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            Text(
              text = blueprint.firmwareCode.ifBlank { "// No starter firmware generated for this project." },
              style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                color = Color(0xFFD8E9FA),
              ),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefineBlueprintSheet(
  blueprint: HardwareBlueprint,
  generationState: GenerationState,
  onDismiss: () -> Unit,
  onSubmitRefinement: (String) -> Unit,
) {
  var refinementPrompt by remember { mutableStateOf("") }
  val isGenerating = generationState is GenerationState.Generating

  ModalBottomSheet(onDismissRequest = { if (!isGenerating) onDismiss() }) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Refine \"${blueprint.title}\"",
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = "Ask Blueprint AI to swap components, change power delivery, or resize the enclosure.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      OutlinedTextField(
        value = refinementPrompt,
        onValueChange = { refinementPrompt = it },
        enabled = !isGenerating,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("refine_prompt_input"),
        minLines = 2,
        maxLines = 4,
        placeholder = { Text("e.g., Add a 18650 LiPo charging circuit and weatherproof seals") },
      )

      if (generationState is GenerationState.Generating) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Text(
          text = generationState.stage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      if (generationState is GenerationState.Error) {
        ErrorBanner(message = generationState.message, onDismiss = null)
      }
      if (generationState is GenerationState.Success) {
        LaunchedEffectOnce(generationState.blueprintId) {
          onDismiss()
        }
      }

      Button(
        onClick = { onSubmitRefinement(refinementPrompt) },
        enabled = !isGenerating && refinementPrompt.isNotBlank(),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("submit_refinement_button"),
      ) {
        Text(if (isGenerating) "Updating Blueprint..." else "Apply Hardware Changes")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun LaunchedEffectOnce(key: Any?, block: () -> Unit) {
  androidx.compose.runtime.LaunchedEffect(key) { block() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvisorChatSheet(
  blueprint: HardwareBlueprint,
  advisorState: AdvisorUiState,
  onDismiss: () -> Unit,
  onSendQuestion: (String) -> Unit,
) {
  var question by remember { mutableStateOf("") }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .height(500.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Blueprint Hardware Advisor",
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = "Context: ${blueprint.title} (${blueprint.mcuName})",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (advisorState.messages.isEmpty() && !advisorState.isStreaming) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.medium,
            ) {
              Text(
                text = "Ask about part substitutions, resistor/capacitor values, wiring safety, or debugging firmware for this project.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        items(advisorState.messages) { msg ->
          val isUser = msg.role == "user"
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
          ) {
            Surface(
              color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
              } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
              },
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.widthIn(max = 320.dp),
            ) {
              Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        if (advisorState.isStreaming) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.widthIn(max = 320.dp),
            ) {
              Text(
                text = advisorState.streamingReply.ifBlank { "Analyzing schematic & BOM..." },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }

      if (advisorState.errorMessage != null) {
        ErrorBanner(message = advisorState.errorMessage, onDismiss = null)
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = question,
          onValueChange = { question = it },
          enabled = !advisorState.isStreaming,
          modifier = Modifier
            .weight(1f)
            .testTag("advisor_question_input"),
          placeholder = { Text("Ask about wiring, parts, or code...") },
          maxLines = 3,
        )
        IconButton(
          onClick = {
            if (question.isNotBlank()) {
              onSendQuestion(question)
              question = ""
            }
          },
          enabled = !advisorState.isStreaming && question.isNotBlank(),
          modifier = Modifier
            .size(48.dp)
            .background(
              color = MaterialTheme.colorScheme.primary,
              shape = MaterialTheme.shapes.medium,
            )
            .testTag("send_advisor_question_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = stringResource(R.string.send_question_desc),
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }
  }
}
