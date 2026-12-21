package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalBlueprintColors

@Composable
fun BlueprintGridBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val bgColor = MaterialTheme.colorScheme.background
  val primaryColor = MaterialTheme.colorScheme.primary
  val gridLineColor = LocalBlueprintColors.current.gridLine
  val majorGridColor = gridLineColor.copy(alpha = (gridLineColor.alpha * 1.8f).coerceAtMost(0.35f))

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(bgColor)
      .drawBehind {
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(
              primaryColor.copy(alpha = 0.12f),
              Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, 0f),
            radius = size.maxDimension * 0.65f,
          ),
        )

        val minorStep = 24.dp.toPx()
        val majorStep = minorStep * 5f

        var x = 0f
        var col = 0
        while (x <= size.width) {
          val isMajor = col % 5 == 0
          drawLine(
            color = if (isMajor) majorGridColor else gridLineColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = if (isMajor) 1.2f else 0.7f,
          )
          x += minorStep
          col++
        }

        var y = 0f
        var row = 0
        while (y <= size.height) {
          val isMajor = row % 5 == 0
          drawLine(
            color = if (isMajor) majorGridColor else gridLineColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = if (isMajor) 1.2f else 0.7f,
          )
          y += minorStep
          row++
        }
      },
    content = content,
  )
}
