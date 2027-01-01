package com.ai.assistance.operit.ui.hermes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser

/**
 * The line icon set of the approved design: 24px grid, 1.5 stroke, round caps.
 * Path data is the design's own SVG, so the phone draws the same shapes.
 */
object HermesIcons {

    private val cache = HashMap<String, Path>()

    private val data: Map<String, List<String>> = mapOf(
    "plus" to listOf("M12 5.2v13.6M5.2 12h13.6"),
    "up" to listOf("M12 19V5.6M5.8 11.6L12 5.4l6.2 6.2"),
    "stop" to listOf("M9.0 7.4H15A1.6 1.6 0 0 1 16.6 9.0V15A1.6 1.6 0 0 1 15 16.6H9.0A1.6 1.6 0 0 1 7.4 15V9.0A1.6 1.6 0 0 1 9.0 7.4Z"),
    "x" to listOf("M6.4 6.4l11.2 11.2M17.6 6.4L6.4 17.6"),
    "check" to listOf("M4.6 12.4l4.8 4.8L19.4 6.9"),
    "right" to listOf("M9.4 6l6 6-6 6"),
    "down" to listOf("M6 9.4l6 6 6-6"),
    "left" to listOf("M14.6 6l-6 6 6 6"),
    "menu" to listOf("M4 7h16M4 12h11M4 17h16"),
    "more" to listOf("M5.5 12h.01M12 12h.01M18.5 12h.01"),
    "chat" to listOf("M20.4 12.2c0 3.9-3.8 7-8.4 7-1 0-2-.14-2.9-.4L4.4 20l1.1-3.6A6.7 6.7 0 0 1 3.6 12.2c0-3.9 3.8-7 8.4-7s8.4 3.1 8.4 7z"),
    "layers" to listOf("M12 3.6l8.4 4.6-8.4 4.6L3.6 8.2z", "M3.6 12.6l8.4 4.6 8.4-4.6"),
    "sliders" to listOf("M4 7.4h8.6M17 7.4h3M4 16.6h3.4M11.8 16.6H20", "M12.7 7.4a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0 -4.2 0", "M7.5 16.6a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0 -4.2 0"),
    "book" to listOf("M4.4 5.4c0-1 .8-1.8 1.8-1.8h12.6v15.6H6.2c-1 0-1.8.8-1.8 1.8z", "M6.2 3.6v15.6"),
    "info" to listOf("M12 16.4v-5M12 7.9h.01", "M3.59 12.0a8.4 8.4 0 1 0 16.8 0a8.4 8.4 0 1 0 -16.8 0"),
    "folder" to listOf("M3.6 7.2c0-1 .8-1.8 1.8-1.8h3.6l1.9 2h7.7c1 0 1.8.8 1.8 1.8v8c0 1-.8 1.8-1.8 1.8H5.4c-1 0-1.8-.8-1.8-1.8z"),
    "file" to listOf("M13.6 3.6H7.4c-1 0-1.8.8-1.8 1.8v13.2c0 1 .8 1.8 1.8 1.8h9.2c1 0 1.8-.8 1.8-1.8V8.4z", "M13.6 3.6v4.8h4.8"),
    "term" to listOf("M7.4 9.6l2.8 2.8-2.8 2.8M12.4 15.2h4.2", "M6.2 4.6H17.8A2.6 2.6 0 0 1 20.4 7.19V16.79A2.6 2.6 0 0 1 17.8 19.4H6.2A2.6 2.6 0 0 1 3.6 16.79V7.19A2.6 2.6 0 0 1 6.2 4.6Z"),
    "search" to listOf("M19.4 19.4l-3.6-3.6", "M4.4 11.0a6.6 6.6 0 1 0 13.2 0a6.6 6.6 0 1 0 -13.2 0"),
    "clock" to listOf("M12 7.4V12l3 1.8", "M3.59 12.0a8.4 8.4 0 1 0 16.8 0a8.4 8.4 0 1 0 -16.8 0"),
    "list" to listOf("M8.4 6.4h11.2M8.4 12h11.2M8.4 17.6h11.2M4 6.4h.01M4 12h.01M4 17.6h.01"),
    "users" to listOf("M15.6 19.6v-1.8c0-1.9-1.6-3.4-3.5-3.4H7.4c-1.9 0-3.4 1.5-3.4 3.4v1.8", "M21 19.6v-1.8c0-1.5-1-2.9-2.5-3.3M15.6 4.6a3.4 3.4 0 0 1 0 6.8", "M6.4 8.0a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0 -6.8 0"),
    "shield" to listOf("M12 3.4l7.4 2.8v5.6c0 4.4-3 7.5-7.4 8.2-4.4-.7-7.4-3.8-7.4-8.2V6.2z"),
    "key" to listOf("M12.2 11.8L4.6 19.4M7.6 16.4l-2-2M10.2 13.8l-2-2", "M11.0 9.4a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0"),
    "globe" to listOf("M3.6 12h16.8M12 3.6c2.2 2.2 3.3 5.1 3.3 8.4s-1.1 6.2-3.3 8.4c-2.2-2.2-3.3-5.1-3.3-8.4s1.1-6.2 3.3-8.4z", "M3.59 12.0a8.4 8.4 0 1 0 16.8 0a8.4 8.4 0 1 0 -16.8 0"),
    "image" to listOf("M3.6 15.6l4.6-4.6 3.8 3.8 2.8-2.8 5.6 5.6", "M7.6 9.2a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0 -2.8 0", "M6.2 4.6H17.8A2.6 2.6 0 0 1 20.4 7.19V16.79A2.6 2.6 0 0 1 17.8 19.4H6.2A2.6 2.6 0 0 1 3.6 16.79V7.19A2.6 2.6 0 0 1 6.2 4.6Z"),
    "clip" to listOf("M19.6 11.2l-8 8a4.6 4.6 0 0 1-6.5-6.5l8.2-8.2a3.1 3.1 0 0 1 4.4 4.4l-8.1 8.1a1.7 1.7 0 0 1-2.4-2.4l7.3-7.3"),
    "mic" to listOf("M12 3.6a2.6 2.6 0 0 1 2.6 2.6v5.6a2.6 2.6 0 0 1-5.2 0V6.2A2.6 2.6 0 0 1 12 3.6z", "M5.6 11.4a6.4 6.4 0 0 0 12.8 0M12 17.8v2.6"),
    "code" to listOf("M8.6 6.4L4 12l4.6 5.6M15.4 6.4L20 12l-4.6 5.6"),
    "db" to listOf("M4.6 6.4v5.6c0 1.5 3.3 2.8 7.4 2.8s7.4-1.3 7.4-2.8V6.4M4.6 12v5.6c0 1.5 3.3 2.8 7.4 2.8s7.4-1.3 7.4-2.8V12", "M4.6 6.4a7.4 2.8 0 1 0 14.8 0a7.4 2.8 0 1 0 -14.8 0"),
    "eye" to listOf("M2.6 12S6.2 5.6 12 5.6 21.4 12 21.4 12 17.8 18.4 12 18.4 2.6 12 2.6 12z", "M9.2 12.0a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0"),
    "eyeoff" to listOf("M3.2 3.2l17.6 17.6", "M10.5 10.6a2.1 2.1 0 0 0 2.9 2.9", "M9.6 5.9A9.9 9.9 0 0 1 12 5.6c5.8 0 9.4 6.4 9.4 6.4a17.4 17.4 0 0 1-3.3 4M6.3 8.3A16.4 16.4 0 0 0 2.6 12s3.6 6.4 9.4 6.4c1.1 0 2.2-.2 3.2-.6"),
    "hand" to listOf("M9 11.4V6.4a1.4 1.4 0 0 1 2.8 0v4.6M11.8 10.6V5a1.4 1.4 0 0 1 2.8 0v6M14.6 11V7.4a1.4 1.4 0 0 1 2.8 0v6.2a5.6 5.6 0 0 1-5.6 5.6h-.8a5.6 5.6 0 0 1-4.6-2.6l-1.9-3.6a1.4 1.4 0 0 1 2.4-1.3l1.7 2.4"),
    "bell" to listOf("M6.4 9.6a5.6 5.6 0 0 1 11.2 0c0 4.4 1.8 5.4 1.8 5.4H4.6s1.8-1 1.8-5.4M10 19.4a2 2 0 0 0 4 0"),
    "phone" to listOf("M11 18h2", "M8.8 3.4H15.2A2.4 2.4 0 0 1 17.6 5.8V18.2A2.4 2.4 0 0 1 15.2 20.59H8.8A2.4 2.4 0 0 1 6.4 18.2V5.8A2.4 2.4 0 0 1 8.8 3.4Z"),
    "sparkle" to listOf("M12 3.6l1.7 4.7L18.4 10l-4.7 1.7L12 16.4l-1.7-4.7L5.6 10l4.7-1.7z"),
    "brain" to listOf("M9.4 4.6a2.8 2.8 0 0 0-2.8 2.8 2.6 2.6 0 0 0-1.6 2.4c0 .8.3 1.5.9 2a2.8 2.8 0 0 0-.9 2c0 1.5 1.2 2.7 2.7 2.7h1.7M14.6 4.6a2.8 2.8 0 0 1 2.8 2.8 2.6 2.6 0 0 1 1.6 2.4c0 .8-.3 1.5-.9 2 .6.5.9 1.2.9 2 0 1.5-1.2 2.7-2.7 2.7h-1.7M12 4.6v14.8"),
    "refresh" to listOf("M19.8 12a7.8 7.8 0 1 1-2.6-5.8", "M19.8 4.6v4.4h-4.4"),
    "dl" to listOf("M12 4.4v11M7.4 11.2L12 15.8l4.6-4.6M5 19.6h14"),
    "copy" to listOf("M5.4 15.4V6a2 2 0 0 1 2-2h7.4", "M10.6 8.6H17.4A2.0 2.0 0 0 1 19.4 10.6V17.4A2.0 2.0 0 0 1 17.4 19.4H10.6A2.0 2.0 0 0 1 8.6 17.4V10.6A2.0 2.0 0 0 1 10.6 8.6Z"),
    "target" to listOf("M3.59 12.0a8.4 8.4 0 1 0 16.8 0a8.4 8.4 0 1 0 -16.8 0", "M7.6 12.0a4.4 4.4 0 1 0 8.8 0a4.4 4.4 0 1 0 -8.8 0", "M11.0 12.0a1.0 1.0 0 1 0 2.0 0a1.0 1.0 0 1 0 -2.0 0"),
    "cal" to listOf("M3.6 10.2h16.8M8.4 3.6v3.4M15.6 3.6v3.4", "M6.2 5.4H17.8A2.6 2.6 0 0 1 20.4 8.0V17.79A2.6 2.6 0 0 1 17.8 20.4H6.2A2.6 2.6 0 0 1 3.6 17.79V8.0A2.6 2.6 0 0 1 6.2 5.4Z"),
    "route" to listOf("M8.6 18.4h5.8a3.6 3.6 0 0 0 0-7.2H9.6a3.6 3.6 0 0 1 0-7.2h5.8", "M4.2 18.4a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0", "M15.4 5.6a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0"),
    "cpu" to listOf("M10 3.6v3.8M14 3.6v3.8M10 16.6v3.8M14 16.6v3.8M3.6 10h3.8M3.6 14h3.8M16.6 10h3.8M16.6 14h3.8", "M9.2 7.4H14.8A1.8 1.8 0 0 1 16.6 9.2V14.8A1.8 1.8 0 0 1 14.8 16.6H9.2A1.8 1.8 0 0 1 7.4 14.8V9.2A1.8 1.8 0 0 1 9.2 7.4Z"),
    "gauge" to listOf("M4.4 17.6a8 8 0 1 1 15.2 0", "M12 17.6l3.6-5.4"),
    "hist" to listOf("M3.6 12a8.4 8.4 0 1 0 2.8-6.2", "M3.6 4.6v4.6h4.6", "M12 8.4V12l2.8 1.8"),
    "save" to listOf("M5.4 3.6h10.2l3.4 3.4v12a2 2 0 0 1-2 2H5.4a2 2 0 0 1-2-2V5.6a2 2 0 0 1 2-2z", "M8.4 3.6v4.6h6.4V3.6M8.4 21v-5.6h7.2V21"),
    "pin" to listOf("M12 17.6v3.4M8.4 3.6h7.2l-.9 5.4 2.7 2.8H6.6l2.7-2.8z"),
    "sheet" to listOf("M3.6 10h16.8M9.4 10v9.4M15 10v9.4", "M5.6 4.6H18.4A2.0 2.0 0 0 1 20.4 6.6V17.4A2.0 2.0 0 0 1 18.4 19.4H5.6A2.0 2.0 0 0 1 3.6 17.4V6.6A2.0 2.0 0 0 1 5.6 4.6Z"),
    "pdf" to listOf("M6.6 3.6h7.6l4.6 4.6v10.2a2 2 0 0 1-2 2H6.6a2 2 0 0 1-2-2V5.6a2 2 0 0 1 2-2z", "M14.2 3.6v4.6h4.6M8.4 14.8h1.8a1.4 1.4 0 0 0 0-2.8H8.4v5"),
    "doc" to listOf("M6.6 3.6h7.6l4.6 4.6v10.2a2 2 0 0 1-2 2H6.6a2 2 0 0 1-2-2V5.6a2 2 0 0 1 2-2z", "M14.2 3.6v4.6h4.6M8.4 13h7M8.4 16.6h4.6"),
    "slash" to listOf("M15 4.4L9 19.6"),
    "at" to listOf("M15.6 8.4v4.8a2.8 2.8 0 0 0 5.6 0v-1.2a9.2 9.2 0 1 0-3.6 7.3", "M8.4 12.0a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0"),
    "send" to listOf("M4.6 12.4l15.2-7.2-4.6 15.2-2.6-6.2z"),
    "lock" to listOf("M8.4 10.6V8a3.6 3.6 0 0 1 7.2 0v2.6", "M7.4 10.6H16.6A2.0 2.0 0 0 1 18.6 12.6V17.6A2.0 2.0 0 0 1 16.6 19.6H7.4A2.0 2.0 0 0 1 5.4 17.6V12.6A2.0 2.0 0 0 1 7.4 10.6Z"),
    "trash" to listOf("M4.6 7h14.8M10 11v5.6M14 11v5.6M6.4 7l1 11.4a2 2 0 0 0 2 1.8h5.2a2 2 0 0 0 2-1.8L17.6 7M9.4 7V4.4h5.2V7"),
    "edit" to listOf("M4.6 19.4h4L19.6 8.4l-4-4L4.6 15.4z"),
    "thumbs" to listOf("M7.4 11v8.4H4.6a1 1 0 0 1-1-1v-6.4a1 1 0 0 1 1-1zM7.4 11l3.8-6.6a1.9 1.9 0 0 1 2.8 1.9l-.9 4.7h4.6a1.9 1.9 0 0 1 1.9 2.3l-1.4 5.6a1.9 1.9 0 0 1-1.9 1.5H7.4"),
    "branch" to listOf("M6.4 8.6v6.8M17.6 10.6v1a3.6 3.6 0 0 1-3.6 3.6H8.6", "M4.2 6.4a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0", "M4.2 17.6a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0", "M15.4 8.4a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0"),
    "plug" to listOf("M9 3.6v4.8M15 3.6v4.8M6.4 8.4h11.2v3a5.6 5.6 0 0 1-11.2 0zM12 17v3.4"),
    "cloud" to listOf("M7 18.4a4 4 0 0 1-.5-8A5.6 5.6 0 0 1 17.2 9.6a4.4 4.4 0 0 1-.2 8.8z"),
    "user" to listOf("M5 19.6a7 7 0 0 1 14 0", "M8.4 8.0a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0"),
    "star" to listOf("M12 4l2.4 5 5.4.7-4 3.8 1 5.4-4.8-2.7-4.8 2.7 1-5.4-4-3.8 5.4-.7z"),
    )

    fun path(name: String): Path = cache.getOrPut(name) {
        val out = Path()
        for (d in data[name].orEmpty()) {
            val native: android.graphics.Path? = PathParser.createPathFromPathData(d)
            if (native != null) out.addPath(native.asComposePath())
        }
        out
    }
}

@Composable
fun HermesIcon(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    stroke: Float = 1.5f
) {
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        withTransform({ scale(k, k, Offset.Zero) }) {
            drawPath(
                path = HermesIcons.path(name),
                color = tint,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
