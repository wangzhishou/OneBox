package com.wanbaohe.periodic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.wanbaohe.core.interfaces.chemistry.Element
import com.wanbaohe.core.interfaces.chemistry.PeriodicTableService
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField

@Composable
internal fun ElementSearch(
    visible: Boolean,
    table: PeriodicTableService,
    names: List<String>,
    close: () -> Unit,
    pick: (Element) -> Unit
) {
    EnhancedModalBottomSheet(
        visible = visible, onDismiss = { if (!it) close() },
        title = stringResource(R.string.search), nestedScrollEnabled = true
    ) {
        val field = rememberTextFieldState()
        val query = field.text.toString()
        val results = remember(query, names) { table.search(query, names) }
        GlassOutlinedTextField(
            state = field, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.periodic_hint)) },
            lineLimits = TextFieldLineLimits.SingleLine
        )
        LazyColumn(Modifier.fillMaxWidth().height(440.dp).imePadding().navigationBarsPadding()) {
            if (results.isEmpty()) item(key = "empty", contentType = "empty") {
                Text(stringResource(R.string.periodic_empty), Modifier.padding(20.dp))
            }
            items(results, key = { it.number }, contentType = { "element" }) { element ->
                Row(
                    Modifier.fillMaxWidth().clickable { pick(element) }.padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(element.number.toString(), Modifier.width(46.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(element.symbol, Modifier.width(50.dp), fontWeight = FontWeight.Bold)
                    Text(names[element.number - 1], Modifier.weight(1f))
                    Text(element.mass, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
internal fun ElementDetails(
    visible: Boolean,
    element: Element,
    name: String,
    family: String,
    kelvin: Int,
    phases: Array<String>,
    close: () -> Unit
) {
    EnhancedModalBottomSheet(
        visible = visible, onDismiss = { if (!it) close() },
        title = "${element.number}  ·  ${element.symbol}  $name", nestedScrollEnabled = true
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 10.dp)) {
            Fact(R.string.periodic_family, family)
            Fact(R.string.periodic_period, element.period.toString())
            if (element.group > 0) Fact(R.string.periodic_group, element.group.toString())
            Fact(R.string.periodic_mass, "${element.mass} u")
            Fact(R.string.periodic_shells, element.shells.joinToString(" · "))
            Fact(R.string.periodic_phase, "${phases[element.phaseAt(kelvin).ordinal]}  ·  $kelvin K  ·  ≈ 1 atm")
            val sublimation = element.sublimationK
            if (sublimation != null) {
                Fact(R.string.periodic_sublimation, "${sublimation.display()} K")
            } else {
                Fact(R.string.periodic_melting, element.meltingK?.let { "${it.display()} K" })
                Fact(R.string.periodic_boiling, element.boilingK?.let { "${it.display()} K" })
            }
            Fact(R.string.periodic_negativity, element.electronegativity?.display())
            Fact(R.string.periodic_radius, element.radiusPm?.let { "${it.display()} pm" })
            Fact(R.string.periodic_ionization, element.ionizationEv?.let { "${it.display()} eV" })
            Text("PubChem  ·  CIAAW  ·  Wikidata", Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Fact(label: Int, value: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(label), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value ?: "—", fontWeight = FontWeight.Medium)
    }
}
