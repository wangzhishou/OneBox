package com.wanbaohe.periodic

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.core.interfaces.chemistry.Element
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.*
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val ROOM_K = 298
private const val MAX_K = 6200

@Composable
fun PeriodicTableScreen(component: PeriodicTableComponent) {
    val elements = component.table.elements
    val resources = LocalResources.current
    val locales = LocalConfiguration.current.locales
    val names = remember(locales) { resources.getStringArray(R.array.periodic_names).asList() }
    val families = remember(locales) { resources.getStringArray(R.array.periodic_families) }
    val phases = remember(locales) { resources.getStringArray(R.array.periodic_phases) }
    var number by rememberSaveable { mutableIntStateOf(26) }
    var layer by rememberSaveable { mutableStateOf(Layer.Families) }
    var kelvin by rememberSaveable { mutableIntStateOf(ROOM_K) }
    var highlight by remember { mutableStateOf(Highlight()) }
    var search by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    val selected = elements[number - 1]
    val temperature = if (layer == Layer.Phases) kelvin else ROOM_K
    val scheme = MaterialTheme.colorScheme
    val palette = remember(scheme) { Palette(scheme) }
    val scale = remember(layer, palette) { Scale(layer, elements, palette) }
    val scope = rememberCoroutineScope()
    val camera = remember(scope) { TableCamera(scope) }

    BaseScreen(
        title = stringResource(R.string.periodic_title),
        onGoBack = component.onGoBack,
        actions = {
            GlassIconButton(onClick = { search = true }) {
                Icon(Icons.Outlined.LineSearch, stringResource(R.string.search))
            }
            GlassIconButton(onClick = {
                camera.overview()
                highlight = Highlight()
            }) {
                Icon(Icons.Outlined.LineZoomOutMap, stringResource(R.string.periodic_overview))
            }
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 6.dp, end = 10.dp, bottom = 8.dp)) {
            val wide = maxWidth > 640.dp && maxWidth > maxHeight
            val zoomControls = !wide && maxHeight >= 532.dp
            val controls: @Composable () -> Unit = {
                LayerSelector(layer) {
                    layer = it
                    highlight = Highlight()
                }
                Legend(scale, families, phases, highlight) { highlight = it }
            }
            val grid: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier) {
                    if (!wide) controls()
                    GlassSurface(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        style = GlassStyle.Thin,
                        color = scheme.surfaceContainer,
                        borderWidth = 0.dp
                    ) {
                        PeriodicGrid(
                            camera, elements, names, selected, scale, kelvin, highlight,
                            onHighlight = { highlight = it },
                            onPick = {
                                if (number == it.number) details = true
                                number = it.number
                            },
                            modifier = Modifier.fillMaxSize().padding(end = 6.dp, bottom = 8.dp)
                        )
                    }
                    if (zoomControls) ZoomControls(camera, selected)
                }
            }
            val inspector: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier.verticalScroll(rememberScrollState())) {
                    if (wide) controls()
                    ElementPanel(
                        selected, names[number - 1], families[selected.family], phases, scale, temperature,
                        onDetails = { details = true },
                        onKelvin = { kelvin = it }
                    )
                }
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    grid(Modifier.weight(1f))
                    val panelWidth = (this@BoxWithConstraints.maxWidth * 0.36f).coerceIn(276.dp, 396.dp)
                    inspector(Modifier.width(panelWidth).align(Alignment.CenterVertically))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    grid(Modifier.weight(1f))
                    inspector(Modifier.fillMaxWidth().heightIn(max = this@BoxWithConstraints.maxHeight * 0.46f))
                }
            }
        }
    }
    ElementSearch(search, component.table, names, { search = false }) {
        search = false
        number = it.number
        highlight = Highlight()
        camera.focus(it)
    }
    ElementDetails(details, selected, names[number - 1], families[selected.family], temperature, phases) {
        details = false
    }
}

@Composable
private fun LayerSelector(layer: Layer, onLayer: (Layer) -> Unit) {
    DataSelector(
        value = layer,
        entries = Layer.entries,
        onValueChange = onLayer,
        title = null,
        titleIcon = null,
        itemContentText = { stringResource(it.label) },
        itemContentIcon = { item, _ -> when (item) {
            Layer.Families -> Icons.Outlined.LineScience
            Layer.Phases -> Icons.Outlined.LineThermostat
            else -> null
        } },
        spanCount = 1,
        behaveAsContainer = false,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun ZoomControls(camera: TableCamera, selected: Element) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        GlassIconButton(
            onClick = { camera.focus(selected, (camera.zoom - 1).coerceAtLeast(1f)) },
            enabled = camera.zoom > 1f
        ) {
            Icon(Icons.Outlined.LineZoomOut, stringResource(R.string.draw_zoom_out))
        }
        GlassTonalButton(
            onClick = camera::overview,
            shape = CircleShape, borderWidth = 0.dp,
            contentPadding = PaddingValues(horizontal = 20.dp)
        ) {
            Text("${(camera.zoom * 100).roundToInt()}%")
        }
        GlassIconButton(
            onClick = { camera.focus(selected, (camera.zoom + 1).coerceAtMost(5f)) },
            enabled = camera.zoom < 5f
        ) {
            Icon(Icons.Outlined.LineZoomIn, stringResource(R.string.draw_zoom_in))
        }
    }
}

@Composable
private fun Dot(ink: Color) {
    Box(Modifier.size(9.dp).background(ink, CircleShape))
}

@Composable
private fun Legend(
    scale: Scale,
    families: Array<String>,
    phases: Array<String>,
    highlight: Highlight,
    onHighlight: (Highlight) -> Unit,
) {
    val palette = scale.palette
    val strip = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp)
    when (scale.layer) {
        Layer.Families -> Row(
            strip.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            families.forEachIndexed { index, title ->
                val tone = palette.families[index]
                val active = highlight == Highlight(family = index)
                GlassFilterChip(
                    selected = active,
                    onClick = { onHighlight(if (active) Highlight() else Highlight(family = index)) },
                    label = { Text(title) },
                    leadingIcon = if (index > 0) {{ Dot(tone.ink) }} else null,
                    glassSelectedContainerColor = tone.container,
                    glassBorderWidth = 0.dp
                )
            }
        }
        Layer.Phases -> Row(
            strip.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            phases.forEachIndexed { i, text ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dot(palette.phases[i].ink)
                    Text(text, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        else -> Row(
            strip, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val brush = remember(palette) { Brush.horizontalGradient(palette.heat.map { it.container }) }
            Text(scale.min.display() + scale.layer.unit)
            Box(Modifier.weight(1f).height(12.dp).background(brush, CircleShape))
            Text(scale.max.display() + scale.layer.unit)
            Dot(palette.neutral.ink)
            Text(phases.last(), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ElementPanel(
    element: Element,
    name: String,
    family: String,
    phases: Array<String>,
    scale: Scale,
    kelvin: Int,
    onDetails: () -> Unit,
    onKelvin: (Int) -> Unit,
) {
    val tone = scale.tone(element, kelvin)
    val phase = element.phaseAt(kelvin)
    val thermal = scale.layer == Layer.Phases
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        color = tone.container,
        shape = MaterialTheme.shapes.extraLarge,
        borderWidth = 0.dp
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AtomPreview(
                    element, if (thermal) phase else null, kelvin, tone, scale.palette.families[1].ink,
                    Modifier.widthIn(max = 480.dp).fillMaxWidth(0.38f).aspectRatio(1f)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${element.number}  ·  $family",
                        style = MaterialTheme.typography.labelLarge,
                        color = tone.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${element.symbol}  $name",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when (scale.layer) {
                            Layer.Phases -> "${phases[phase.ordinal]}  ·  $kelvin K"
                            Layer.Families -> "${element.mass} u  ·  ${phases[phase.ordinal]}"
                            else -> stringResource(scale.layer.label) + "  " +
                                (scale.layer.value(element)?.let { it.display() + scale.layer.unit } ?: "—")
                        },
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
                    )
                    Text(
                        if (thermal) "≈ 1 atm" else remember(element) { element.shells.joinToString(" · ") },
                        style = MaterialTheme.typography.labelLarge, color = tone.ink
                    )
                }
                GlassIconButton(onClick = onDetails) {
                    Icon(Icons.Outlined.LineInfo, stringResource(R.string.periodic_details))
                }
            }
            if (thermal) TemperatureControl(kelvin, onKelvin)
        }
    }
}

@Composable
private fun TemperatureControl(kelvin: Int, onKelvin: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("1 K", fontSize = 12.sp)
        // Quadratic scale gives cryogenic transitions more room than a linear scale.
        GlassCustomSlider(
            value = sqrt(kelvin.toFloat() / MAX_K),
            onValueChange = { onKelvin((it * it * MAX_K).roundToInt().coerceAtLeast(1)) },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        Text("$MAX_K K", fontSize = 12.sp)
        GlassIconButton(onClick = { onKelvin(ROOM_K) }, showBackground = false) {
            Icon(Icons.Outlined.LineReplay, "$ROOM_K K")
        }
    }
}
