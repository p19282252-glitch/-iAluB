package com.example.data.ai

import android.util.Log
import com.example.data.model.AssemblyStep
import com.example.data.model.BomCategory
import com.example.data.model.BomItem
import com.example.data.model.BuildDifficulty
import com.example.data.model.HardwareBlueprint
import com.example.data.model.HardwareConstraints
import com.example.data.model.SignalType
import com.example.data.model.WiringConnection
import com.example.data.model.WiringNode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "BlueprintAiGenerator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

class BlueprintAiGenerator {

  private val blueprintSchema = Schema.obj(
    properties = mapOf(
      "title" to Schema.string(description = "Concise hardware project title"),
      "summary" to Schema.string(description = "Architectural overview explaining MCU, sensors, power, and enclosure design"),
      "difficulty" to Schema.enumeration(
        values = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED"),
        description = "Build complexity level",
      ),
      "estimatedTimeHours" to Schema.double(description = "Estimated total build time in hours"),
      "mcuName" to Schema.string(description = "Primary microcontroller or single-board computer"),
      "powerSource" to Schema.string(description = "Power delivery architecture and voltage rails"),
      "electronicsCostUsd" to Schema.double(description = "Estimated total electronics BOM cost in USD"),
      "mechanicalCostUsd" to Schema.double(description = "Estimated enclosure and mechanical hardware cost in USD"),
      "enclosureSummary" to Schema.string(description = "Mechanical enclosure CAD summary including mounting bosses, cutouts, and tolerances"),
      "enclosureWidthMm" to Schema.double(description = "Enclosure width (X) in millimeters"),
      "enclosureDepthMm" to Schema.double(description = "Enclosure depth (Y) in millimeters"),
      "enclosureHeightMm" to Schema.double(description = "Enclosure height (Z) in millimeters"),
      "enclosureMaterial" to Schema.string(description = "Recommended material and fabrication settings"),
      "firmwareLanguage" to Schema.string(description = "Starter firmware language/framework e.g. Arduino C++ or MicroPython"),
      "firmwareCode" to Schema.string(description = "Complete buildable starter firmware sketch with pin definitions matching wiringConnections"),
      "bomItems" to Schema.array(
        description = "Off-the-shelf Bill of Materials parts list (5 to 12 items)",
        items = Schema.obj(
          properties = mapOf(
            "id" to Schema.string(description = "Short unique part id like bom_1"),
            "name" to Schema.string(description = "Specific part name and model number"),
            "category" to Schema.enumeration(
              values = listOf("MCU", "SENSOR", "DISPLAY", "POWER", "ACTUATOR", "MECHANICAL", "PASSIVE"),
            ),
            "quantity" to Schema.integer(description = "Required quantity"),
            "unitPriceUsd" to Schema.double(description = "Estimated unit price in USD"),
            "specs" to Schema.string(description = "Key electrical or mechanical specifications"),
            "searchQuery" to Schema.string(description = "Exact part search string for electronics distributors"),
          ),
        ),
      ),
      "wiringNodes" to Schema.array(
        description = "Schematic block nodes (MCU, Power, Sensors, Outputs)",
        items = Schema.obj(
          properties = mapOf(
            "id" to Schema.string(description = "Node id like mcu, sensor_co2, display"),
            "label" to Schema.string(description = "Display label on schematic"),
            "role" to Schema.enumeration(
              values = listOf("MCU", "SENSOR", "POWER", "OUTPUT", "COMMUNICATION"),
            ),
            "pins" to Schema.array(
              items = Schema.string(),
              description = "Used pins on this module",
            ),
          ),
        ),
      ),
      "wiringConnections" to Schema.array(
        description = "Pin-to-pin wiring connections between wiringNodes",
        items = Schema.obj(
          properties = mapOf(
            "fromNode" to Schema.string(description = "Source node id"),
            "fromPin" to Schema.string(description = "Source pin label"),
            "toNode" to Schema.string(description = "Target node id"),
            "toPin" to Schema.string(description = "Target pin label"),
            "signalType" to Schema.enumeration(
              values = listOf("POWER", "GROUND", "DATA", "ANALOG", "PWM"),
            ),
            "wireColor" to Schema.string(description = "Hex color string for wire e.g. #EF4444 or #38BDF8"),
            "note" to Schema.string(description = "Connection note such as 3.3V rail or I2C SDA"),
          ),
        ),
      ),
      "assemblySteps" to Schema.array(
        description = "Sequential step-by-step physical assembly and testing instructions (5 to 8 steps)",
        items = Schema.obj(
          properties = mapOf(
            "stepNumber" to Schema.integer(description = "1-based step index"),
            "title" to Schema.string(description = "Short step title"),
            "description" to Schema.string(description = "Clear physical assembly and verification instruction"),
            "toolsNeeded" to Schema.string(description = "Required tools for this step"),
            "safetyNote" to Schema.string(description = "Safety or polarity check note"),
          ),
        ),
      ),
      "designNotes" to Schema.array(
        items = Schema.string(),
        description = "3 to 5 practical engineering considerations (pull-up resistors, decoupling, thermal/current limits)",
      ),
    ),
  )

  private val systemPrompt = content {
    text(
      "You are Blueprint, an expert principal hardware, embedded systems, and mechanical CAD engineer. " +
        "Design realistic, buildable, electrically valid hardware prototypes using real off-the-shelf modules " +
        "(e.g., ESP32-S3, RP2040, Arduino Nano, BME280, SCD41, SSD1306, TP4056, SG90, TMC2209). " +
        "Ensure voltage compatibility (3.3V vs 5V logic), exact matching pin numbers between wiringConnections and firmwareCode, " +
        "accurate millimeter enclosure dimensions that physically fit the selected boards, and realistic distributor pricing.",
    )
  }

  private fun structuredConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = blueprintSchema
    maxOutputTokens = 8192
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryStructuredModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = structuredConfig(ThinkingLevel.LOW),
      systemInstruction = systemPrompt,
    )
  }

  private val fallbackStructuredModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
      systemInstruction = systemPrompt,
    )
  }

  private fun chatConfig(level: ThinkingLevel) = generationConfig {
    maxOutputTokens = 2048
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryChatModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = chatConfig(ThinkingLevel.LOW),
      systemInstruction = content {
        text(
          "You are Blueprint Advisor, a concise senior hardware and firmware engineer. " +
            "Help the user debug wiring, swap components, adjust power budgets, or adapt enclosure CAD specs based on their active project blueprint.",
        )
      },
    )
  }

  private val fallbackChatModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = chatConfig(ThinkingLevel.MINIMAL),
      systemInstruction = content {
        text(
          "You are Blueprint Advisor, a concise senior hardware and firmware engineer. " +
            "Help the user debug wiring, swap components, adjust power budgets, or adapt enclosure CAD specs based on their active project blueprint.",
        )
      },
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun generateBlueprint(
    prompt: String,
    constraints: HardwareConstraints,
    onProgressCharCount: (Int) -> Unit = {},
  ): HardwareBlueprint {
    val fullPrompt = buildString {
      appendLine("Design a complete buildable hardware project blueprint for:")
      appendLine("Project Request: ${prompt.trim()}")
      appendLine()
      appendLine("Engineering Constraints:")
      appendLine("- Preferred Microcontroller: ${constraints.mcuPreference}")
      appendLine("- Power Source: ${constraints.powerPreference}")
      appendLine("- Enclosure / Fabrication: ${constraints.enclosurePreference}")
      appendLine("- Target Budget Tier: ${constraints.budgetTier}")
      appendLine()
      appendLine("Ensure all wiringConnections reference node IDs declared in wiringNodes, and firmwareCode uses the exact GPIO pins from wiringConnections.")
    }

    val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(fullPrompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          buffer.append(delta)
          onProgressCharCount(buffer.length)
        }
      }
      buffer.toString()
    }

    require(jsonString.isNotBlank()) { "Gemini returned an empty blueprint response." }
    return parseBlueprintJson(jsonString, prompt)
  }

  suspend fun refineBlueprint(
    existing: HardwareBlueprint,
    refinementPrompt: String,
    onProgressCharCount: (Int) -> Unit = {},
  ): HardwareBlueprint {
    val fullPrompt = buildString {
      appendLine("Update and refine the following existing hardware blueprint according to the user's change request.")
      appendLine()
      appendLine("Existing Project Title: ${existing.title}")
      appendLine("Original Prompt: ${existing.prompt}")
      appendLine("Current MCU: ${existing.mcuName}, Power: ${existing.powerSource}")
      appendLine("Current Enclosure: ${existing.enclosureWidthMm}x${existing.enclosureDepthMm}x${existing.enclosureHeightMm} mm (${existing.enclosureMaterial})")
      appendLine("Current BOM parts: ${existing.bomItems.joinToString { "${it.quantity}x ${it.name}" }}")
      appendLine()
      appendLine("Requested Modification: ${refinementPrompt.trim()}")
      appendLine()
      appendLine("Regenerate the complete updated blueprint JSON reflecting this modification across BOM, wiring, enclosure dimensions, assembly steps, and firmware.")
    }

    val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(fullPrompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          buffer.append(delta)
          onProgressCharCount(buffer.length)
        }
      }
      buffer.toString()
    }

    require(jsonString.isNotBlank()) { "Gemini returned an empty refinement response." }
    val parsed = parseBlueprintJson(jsonString, "${existing.prompt} | Refined: $refinementPrompt")
    return parsed.copy(
      id = existing.id,
      userId = existing.userId,
      starred = existing.starred,
      createdAt = existing.createdAt,
    )
  }

  fun streamAdvisorReply(
    blueprint: HardwareBlueprint,
    history: List<Pair<String, String>>,
    question: String,
  ): Flow<String> = flow {
    val contextPreamble = buildString {
      appendLine("Active Hardware Blueprint Context:")
      appendLine("Title: ${blueprint.title}")
      appendLine("MCU: ${blueprint.mcuName} | Power: ${blueprint.powerSource}")
      appendLine("BOM: ${blueprint.bomItems.joinToString { "${it.quantity}x ${it.name} (${it.specs})" }}")
      appendLine("Wiring: ${blueprint.wiringConnections.joinToString { "${it.fromNode}.${it.fromPin}->${it.toNode}.${it.toPin} (${it.signalType})" }}")
      appendLine("Enclosure: ${blueprint.enclosureWidthMm}x${blueprint.enclosureDepthMm}x${blueprint.enclosureHeightMm}mm ${blueprint.enclosureMaterial}")
      appendLine()
      appendLine("User question: $question")
    }

    val chatHistory: List<Content> = history.map { (role, msg) ->
      content(role) { text(msg) }
    }

    val fullReply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
      val chat = model.startChat(history = chatHistory)
      val accumulated = StringBuilder()
      chat.sendMessageStream(contextPreamble).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          emit(accumulated.toString())
        }
      }
      accumulated.toString()
    }
    if (fullReply.isBlank()) {
      throw IllegalStateException("Advisor returned an empty response.")
    }
  }

  private fun parseBlueprintJson(jsonString: String, originalPrompt: String): HardwareBlueprint {
    val root = JSONObject(jsonString)

    val bomArray = root.optJSONArray("bomItems") ?: JSONArray()
    val bomItems = (0 until minOf(bomArray.length(), 40)).map { idx ->
      val item = bomArray.getJSONObject(idx)
      BomItem(
        id = item.optString("id", "bom_${idx + 1}").ifBlank { "bom_${idx + 1}" }.take(64),
        name = item.optString("name", "Component ${idx + 1}").take(120),
        category = BomCategory.safeFrom(item.optString("category", "PASSIVE")).name,
        quantity = item.optLong("quantity", 1L).coerceIn(1L, 1000L),
        unitPriceUsd = item.optDouble("unitPriceUsd", 0.0).coerceIn(0.0, 100000.0),
        specs = item.optString("specs", "").take(240),
        searchQuery = item.optString("searchQuery", item.optString("name", "")).take(160),
        sourced = false,
      )
    }

    val nodesArray = root.optJSONArray("wiringNodes") ?: JSONArray()
    val wiringNodes = (0 until minOf(nodesArray.length(), 25)).map { idx ->
      val node = nodesArray.getJSONObject(idx)
      val pinsJson = node.optJSONArray("pins") ?: JSONArray()
      val pins = (0 until minOf(pinsJson.length(), 16)).map { p ->
        pinsJson.optString(p, "").take(40)
      }.filter { it.isNotBlank() }
      WiringNode(
        id = node.optString("id", "node_${idx + 1}").ifBlank { "node_${idx + 1}" }.take(64),
        label = node.optString("label", "Module ${idx + 1}").take(80),
        role = node.optString("role", "SENSOR").take(40),
        pins = pins,
      )
    }

    val connArray = root.optJSONArray("wiringConnections") ?: JSONArray()
    val wiringConnections = (0 until minOf(connArray.length(), 60)).map { idx ->
      val conn = connArray.getJSONObject(idx)
      val sig = SignalType.safeFrom(conn.optString("signalType", "DATA"))
      val defaultColor = when (sig) {
        SignalType.POWER -> "#EF4444"
        SignalType.GROUND -> "#94A3B8"
        SignalType.DATA -> "#38BDF8"
        SignalType.ANALOG -> "#F59E0B"
        SignalType.PWM -> "#10B981"
      }
      WiringConnection(
        fromNode = conn.optString("fromNode", "").take(64),
        fromPin = conn.optString("fromPin", "").take(40),
        toNode = conn.optString("toNode", "").take(64),
        toPin = conn.optString("toPin", "").take(40),
        signalType = sig.name,
        wireColor = conn.optString("wireColor", defaultColor).ifBlank { defaultColor }.take(24),
        note = conn.optString("note", "").take(160),
      )
    }

    val stepsArray = root.optJSONArray("assemblySteps") ?: JSONArray()
    val assemblySteps = (0 until minOf(stepsArray.length(), 30)).map { idx ->
      val step = stepsArray.getJSONObject(idx)
      AssemblyStep(
        stepNumber = step.optLong("stepNumber", (idx + 1).toLong()).coerceIn(1L, 100L),
        title = step.optString("title", "Step ${idx + 1}").take(120),
        description = step.optString("description", "").take(1000),
        toolsNeeded = step.optString("toolsNeeded", "").take(200),
        safetyNote = step.optString("safetyNote", "").take(300),
        completed = false,
      )
    }

    val notesArray = root.optJSONArray("designNotes") ?: JSONArray()
    val designNotes = (0 until minOf(notesArray.length(), 20)).mapNotNull { idx ->
      notesArray.optString(idx, "").takeIf { it.isNotBlank() }?.take(300)
    }

    val computedElectronicsCost = bomItems
      .filter { it.category != BomCategory.MECHANICAL.name }
      .sumOf { it.unitPriceUsd * it.quantity }
    val computedMechanicalCost = bomItems
      .filter { it.category == BomCategory.MECHANICAL.name }
      .sumOf { it.unitPriceUsd * it.quantity }

    val electronicsCost = root.optDouble("electronicsCostUsd", computedElectronicsCost)
      .let { if (it <= 0.0 && computedElectronicsCost > 0.0) computedElectronicsCost else it }
      .coerceIn(0.0, 100000.0)
    val mechanicalCost = root.optDouble("mechanicalCostUsd", computedMechanicalCost)
      .coerceIn(0.0, 100000.0)

    return HardwareBlueprint(
      title = root.optString("title", "Hardware Blueprint").ifBlank { "Hardware Blueprint" }.take(120),
      prompt = originalPrompt.ifBlank { "Custom hardware build" }.take(1500),
      summary = root.optString("summary", "Complete hardware architecture.").ifBlank { "Complete hardware architecture." }.take(3000),
      difficulty = BuildDifficulty.safeFrom(root.optString("difficulty", "INTERMEDIATE")).name,
      estimatedTimeHours = root.optDouble("estimatedTimeHours", 3.0).coerceIn(0.0, 10000.0),
      mcuName = root.optString("mcuName", "ESP32-S3").ifBlank { "ESP32-S3" }.take(120),
      powerSource = root.optString("powerSource", "USB-C 5V").ifBlank { "USB-C 5V" }.take(120),
      electronicsCostUsd = electronicsCost,
      mechanicalCostUsd = mechanicalCost,
      enclosureSummary = root.optString("enclosureSummary", "").take(2000),
      enclosureWidthMm = root.optDouble("enclosureWidthMm", 90.0).coerceIn(0.0, 5000.0),
      enclosureDepthMm = root.optDouble("enclosureDepthMm", 60.0).coerceIn(0.0, 5000.0),
      enclosureHeightMm = root.optDouble("enclosureHeightMm", 35.0).coerceIn(0.0, 5000.0),
      enclosureMaterial = root.optString("enclosureMaterial", "Matte PETG (0.2mm)").take(150),
      firmwareLanguage = root.optString("firmwareLanguage", "Arduino C++").take(80),
      firmwareCode = root.optString("firmwareCode", "").take(30000),
      bomItems = bomItems,
      wiringNodes = wiringNodes,
      wiringConnections = wiringConnections,
      assemblySteps = assemblySteps,
      designNotes = designNotes,
      starred = false,
    )
  }
}
