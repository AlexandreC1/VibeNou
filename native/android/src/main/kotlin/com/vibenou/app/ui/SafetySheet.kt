package com.vibenou.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vibenou.core.safety.Harm
import com.vibenou.core.safety.REPORT_LIMIT
import com.vibenou.core.safety.SafetyCase
import com.vibenou.core.safety.SafetyStep

@Composable
fun SafetySheet(
    case: SafetyCase,
    onStep: (SafetyStep) -> Unit,
    onHarm: (Harm) -> Unit,
    onWords: (String) -> Unit,
    onWithChat: (Boolean) -> Unit,
    onAlsoBlock: (Boolean) -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val copy = LocalCopy.current
    val name = case.person.name
    val head = Modifier.semantics { heading() }
    Sheet(onDismiss) {
        when (case.step) {
            SafetyStep.Menu -> {
                Words(name, Type.title(24), modifier = head.padding(bottom = 8.dp))
                MenuRow(Glyph.Alert, copy.report(name)) { onStep(SafetyStep.Report) }
                Rule()
                MenuRow(Glyph.Block, copy.block(name)) { onStep(SafetyStep.Block) }
                Rule()
                MenuRow(Glyph.Close, copy.close, onDismiss)
            }
            SafetyStep.Block -> {
                Words("${copy.block(name)}?", Type.title(24), modifier = head)
                Words(copy.blockNote, Type.body(17), modifier = Modifier.padding(top = 10.dp))
                Failure(case)
                Buttons(case, copy.blockIt, onBlock, onDismiss)
            }
            SafetyStep.Report -> Report(case, onHarm, onWords, onWithChat, onAlsoBlock, onReport, onDismiss)
            SafetyStep.Reported -> {
                Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                    Icon(Glyph.Check, size = 36.dp)
                    Words(if (case.person.isSample) copy.reportedSample else copy.reported, Type.title(24), modifier = Modifier.padding(top = 10.dp))
                    if (!case.person.isSample) Words(copy.reportedNote(name), Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(22.dp))
                MainAction(copy.close, Modifier.fillMaxWidth(), onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun Report(
    case: SafetyCase,
    onHarm: (Harm) -> Unit,
    onWords: (String) -> Unit,
    onWithChat: (Boolean) -> Unit,
    onAlsoBlock: (Boolean) -> Unit,
    onReport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val copy = LocalCopy.current
    Words(copy.report(case.person.name), Type.title(24), modifier = Modifier.semantics { heading() })
    Words(copy.danger, Type.body(16), Tone.Quiet, Modifier.padding(top = 6.dp))
    Words(copy.reportTitle, Type.body(18, strong = true), modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
    Column(Modifier.selectableGroup()) {
        Harm.entries.forEach { harm ->
            val note = if (harm == Harm.Money && case.harm == harm) copy.moneyWarning else null
            ChoiceRow(copy.harm(harm), note, harm == case.harm) { onHarm(harm) }
        }
    }
    Words(copy.reportWords, Type.body(16, strong = true), modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    LongField(case.words, copy.reportWords, REPORT_LIMIT, onWords)
    Spacer(Modifier.height(10.dp))
    if (case.hasChat) TickRow(copy.reportChat, copy.reportChatNote, case.withChat, onWithChat)
    TickRow(copy.alsoBlock, null, case.alsoBlock, onAlsoBlock)
    if (case.needsHarm) Trouble(copy.pickHarm, Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
    Failure(case)
    Buttons(case, copy.sendReport, onReport, onDismiss)
}

@Composable
private fun Failure(case: SafetyCase) {
    if (!case.failed) return
    val copy = LocalCopy.current
    Trouble(
        if (case.offline) copy.reportOffline else copy.photoChangeFailed,
        Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Buttons(case: SafetyCase, text: String, onGo: () -> Unit, onDismiss: () -> Unit) {
    val copy = LocalCopy.current
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SecondAction(copy.cancel, Modifier.weight(0.4f), onClick = onDismiss)
        MainAction(if (case.busy) copy.saving else text, Modifier.weight(0.6f), enabled = !case.busy, onClick = onGo)
    }
}

@Composable
private fun MenuRow(glyph: Glyph, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().press(onClick = onClick).heightIn(min = 56.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph)
        Words(text, Type.body(18, strong = true))
    }
}
