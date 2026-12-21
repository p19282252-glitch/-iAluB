package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class BuildDifficulty(val label: String) {
  BEGINNER("Beginner"),
  INTERMEDIATE("Intermediate"),
  ADVANCED("Advanced");

  companion object {
    fun safeFrom(raw: String): BuildDifficulty =
      entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: INTERMEDIATE
  }
}

enum class BomCategory(val label: String) {
  MCU("Microcontroller"),
  SENSOR("Sensor"),
  DISPLAY("Display"),
  POWER("Power"),
  ACTUATOR("Actuator"),
  MECHANICAL("Mechanical"),
  PASSIVE("Passive / Wiring");

  companion object {
    fun safeFrom(raw: String): BomCategory =
      entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: PASSIVE
  }
}

enum class SignalType(val label: String) {
  POWER("PWR"),
  GROUND("GND"),
  DATA("DATA"),
  ANALOG("ADC"),
  PWM("PWM");

  companion object {
    fun safeFrom(raw: String): SignalType =
      entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: DATA
  }
}

@Keep
@IgnoreExtraProperties
data class BomItem(
  val id: String = "",
  val name: String = "",
  val category: String = BomCategory.PASSIVE.name,
  val quantity: Long = 1L,
  val unitPriceUsd: Double = 0.0,
  val specs: String = "",
  val searchQuery: String = "",
  val sourced: Boolean = false,
) {
  fun toMap(): Map<String, Any> = mapOf(
    "id" to id.take(64),
    "name" to name.take(120),
    "category" to BomCategory.safeFrom(category).name,
    "quantity" to quantity.coerceIn(1L, 1000L),
    "unitPriceUsd" to unitPriceUsd.coerceIn(0.0, 100000.0),
    "specs" to specs.take(240),
    "searchQuery" to searchQuery.take(160),
    "sourced" to sourced,
  )
}

@Keep
@IgnoreExtraProperties
data class WiringNode(
  val id: String = "",
  val label: String = "",
  val role: String = "SENSOR",
  val pins: List<String> = emptyList(),
) {
  fun toMap(): Map<String, Any> = mapOf(
    "id" to id.take(64),
    "label" to label.take(80),
    "role" to role.take(40),
    "pins" to pins.take(16).map { it.take(40) },
  )
}

@Keep
@IgnoreExtraProperties
data class WiringConnection(
  val fromNode: String = "",
  val fromPin: String = "",
  val toNode: String = "",
  val toPin: String = "",
  val signalType: String = SignalType.DATA.name,
  val wireColor: String = "#38BDF8",
  val note: String = "",
) {
  fun toMap(): Map<String, Any> = mapOf(
    "fromNode" to fromNode.take(64),
    "fromPin" to fromPin.take(40),
    "toNode" to toNode.take(64),
    "toPin" to toPin.take(40),
    "signalType" to SignalType.safeFrom(signalType).name,
    "wireColor" to wireColor.take(24),
    "note" to note.take(160),
  )
}

@Keep
@IgnoreExtraProperties
data class AssemblyStep(
  val stepNumber: Long = 1L,
  val title: String = "",
  val description: String = "",
  val toolsNeeded: String = "",
  val safetyNote: String = "",
  val completed: Boolean = false,
) {
  fun toMap(): Map<String, Any> = mapOf(
    "stepNumber" to stepNumber.coerceIn(1L, 100L),
    "title" to title.take(120),
    "description" to description.take(1000),
    "toolsNeeded" to toolsNeeded.take(200),
    "safetyNote" to safetyNote.take(300),
    "completed" to completed,
  )
}

@Keep
@IgnoreExtraProperties
data class HardwareBlueprint(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val prompt: String = "",
  val summary: String = "",
  val difficulty: String = BuildDifficulty.INTERMEDIATE.name,
  val estimatedTimeHours: Double = 3.0,
  val mcuName: String = "",
  val powerSource: String = "",
  val electronicsCostUsd: Double = 0.0,
  val mechanicalCostUsd: Double = 0.0,
  val enclosureSummary: String = "",
  val enclosureWidthMm: Double = 90.0,
  val enclosureDepthMm: Double = 60.0,
  val enclosureHeightMm: Double = 35.0,
  val enclosureMaterial: String = "",
  val firmwareLanguage: String = "Arduino C++",
  val firmwareCode: String = "",
  val bomItems: List<BomItem> = emptyList(),
  val wiringNodes: List<WiringNode> = emptyList(),
  val wiringConnections: List<WiringConnection> = emptyList(),
  val assemblySteps: List<AssemblyStep> = emptyList(),
  val designNotes: List<String> = emptyList(),
  val starred: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val totalEstimatedCostUsd: Double
    get() = electronicsCostUsd + mechanicalCostUsd

  val sourcedCount: Int
    get() = bomItems.count { it.sourced }

  val completedStepsCount: Int
    get() = assemblySteps.count { it.completed }

  fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
    "userId" to ownerUid,
    "title" to title.ifBlank { "Untitled Hardware Blueprint" }.take(120),
    "prompt" to prompt.ifBlank { title }.take(1500),
    "summary" to summary.ifBlank { "Hardware project architecture." }.take(3000),
    "difficulty" to BuildDifficulty.safeFrom(difficulty).name,
    "estimatedTimeHours" to estimatedTimeHours.coerceIn(0.0, 10000.0),
    "mcuName" to mcuName.ifBlank { "ESP32-S3" }.take(120),
    "powerSource" to powerSource.ifBlank { "USB-C 5V" }.take(120),
    "electronicsCostUsd" to electronicsCostUsd.coerceIn(0.0, 100000.0),
    "mechanicalCostUsd" to mechanicalCostUsd.coerceIn(0.0, 100000.0),
    "enclosureSummary" to enclosureSummary.take(2000),
    "enclosureWidthMm" to enclosureWidthMm.coerceIn(0.0, 5000.0),
    "enclosureDepthMm" to enclosureDepthMm.coerceIn(0.0, 5000.0),
    "enclosureHeightMm" to enclosureHeightMm.coerceIn(0.0, 5000.0),
    "enclosureMaterial" to enclosureMaterial.take(150),
    "firmwareLanguage" to firmwareLanguage.take(80),
    "firmwareCode" to firmwareCode.take(30000),
    "bomItems" to bomItems.take(40).map { it.toMap() },
    "wiringNodes" to wiringNodes.take(25).map { it.toMap() },
    "wiringConnections" to wiringConnections.take(60).map { it.toMap() },
    "assemblySteps" to assemblySteps.take(30).map { it.toMap() },
    "designNotes" to designNotes.take(20).map { it.take(300) },
    "starred" to starred,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
  )

  fun toRefinementUpdateMap(): Map<String, Any> = mapOf(
    "title" to title.ifBlank { "Untitled Hardware Blueprint" }.take(120),
    "prompt" to prompt.ifBlank { title }.take(1500),
    "summary" to summary.ifBlank { "Hardware project architecture." }.take(3000),
    "difficulty" to BuildDifficulty.safeFrom(difficulty).name,
    "estimatedTimeHours" to estimatedTimeHours.coerceIn(0.0, 10000.0),
    "mcuName" to mcuName.ifBlank { "ESP32-S3" }.take(120),
    "powerSource" to powerSource.ifBlank { "USB-C 5V" }.take(120),
    "electronicsCostUsd" to electronicsCostUsd.coerceIn(0.0, 100000.0),
    "mechanicalCostUsd" to mechanicalCostUsd.coerceIn(0.0, 100000.0),
    "enclosureSummary" to enclosureSummary.take(2000),
    "enclosureWidthMm" to enclosureWidthMm.coerceIn(0.0, 5000.0),
    "enclosureDepthMm" to enclosureDepthMm.coerceIn(0.0, 5000.0),
    "enclosureHeightMm" to enclosureHeightMm.coerceIn(0.0, 5000.0),
    "enclosureMaterial" to enclosureMaterial.take(150),
    "firmwareLanguage" to firmwareLanguage.take(80),
    "firmwareCode" to firmwareCode.take(30000),
    "bomItems" to bomItems.take(40).map { it.toMap() },
    "wiringNodes" to wiringNodes.take(25).map { it.toMap() },
    "wiringConnections" to wiringConnections.take(60).map { it.toMap() },
    "assemblySteps" to assemblySteps.take(30).map { it.toMap() },
    "designNotes" to designNotes.take(20).map { it.take(300) },
    "updatedAt" to FieldValue.serverTimestamp(),
  )

  fun toExportMarkdown(): String = buildString {
    appendLine("# $title")
    appendLine()
    appendLine("**MCU:** $mcuName | **Power:** $powerSource | **Difficulty:** ${BuildDifficulty.safeFrom(difficulty).label}")
    appendLine("**Estimated Cost:** $${String.format(Locale.US, "%.2f", totalEstimatedCostUsd)} (Electronics: $${String.format(Locale.US, "%.2f", electronicsCostUsd)}, Mech: $${String.format(Locale.US, "%.2f", mechanicalCostUsd)})")
    appendLine()
    appendLine("## Overview")
    appendLine(summary)
    appendLine()
    appendLine("## Bill of Materials (${bomItems.size} items)")
    bomItems.forEach { item ->
      val mark = if (item.sourced) "x" else " "
      appendLine("- [$mark] ${item.quantity}x **${item.name}** (${item.category}) - $${String.format(Locale.US, "%.2f", item.unitPriceUsd)} — ${item.specs}")
    }
    appendLine()
    appendLine("## Wiring Schematic")
    wiringConnections.forEach { conn ->
      appendLine("- `${conn.fromNode}.${conn.fromPin}` -> `${conn.toNode}.${conn.toPin}` [${conn.signalType}] ${conn.note}")
    }
    appendLine()
    appendLine("## Mechanical & Enclosure (${enclosureWidthMm.toInt()} x ${enclosureDepthMm.toInt()} x ${enclosureHeightMm.toInt()} mm)")
    appendLine("Material: $enclosureMaterial")
    appendLine(enclosureSummary)
    appendLine()
    appendLine("## Assembly Instructions")
    assemblySteps.forEach { step ->
      val mark = if (step.completed) "x" else " "
      appendLine("${step.stepNumber}. [$mark] **${step.title}**: ${step.description}")
      if (step.toolsNeeded.isNotBlank()) appendLine("   - Tools: ${step.toolsNeeded}")
      if (step.safetyNote.isNotBlank()) appendLine("   - Safety: ${step.safetyNote}")
    }
    if (firmwareCode.isNotBlank()) {
      appendLine()
      appendLine("## Starter Firmware ($firmwareLanguage)")
      appendLine("```")
      appendLine(firmwareCode)
      appendLine("```")
    }
  }
}

data class HardwareConstraints(
  val mcuPreference: String = "Auto",
  val powerPreference: String = "Auto",
  val enclosurePreference: String = "3D Printed",
  val budgetTier: String = "Standard ($40-$100)",
)
