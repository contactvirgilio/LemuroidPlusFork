package com.swordfish.lemuroid.app.mobile.feature.main

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.BackupAccent
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFlowTitle
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelAccent
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelBackupFlowColors
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelFlowColors
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelPalette
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelFlow

/** One topic of the help: its heading and its lines, where `*words*` take the topic's colour. */
private class HelpTopic(val title: String, val lines: List<String>)

/** Reads the help text: a line starting with "# " opens a topic, the lines after it belong to it. */
private fun helpTopics(text: String): List<HelpTopic> =
    text.split("# ").map { it.trim() }.filter { it.isNotEmpty() }.map { topic ->
        val lines = topic.lines().map { it.trim() }.filter { it.isNotEmpty() }
        HelpTopic(lines.first(), lines.drop(1))
    }

/** Every other piece between the stars is a coloured one. */
private fun coloured(
    line: String,
    color: Color,
): AnnotatedString =
    buildAnnotatedString {
        line.split("*").forEachIndexed { index, piece ->
            if (index % 2 == 1) withStyle(SpanStyle(color = color)) { append(piece) } else append(piece)
        }
    }

/** Help, one colour per topic with the words that matter in it (owner's pick B, 2026-12-30). */
@Composable
fun HelpContent() {
    val text = stringResource(R.string.help_text)
    val topics = remember(text) { helpTopics(text) }
    val pixel = PixelStyleSetting.enabled
    val plain = MaterialTheme.colorScheme.onSurface
    // Titles like Home's Recent games and Discover (owner, 2026-12-31): all move together.
    val flow = if (pixel) rememberPixelFlow() else null
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        topics.forEachIndexed { index, topic ->
            val color =
                when {
                    // The last one is Backup, in the colour of its card in Settings.
                    index == topics.lastIndex -> if (pixel) pixelAccent(BackupAccent) else BackupAccent
                    pixel -> pixelPalette(index)
                    else -> LEMUROID_COLOURS[index % LEMUROID_COLOURS.size]
                }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        // Lets a controller or remote move down the topics, which scrolls to them.
                        .focusable()
                        .drawBehind {
                            val block = 5.dp.toPx()
                            if (pixel) {
                                var y = 0f
                                while (y < size.height) {
                                    drawRect(color, Offset(0f, y), Size(block, minOf(block * 1.2f, size.height - y)))
                                    y += block * 2f
                                }
                            } else {
                                drawRect(color, size = Size(block, size.height))
                            }
                        }
                        .padding(start = 18.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (flow != null) {
                    val colors = if (index == topics.lastIndex) pixelBackupFlowColors() else pixelFlowColors(index)
                    PixelFlowTitle(topic.title, TOPIC_ICONS.getOrNull(index), colors, flow)
                } else {
                    Text(
                        text = topic.title,
                        color = color,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                topic.lines.forEach { line ->
                    val shown = remember(line, color) { coloured(line, color) }
                    Text(text = shown, style = MaterialTheme.typography.bodyMedium, color = plain.copy(alpha = 0.85f))
                }
            }
        }
    }
}

/** The topics' icons, 11 x 11 and in the order of the text. */
private val TOPIC_ICONS =
    listOf(
        // where to put games
        listOf(
            "...........",
            ".####......",
            "#....#.....",
            "#.....#####",
            "#.........#",
            "#....#....#",
            "#....#....#",
            "#..#####..#",
            "#...###...#",
            "#....#....#",
            "###########",
        ),
        // games missing
        listOf(
            "...####....",
            "..#....#...",
            ".#......#..",
            ".#......#..",
            ".#......#..",
            ".#......#..",
            "..#....#...",
            "...#####...",
            ".......##..",
            "........##.",
            ".........##",
        ),
        // the Lemuroid folder
        listOf(
            "...........",
            ".####......",
            "######.....",
            "###########",
            "###########",
            "###########",
            "###########",
            "###########",
            "###########",
            "###########",
            "...........",
        ),
        // more than one disc
        listOf(
            "...#####...",
            "..#.....#..",
            ".#...##..#.",
            "#......#..#",
            "#...###...#",
            "#...#.#...#",
            "#...###...#",
            "#.........#",
            ".#.......#.",
            "..#.....#..",
            "...#####...",
        ),
        // tips
        listOf(
            "...#####...",
            "..#.....#..",
            ".#.......#.",
            ".#...#...#.",
            ".#..#.#..#.",
            "..#..#..#..",
            "...#.#.#...",
            "...#####...",
            "...........",
            "...#####...",
            "....###....",
        ),
        // backup
        listOf(
            "###########",
            "#.........#",
            "###########",
            ".#.......#.",
            ".#.......#.",
            ".#..###..#.",
            ".#.......#.",
            ".#.......#.",
            ".#.......#.",
            ".#.......#.",
            ".#########.",
        ),
    )

/** The settings cards' colours, in the same order as the Pixel palette. */
private val LEMUROID_COLOURS =
    listOf(Color(0xFFED93B1), Color(0xFFEF9F27), Color(0xFF5DCAA5), Color(0xFF85B7EB), Color(0xFFAFA9EC))
