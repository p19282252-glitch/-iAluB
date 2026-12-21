package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HardwareBlueprint
import com.example.data.model.SignalType
import com.example.data.model.WiringConnection
import com.example.data.model.WiringNode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBlueprintColors
import com.example.ui.theme.WireAnalogAmber
import com.example.ui.theme.WireDataCyan
import com.example.ui.theme.WireGroundSlate
import com.example.ui.theme.WirePowerRed
import com.example.ui.theme.WirePwmEmerald
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

fun signalColor(signalType: String): Color = when (SignalType.safeFrom(signalType)) {
  SignalType.POWER -> WirePowerRed
  SignalType.GROUND -> WireGroundSlate
  SignalType.DATA -> WireDataCyan
  SignalType.ANALOG -> WireAnalogAmber
  SignalType.PWM -> WirePwmEmerald
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveSchematicCanvas(
  nodes: List<WiringNode>,
  connections: List<WiringConnection>,
  modifier: Modifier = Modifier,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  var selectedSignalFilter by remember { mutableStateOf<SignalType?>(null) }

  val textMeasurer = rememberTextMeasurer()
  val surfaceColor = LocalBlueprintColors.current.codeSurface
  val gridColor = LocalBlueprintColors.current.gridLine
  val nodeFill = MaterialTheme.colorScheme.surfaceContainerHigh
  val mcuFill = MaterialTheme.colorScheme.primaryContainer
  val nodeStroke = MaterialTheme.colorScheme.primary
  val secondaryStroke = MaterialTheme.colorScheme.outline
  val labelColor = MaterialTheme.colorScheme.onSurface

  val filteredConnections = remember(connections, selectedSignalFilter) {
    if (selectedSignalFilter == null) {
      connections
    } else {
      connections.filter { SignalType.safeFrom(it.signalType) == selectedSignalFilter }
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Signal Legend & Filter Strip
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = selectedSignalFilter == null,
        onClick = { selectedSignalFilter = null },
        label = { Text("ALL (${connections.size})", style = MaterialTheme.typography.labelMedium) },
      )
      SignalType.entries.forEach { sig ->
        val count = connections.count { SignalType.safeFrom(it.signalType) == sig }
        if (count > 0) {
          FilterChip(
            selected = selectedSignalFilter == sig,
            onClick = {
              selectedSignalFilter = if (selectedSignalFilter == sig) null else sig
            },
            leadingIcon = {
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .background(signalColor(sig.name), MaterialTheme.shapes.extraSmall),
              )
            },
            label = { Text("${sig.label} ($count)", style = MaterialTheme.typography.labelMedium) },
          )
        }
      }
    }

    // Zoomable Schematic Canvas
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .height(320.dp),
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      color = surfaceColor,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.large)
            .pointerInput(Unit) {
              detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(0.65f, 2.5f)
                panOffset = Offset(
                  x = (panOffset.x + pan.x).coerceIn(-600f, 600f),
                  y = (panOffset.y + pan.y).coerceIn(-450f, 450f),
                )
              }
            },
        ) {
          // Draw Schematic Grid
          val step = 28f
          var gx = 0f
          while (gx < size.width) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.8f)
            gx += step
          }
          var gy = 0f
          while (gy < size.height) {
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.8f)
            gy += step
          }

          if (nodes.isEmpty()) return@Canvas

          withTransform({
            translate(
              left = size.width / 2f + panOffset.x,
              top = size.height / 2f + panOffset.y,
            )
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
          }) {
            val mcuNode = nodes.firstOrNull { it.role.equals("MCU", ignoreCase = true) } ?: nodes.first()
            val peripherals = nodes.filter { it.id != mcuNode.id }

            val nodeRects = mutableMapOf<String, Pair<Offset, Size>>()
            val mcuSize = Size(230f, 130f)
            val mcuTopLeft = Offset(-mcuSize.width / 2f, -mcuSize.height / 2f)
            nodeRects[mcuNode.id] = mcuTopLeft to mcuSize

            val radiusX = (size.width * 0.36f).coerceAtLeast(240f)
            val radiusY = (size.height * 0.36f).coerceAtLeast(165f)
            val periphSize = Size(195f, 88f)

            peripherals.forEachIndexed { idx, node ->
              val angle = (2.0 * Math.PI * idx / peripherals.size.coerceAtLeast(1)) - Math.PI / 2.0
              val cx = (cos(angle) * radiusX).toFloat()
              val cy = (sin(angle) * radiusY).toFloat()
              nodeRects[node.id] = Offset(cx - periphSize.width / 2f, cy - periphSize.height / 2f) to periphSize
            }

            // Draw Routed Connections First
            filteredConnections.forEachIndexed { index, conn ->
              val fromRect = nodeRects[conn.fromNode]
              val toRect = nodeRects[conn.toNode]
              if (fromRect != null && toRect != null) {
                val start = Offset(
                  fromRect.first.x + fromRect.second.width / 2f,
                  fromRect.first.y + fromRect.second.height / 2f,
                )
                val end = Offset(
                  toRect.first.x + toRect.second.width / 2f,
                  toRect.first.y + toRect.second.height / 2f,
                )
                val jitter = ((index % 5) - 2) * 10f
                val midX = (start.x + end.x) / 2f + jitter
                val path = Path().apply {
                  moveTo(start.x, start.y)
                  cubicTo(midX, start.y, midX, end.y, end.x, end.y)
                }
                val wireCol = signalColor(conn.signalType)
                drawPath(
                  path = path,
                  color = wireCol.copy(alpha = 0.85f),
                  style = Stroke(width = 3.2f),
                )
              }
            }

            // Draw Node Blocks
            nodes.forEach { node ->
              val rect = nodeRects[node.id] ?: return@forEach
              val (topLeft, boxSize) = rect
              val isMcu = node.id == mcuNode.id

              drawRoundRect(
                color = if (isMcu) mcuFill else nodeFill,
                topLeft = topLeft,
                size = boxSize,
                cornerRadius = CornerRadius(14f, 14f),
              )
              drawRoundRect(
                color = if (isMcu) nodeStroke else secondaryStroke,
                topLeft = topLeft,
                size = boxSize,
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = if (isMcu) 3f else 2f),
              )

              val roleResult = textMeasurer.measure(
                text = node.role,
                style = TextStyle(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = nodeStroke,
                ),
              )
              drawText(
                textLayoutResult = roleResult,
                topLeft = Offset(topLeft.x + 14f, topLeft.y + 10f),
              )

              val titleResult = textMeasurer.measure(
                text = node.label.take(22),
                style = TextStyle(
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = labelColor,
                ),
              )
              drawText(
                textLayoutResult = titleResult,
                topLeft = Offset(topLeft.x + 14f, topLeft.y + 30f),
              )

              val pinSummary = node.pins.take(3).joinToString(" · ")
              if (pinSummary.isNotBlank()) {
                val pinsResult = textMeasurer.measure(
                  text = pinSummary.take(26),
                  style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = labelColor.copy(alpha = 0.72f),
                  ),
                )
                drawText(
                  textLayoutResult = pinsResult,
                  topLeft = Offset(topLeft.x + 14f, topLeft.y + boxSize.height - 26f),
                )
              }
            }
          }
        }

        // Zoom / Center Controls Overlay
        Row(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(10.dp)
            .background(
              MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
              MaterialTheme.shapes.medium,
            ),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { scale = (scale - 0.25f).coerceAtLeast(0.65f) },
            modifier = Modifier.testTag("schematic_zoom_out"),
          ) {
            Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out schematic")
          }
          IconButton(
            onClick = {
              scale = 1f
              panOffset = Offset.Zero
            },
            modifier = Modifier.testTag("schematic_reset_view"),
          ) {
            Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Reset schematic view")
          }
          IconButton(
            onClick = { scale = (scale + 0.25f).coerceAtMost(2.5f) },
            modifier = Modifier.testTag("schematic_zoom_in"),
          ) {
            Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in schematic")
          }
        }
      }
    }
  }
}

@Composable
fun MechanicalCadOrthographicView(
  blueprint: HardwareBlueprint,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  val canvasBg = LocalBlueprintColors.current.codeSurface
  val gridColor = LocalBlueprintColors.current.gridLine
  val cadCyan = MaterialTheme.colorScheme.primary
  val dimAmber = LocalBlueprintColors.current.warning
  val textColor = Color(0xFFEAF2FA)

  val widthMm = blueprint.enclosureWidthMm.coerceAtLeast(20.0).toFloat()
  val depthMm = blueprint.enclosureDepthMm.coerceAtLeast(20.0).toFloat()
  val heightMm = blueprint.enclosureHeightMm.coerceAtLeast(10.0).toFloat()

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .height(270.dp),
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    color = canvasBg,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Fine CAD Grid
      val step = 24f
      var gx = 0f
      while (gx < size.width) {
        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.7f)
        gx += step
      }
      var gy = 0f
      while (gy < size.height) {
        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.7f)
        gy += step
      }

      // Left Half: TOP VIEW (Width x Depth)
      // Right Half: FRONT ELEVATION (Width x Height)
      val leftRegionCenterX = size.width * 0.28f
      val rightRegionCenterX = size.width * 0.74f
      val centerY = size.height * 0.52f

      val maxDim = maxOf(widthMm, depthMm, heightMm, 1f)
      val pxPerMm = (minOf(size.width * 0.34f, size.height * 0.56f) / maxDim).coerceIn(0.4f, 4.5f)

      val topW = (widthMm * pxPerMm).coerceIn(70f, size.width * 0.38f)
      val topD = (depthMm * pxPerMm).coerceIn(50f, size.height * 0.54f)
      val frontW = topW
      val frontH = (heightMm * pxPerMm).coerceIn(36f, size.height * 0.48f)

      val topRectLeft = Offset(leftRegionCenterX - topW / 2f, centerY - topD / 2f)
      val frontRectLeft = Offset(rightRegionCenterX - frontW / 2f, centerY - frontH / 2f)

      // Top View Header
      drawText(
        textMeasurer.measure(
          "TOP PLAN VIEW",
          TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = cadCyan),
        ),
        topLeft = Offset(topRectLeft.x, 18f),
      )

      // Outer & Inner Enclosure Wall (Top View)
      drawRoundRect(
        color = cadCyan.copy(alpha = 0.10f),
        topLeft = topRectLeft,
        size = Size(topW, topD),
        cornerRadius = CornerRadius(12f, 12f),
      )
      drawRoundRect(
        color = cadCyan,
        topLeft = topRectLeft,
        size = Size(topW, topD),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 2.5f),
      )
      val wallInset = 8f
      drawRoundRect(
        color = cadCyan.copy(alpha = 0.5f),
        topLeft = Offset(topRectLeft.x + wallInset, topRectLeft.y + wallInset),
        size = Size((topW - wallInset * 2).coerceAtLeast(20f), (topD - wallInset * 2).coerceAtLeast(20f)),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(
          width = 1.4f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
        ),
      )

      // Corner M3 Standoff Mounting Holes
      val holeOffset = 16f
      val holes = listOf(
        Offset(topRectLeft.x + holeOffset, topRectLeft.y + holeOffset),
        Offset(topRectLeft.x + topW - holeOffset, topRectLeft.y + holeOffset),
        Offset(topRectLeft.x + holeOffset, topRectLeft.y + topD - holeOffset),
        Offset(topRectLeft.x + topW - holeOffset, topRectLeft.y + topD - holeOffset),
      )
      holes.forEach { h ->
        drawCircle(color = dimAmber, radius = 4.5f, center = h, style = Stroke(width = 1.6f))
      }

      // Dimension Callout: Width & Depth
      val widthLabel = "${String.format(Locale.US, "%.0f", widthMm)} mm"
      val depthLabel = "${String.format(Locale.US, "%.0f", depthMm)} mm"
      drawLine(
        color = dimAmber,
        start = Offset(topRectLeft.x, topRectLeft.y + topD + 16f),
        end = Offset(topRectLeft.x + topW, topRectLeft.y + topD + 16f),
        strokeWidth = 1.5f,
      )
      drawText(
        textMeasurer.measure(
          widthLabel,
          TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = dimAmber),
        ),
        topLeft = Offset(leftRegionCenterX - 24f, topRectLeft.y + topD + 22f),
      )
      drawText(
        textMeasurer.measure(
          "D: $depthLabel",
          TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = textColor.copy(alpha = 0.8f)),
        ),
        topLeft = Offset(topRectLeft.x, topRectLeft.y - 20f),
      )

      // Front Elevation Header
      drawText(
        textMeasurer.measure(
          "FRONT ELEVATION",
          TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = cadCyan),
        ),
        topLeft = Offset(frontRectLeft.x, 18f),
      )

      // Front Elevation Box + USB-C Cutout Detail
      drawRoundRect(
        color = cadCyan.copy(alpha = 0.10f),
        topLeft = frontRectLeft,
        size = Size(frontW, frontH),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = cadCyan,
        topLeft = frontRectLeft,
        size = Size(frontW, frontH),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2.5f),
      )
      // Lid Split Seam
      drawLine(
        color = cadCyan.copy(alpha = 0.65f),
        start = Offset(frontRectLeft.x, frontRectLeft.y + frontH * 0.35f),
        end = Offset(frontRectLeft.x + frontW, frontRectLeft.y + frontH * 0.35f),
        strokeWidth = 1.4f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)),
      )
      // USB-C Port Cutout
      val portW = (frontW * 0.24f).coerceIn(18f, 36f)
      val portH = 11f
      drawRoundRect(
        color = dimAmber,
        topLeft = Offset(rightRegionCenterX - portW / 2f, frontRectLeft.y + frontH - 18f),
        size = Size(portW, portH),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 1.6f),
      )

      val heightLabel = "H: ${String.format(Locale.US, "%.0f", heightMm)} mm"
      drawText(
        textMeasurer.measure(
          heightLabel,
          TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = dimAmber),
        ),
        topLeft = Offset(frontRectLeft.x, frontRectLeft.y + frontH + 16f),
      )
    }
  }
}
