package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BuildDifficulty
import com.example.data.model.HardwareBlueprint
import com.example.data.model.HardwareConstraints
import com.example.ui.components.BlueprintGridBackground
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.viewmodel.GenerationState
import com.example.ui.viewmodel.UiState
import java.util.Locale

private val STARTER_PROMPTS = listOf(
  "IoT Air Quality Monitor with E-Ink Display & CO2 Sensor",
  "USB-C Macro Pad with OLED Screen & Rotary Encoder",
  "Solar LoRa Soil Moisture & Weather Station",
  "Desktop 4-DOF Robotic Arm with Servo Driver",
)

private val MCU_OPTIONS = listOf("Auto", "ESP32-S3", "RP2040", "Arduino Nano", "STM32")
private val POWER_OPTIONS = listOf("Auto", "USB-C 5V", "LiPo Battery", "Solar + LiPo", "12V DC Barrel")
private val ENCLOSURE_OPTIONS = listOf("3D Printed", "Laser Cut", "CNC Aluminum", "Open Frame")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioHomeScreen(
  blueprintsState: UiState<List<HardwareBlueprint>>,
  promptText: String,
  constraints: HardwareConstraints,
  generationState: GenerationState,
  actionError: String?,
  isDarkTheme: Boolean,
  userEmail: String?,
  onToggleTheme: () -> Unit,
  onSignOut: () -> Unit,
  onPromptChanged: (String) -> Unit,
  onConstraintsChanged: (HardwareConstraints) -> Unit,
  onGenerateClick: () -> Unit,
  onClearGenerationError: () -> Unit,
  onClearActionError: () -> Unit,
  onOpenBlueprint: (String) -> Unit,
  onToggleStarred: (HardwareBlueprint) -> Unit,
  onDeleteBlueprint: (String) -> Unit,
) {
  var showStarredOnly by remember { mutableStateOf(false) }
  var blueprintPendingDelete by remember { mutableStateOf<HardwareBlueprint?>(null) }

  BlueprintGridBackground {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
          ),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
              ) {
                Icon(
                  imageVector = Icons.Filled.Memory,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .padding(6.dp)
                    .size(20.dp),
                )
              }
              Column {
                Text(
                  text = stringResource(R.string.app_name),
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                if (!userEmail.isNullOrBlank()) {
                  Text(
                    text = userEmail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          },
          actions = {
            IconButton(
              onClick = onToggleTheme,
              modifier = Modifier.testTag("toggle_theme_button"),
            ) {
              Icon(
                imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = stringResource(R.string.toggle_theme_desc),
              )
            }
            IconButton(
              onClick = onSignOut,
              modifier = Modifier.testTag("sign_out_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = stringResource(R.string.sign_out_desc),
              )
            }
          },
        )
      },
    ) { innerPadding ->
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        val isWide = maxWidth >= 840.dp

        if (isWide) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            LazyColumn(
              modifier = Modifier.weight(0.46f),
              contentPadding = PaddingValues(bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              item {
                PromptComposerCard(
                  promptText = promptText,
                  constraints = constraints,
                  generationState = generationState,
                  onPromptChanged = onPromptChanged,
                  onConstraintsChanged = onConstraintsChanged,
                  onGenerateClick = onGenerateClick,
                  onClearGenerationError = onClearGenerationError,
                )
              }
            }
            BlueprintLibraryPane(
              blueprintsState = blueprintsState,
              showStarredOnly = showStarredOnly,
              actionError = actionError,
              onToggleStarredFilter = { showStarredOnly = it },
              onClearActionError = onClearActionError,
              onOpenBlueprint = onOpenBlueprint,
              onToggleStarred = onToggleStarred,
              onRequestDelete = { blueprintPendingDelete = it },
              modifier = Modifier.weight(0.54f),
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            item {
              PromptComposerCard(
                promptText = promptText,
                constraints = constraints,
                generationState = generationState,
                onPromptChanged = onPromptChanged,
                onConstraintsChanged = onConstraintsChanged,
                onGenerateClick = onGenerateClick,
                onClearGenerationError = onClearGenerationError,
              )
            }

            if (actionError != null) {
              item {
                ErrorBanner(
                  message = actionError,
                  onDismiss = onClearActionError,
                )
              }
            }

            item {
              LibraryHeaderRow(
                blueprintsState = blueprintsState,
                showStarredOnly = showStarredOnly,
                onToggleStarredFilter = { showStarredOnly = it },
              )
            }

            when (blueprintsState) {
              is UiState.Loading -> {
                item {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    CircularProgressIndicator()
                  }
                }
              }

              is UiState.Error -> {
                item {
                  ErrorBanner(
                    message = blueprintsState.message,
                    onDismiss = null,
                  )
                }
              }

              is UiState.Success -> {
                val filtered = if (showStarredOnly) {
                  blueprintsState.data.filter { it.starred }
                } else {
                  blueprintsState.data
                }
                if (filtered.isEmpty()) {
                  item {
                    EmptyBlueprintsCard(isStarredFilter = showStarredOnly)
                  }
                } else {
                  items(filtered, key = { it.id }) { blueprint ->
                    BlueprintSummaryCard(
                      blueprint = blueprint,
                      onClick = { onOpenBlueprint(blueprint.id) },
                      onToggleStar = { onToggleStarred(blueprint) },
                      onDelete = { blueprintPendingDelete = blueprint },
                    )
                  }
                }
              }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
          }
        }
      }
    }
  }

  val deleteTarget = blueprintPendingDelete
  if (deleteTarget != null) {
    AlertDialog(
      onDismissRequest = { blueprintPendingDelete = null },
      title = { Text(stringResource(R.string.delete_blueprint_title)) },
      text = {
        Text(
          stringResource(R.string.delete_blueprint_confirm, deleteTarget.title),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteBlueprint(deleteTarget.id)
            blueprintPendingDelete = null
          },
        ) {
          Text(
            stringResource(R.string.delete_action),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { blueprintPendingDelete = null }) {
          Text(stringResource(R.string.cancel_action))
        }
      },
    )
  }
}

@Composable
private fun BlueprintLibraryPane(
  blueprintsState: UiState<List<HardwareBlueprint>>,
  showStarredOnly: Boolean,
  actionError: String?,
  onToggleStarredFilter: (Boolean) -> Unit,
  onClearActionError: () -> Unit,
  onOpenBlueprint: (String) -> Unit,
  onToggleStarred: (HardwareBlueprint) -> Unit,
  onRequestDelete: (HardwareBlueprint) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (actionError != null) {
      item {
        ErrorBanner(message = actionError, onDismiss = onClearActionError)
      }
    }
    item {
      LibraryHeaderRow(
        blueprintsState = blueprintsState,
        showStarredOnly = showStarredOnly,
        onToggleStarredFilter = onToggleStarredFilter,
      )
    }
    when (blueprintsState) {
      is UiState.Loading -> {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 36.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }

      is UiState.Error -> {
        item { ErrorBanner(message = blueprintsState.message, onDismiss = null) }
      }

      is UiState.Success -> {
        val filtered = if (showStarredOnly) {
          blueprintsState.data.filter { it.starred }
        } else {
          blueprintsState.data
        }
        if (filtered.isEmpty()) {
          item { EmptyBlueprintsCard(isStarredFilter = showStarredOnly) }
        } else {
          items(filtered, key = { it.id }) { blueprint ->
            BlueprintSummaryCard(
              blueprint = blueprint,
              onClick = { onOpenBlueprint(blueprint.id) },
              onToggleStar = { onToggleStarred(blueprint) },
              onDelete = { onRequestDelete(blueprint) },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptComposerCard(
  promptText: String,
  constraints: HardwareConstraints,
  generationState: GenerationState,
  onPromptChanged: (String) -> Unit,
  onConstraintsChanged: (HardwareConstraints) -> Unit,
  onGenerateClick: () -> Unit,
  onClearGenerationError: () -> Unit,
) {
  var showSpecs by remember { mutableStateOf(false) }
  val isGenerating = generationState is GenerationState.Generating

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.composer_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.composer_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "AI CAD",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      OutlinedTextField(
        value = promptText,
        onValueChange = onPromptChanged,
        enabled = !isGenerating,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("hardware_prompt_input"),
        minLines = 3,
        maxLines = 5,
        placeholder = {
          Text(stringResource(R.string.prompt_placeholder))
        },
        shape = MaterialTheme.shapes.medium,
      )

      // Quick Hardware Idea Chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        STARTER_PROMPTS.forEach { sample ->
          SuggestionChip(
            onClick = { if (!isGenerating) onPromptChanged(sample) },
            label = {
              Text(
                text = sample,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
              )
            },
          )
        }
      }

      // Clarifying Constraints Expander (Blueprint.io style)
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.medium)
          .clickable(enabled = !isGenerating) { showSpecs = !showSpecs },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Tune,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Specs: ${constraints.mcuPreference} · ${constraints.powerPreference} · ${constraints.enclosurePreference}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = if (showSpecs) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = stringResource(R.string.toggle_specs_desc),
          )
        }
      }

      AnimatedVisibility(visible = showSpecs) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ConstraintSelectorRow(
            title = "Microcontroller",
            options = MCU_OPTIONS,
            selected = constraints.mcuPreference,
            onSelected = { onConstraintsChanged(constraints.copy(mcuPreference = it)) },
          )
          ConstraintSelectorRow(
            title = "Power Source",
            options = POWER_OPTIONS,
            selected = constraints.powerPreference,
            onSelected = { onConstraintsChanged(constraints.copy(powerPreference = it)) },
          )
          ConstraintSelectorRow(
            title = "Enclosure",
            options = ENCLOSURE_OPTIONS,
            selected = constraints.enclosurePreference,
            onSelected = { onConstraintsChanged(constraints.copy(enclosurePreference = it)) },
          )
        }
      }

      if (generationState is GenerationState.Generating) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = generationState.stage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold,
              )
              if (generationState.charsReceived > 0) {
                Text(
                  text = "${generationState.charsReceived} chars",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
        }
      }

      if (generationState is GenerationState.Error) {
        ErrorBanner(
          message = generationState.message,
          onDismiss = onClearGenerationError,
        )
      }

      Button(
        onClick = onGenerateClick,
        enabled = !isGenerating && promptText.isNotBlank(),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("generate_blueprint_button"),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      ) {
        if (isGenerating) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.dp,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(stringResource(R.string.synthesizing_cta), style = MaterialTheme.typography.labelLarge)
        } else {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.generate_blueprint_cta), style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConstraintSelectorRow(
  title: String,
  options: List<String>,
  selected: String,
  onSelected: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      options.forEach { option ->
        FilterChip(
          selected = option == selected,
          onClick = { onSelected(option) },
          label = { Text(option, style = MaterialTheme.typography.bodySmall) },
        )
      }
    }
  }
}

@Composable
private fun LibraryHeaderRow(
  blueprintsState: UiState<List<HardwareBlueprint>>,
  showStarredOnly: Boolean,
  onToggleStarredFilter: (Boolean) -> Unit,
) {
  val totalCount = (blueprintsState as? UiState.Success)?.data?.size ?: 0
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(R.string.library_header, totalCount),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilterChip(
        selected = !showStarredOnly,
        onClick = { onToggleStarredFilter(false) },
        label = { Text("All") },
      )
      FilterChip(
        selected = showStarredOnly,
        onClick = { onToggleStarredFilter(true) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = { Text("Starred") },
      )
    }
  }
}

@Composable
private fun BlueprintSummaryCard(
  blueprint: HardwareBlueprint,
  onClick: () -> Unit,
  onToggleStar: () -> Unit,
  onDelete: () -> Unit,
) {
  val ext = LocalBlueprintColors.current
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("blueprint_card_${blueprint.id}"),
    onClick = onClick,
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
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = blueprint.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = blueprint.summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onToggleStar) {
            Icon(
              imageVector = if (blueprint.starred) Icons.Filled.Star else Icons.Filled.StarOutline,
              contentDescription = stringResource(R.string.star_blueprint_desc),
              tint = if (blueprint.starred) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onDelete) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = stringResource(R.string.delete_blueprint_desc),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Spec Badges Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SpecBadge(
          icon = Icons.Filled.Memory,
          text = blueprint.mcuName,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        SpecBadge(
          icon = Icons.Filled.Bolt,
          text = blueprint.powerSource,
          containerColor = ext.warningContainer,
          contentColor = ext.warning,
        )
        Surface(
          color = ext.successContainer,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = "$${String.format(Locale.US, "%.2f", blueprint.totalEstimatedCostUsd)}",
            style = MaterialTheme.typography.labelMedium,
            color = ext.success,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHighest,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = BuildDifficulty.safeFrom(blueprint.difficulty).label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      // Progress Footer
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = ext.success,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "BOM ${blueprint.sourcedCount}/${blueprint.bomItems.size} · Steps ${blueprint.completedStepsCount}/${blueprint.assemblySteps.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = "${blueprint.enclosureWidthMm.toInt()}×${blueprint.enclosureDepthMm.toInt()}×${blueprint.enclosureHeightMm.toInt()} mm",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun SpecBadge(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
  containerColor: Color,
  contentColor: Color,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(6.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun EmptyBlueprintsCard(isStarredFilter: Boolean) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_hero_blueprint_1797096587994),
        contentDescription = stringResource(R.string.empty_blueprints_title),
        modifier = Modifier
          .fillMaxWidth()
          .height(140.dp)
          .clip(MaterialTheme.shapes.medium),
        contentScale = ContentScale.Crop,
      )
      Text(
        text = if (isStarredFilter) {
          stringResource(R.string.empty_starred_title)
        } else {
          stringResource(R.string.empty_blueprints_title)
        },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = if (isStarredFilter) {
          stringResource(R.string.empty_starred_subtitle)
        } else {
          stringResource(R.string.empty_blueprints_subtitle)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun ErrorBanner(
  message: String,
  onDismiss: (() -> Unit)?,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.errorContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      if (onDismiss != null) {
        OutlinedButton(onClick = onDismiss) {
          Text("Dismiss")
        }
      }
    }
  }
}
