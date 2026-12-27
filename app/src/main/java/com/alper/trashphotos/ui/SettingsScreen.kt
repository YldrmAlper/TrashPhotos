package com.alper.trashphotos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.data.JunkSignal
import com.alper.trashphotos.scan.FilterThresholds
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val t by vm.thresholds.collectAsStateWithLifecycle()
    val candidateCount by vm.candidateCount.collectAsStateWithLifecycle()
    val keptCount by vm.keptCount.collectAsStateWithLifecycle()
    var confirmResetAll by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Ayarlar", onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CandidateCard(t, candidateCount, vm::updateThresholds)

            Panel {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Setting(
                        "Tarama süresi", "${t.timeLimitMinutes} dk", t.timeLimitMinutes, 5..60 step 5, "Kısa", "Uzun",
                    ) { vm.updateThresholds(t.copy(timeLimitMinutes = it)) }
                    Setting(
                        "Benzer fotoğraf eşleşmesi", "${t.dupHammingMax}", t.dupHammingMax, 2..8 step 1, "Katı", "Geniş",
                    ) { vm.updateThresholds(t.copy(dupHammingMax = it)) }
                }
            }

            OutlinedButton(
                onClick = { vm.updateThresholds(FilterThresholds()) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Varsayılanlara sıfırla")
            }

            Panel {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("'Kalsın' işaretleri", fontWeight = FontWeight.Medium)
                    OutlinedButton(
                        onClick = {
                            vm.resetRecentKept { count ->
                                resetMessage = if (count == 0) "Son 1 saatte 'Kalsın' işaretlenen yok."
                                else "Son 1 saatteki %,d fotoğraf tekrar incelemeye açıldı.".format(count)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Son 1 saatte 'Kalsın' denilenleri geri aç")
                    }
                    OutlinedButton(
                        onClick = { confirmResetAll = true },
                        enabled = keptCount > 0,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Tüm 'Kalsın' işaretlerini sıfırla (%,d foto)".format(keptCount))
                    }
                    resetMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (confirmResetAll) {
        AlertDialog(
            onDismissRequest = { confirmResetAll = false },
            title = { Text("Tüm 'Kalsın' işaretleri sıfırlansın mı?") },
            text = { Text("%,d fotoğraf tekrar kaydırma destesinde görünmeye başlayacak. Çöp kuyruğu ve istatistikler etkilenmez.".format(keptCount)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetAll = false
                        vm.resetAllKept { count ->
                            resetMessage = "%,d fotoğraf tekrar incelemeye açıldı.".format(count)
                        }
                    },
                ) { Text("Sıfırla") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetAll = false }) { Text("Vazgeç") }
            },
        )
    }
}

/** Her işaret tek satır: sağda puanı; dokununca puan seçicisi ve varsa o işaretin eşiği açılır. */
@Composable
private fun CandidateCard(t: FilterThresholds, candidateCount: Int, onChange: (FilterThresholds) -> Unit) {
    var open by rememberSaveable { mutableStateOf<JunkSignal?>(null) }
    Panel {
        Column {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text("Silinme adayları", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text("%,d aday".format(candidateCount), fontWeight = FontWeight.Medium)
                }
                Setting(
                    "Gereken puan", "${t.junkMinScore}", t.junkMinScore, JunkSignal.MIN_SCORE_RANGE step 1, "Çok aday", "Az aday",
                ) { onChange(t.copy(junkMinScore = it)) }
            }
            JunkSignal.entries.forEach { s ->
                HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                SignalRow(s, t, open == s, { open = if (open == s) null else s }, onChange)
            }
        }
    }
}

@Composable
private fun SignalRow(
    s: JunkSignal,
    t: FilterThresholds,
    open: Boolean,
    onToggle: () -> Unit,
    onChange: (FilterThresholds) -> Unit,
) {
    val points = signed(t.pointsOf(s))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = if (open) "Kapat" else "Aç", onClick = onToggle)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(s.label, Modifier.weight(1f), fontWeight = if (open) FontWeight.Medium else null)
        Text(points, fontWeight = FontWeight.Medium)
        Icon(
            Glyphs.Down, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp).rotate(if (open) 180f else 0f),
        )
    }
    AnimatedVisibility(open) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TickSlider("${s.label} puanı", points, t.pointsOf(s), JunkSignal.POINTS_RANGE step 1, "Kalsın", "Silinsin") {
                onChange(t.copy(junkPoints = t.junkPoints + (s to it)))
            }
            SignalThreshold(s, t, onChange)
        }
    }
}

/** İşaretin hangi fotoğrafa konacağı; aynı eşik filtrelerde de geçerlidir. */
@Composable
private fun SignalThreshold(s: JunkSignal, t: FilterThresholds, onChange: (FilterThresholds) -> Unit) {
    when (s) {
        JunkSignal.BAD_SHOT -> Setting(
            "Bulanıklık sınırı", "${t.blurMax.roundToInt()}", t.blurMax.roundToInt(), 10..120 step 5, "Çok bulanık", "Az bulanık",
        ) { onChange(t.copy(blurMax = it.toFloat())) }

        JunkSignal.OLD_WHATSAPP -> Setting(
            "Kaç günden eski", "${t.oldWhatsappDays} gün", t.oldWhatsappDays, 30..360 step 15, "Yeni", "Eski",
        ) { onChange(t.copy(oldWhatsappDays = it)) }

        JunkSignal.LOW_RES -> Setting(
            "Kısa kenar", "${t.lowResMax} px altı", t.lowResMax, 300..1200 step 100, "Küçük", "Büyük",
        ) { onChange(t.copy(lowResMax = it)) }

        JunkSignal.FOOD -> {
            val percent = (t.foodMinScore * 100).roundToInt()
            Setting("Yemek olduğundan eminlik", "%$percent", percent, 40..90 step 5, "Az emin", "Çok emin") {
                onChange(t.copy(foodMinScore = it / 100f))
            }
        }

        JunkSignal.TEXT -> Setting(
            "En az yazı", "${t.textMinChars} karakter", t.textMinChars, 10..120 step 5, "Az yazı", "Çok yazı",
        ) { onChange(t.copy(textMinChars = it)) }

        JunkSignal.DOCUMENT -> Setting(
            "En az yazı", "${t.docMinChars} karakter", t.docMinChars, 60..300 step 20, "Az yazı", "Çok yazı",
        ) { onChange(t.copy(docMinChars = it)) }

        JunkSignal.SCREENSHOT, JunkSignal.QR, JunkSignal.DOWNLOADED, JunkSignal.FACE -> Unit
    }
}

private fun signed(points: Int) = if (points > 0) "+$points" else "$points".replace('-', '−')

@Composable
private fun Setting(
    title: String,
    valueLabel: String,
    value: Int,
    range: IntProgression,
    startLabel: String,
    endLabel: String,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueLabel, fontWeight = FontWeight.Medium)
        }
        TickSlider(title, valueLabel, value, range, startLabel, endLabel, onChange = onChange)
    }
}
