package com.alper.trashphotos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.data.JunkSignal
import com.alper.trashphotos.scan.FilterThresholds
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val t by vm.thresholds.collectAsStateWithLifecycle()
    val candidateCount by vm.candidateCount.collectAsStateWithLifecycle()
    val keptCount by vm.keptCount.collectAsStateWithLifecycle()
    var confirmResetAll by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Ayarlar & Eşikler") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Eşikleri değiştirdiğinde yeniden tarama gerekmez; sonuçlar ham veriden anında hesaplanır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ThresholdCard(
                title = "Tarama süre limiti",
                valueLabel = "${t.timeLimitMinutes} dk",
                hint = "Telefonu yormamak için tek seferdeki maksimum tarama süresi.",
                value = t.timeLimitMinutes.toFloat(),
                range = 5f..60f,
                steps = 10,
                onChange = { vm.updateThresholds(t.copy(timeLimitMinutes = (it / 5f).roundToInt() * 5)) },
            )

            ThresholdCard(
                title = "Yazılı fotoğraf eşiği",
                valueLabel = "${t.textMinChars} karakter",
                hint = "Cuma mesajları, afişler ve notlar için en az karakter sayısı.",
                value = t.textMinChars.toFloat(),
                range = 10f..120f,
                steps = 21,
                onChange = { vm.updateThresholds(t.copy(textMinChars = (it / 5f).roundToInt() * 5)) },
            )

            ThresholdCard(
                title = "Belge / afiş eşiği",
                valueLabel = "${t.docMinChars} karakter",
                hint = "Yoğun yazılı etkinlik afişleri, fişler ve belgeler için en az karakter sayısı.",
                value = t.docMinChars.toFloat(),
                range = 60f..300f,
                steps = 11,
                onChange = { vm.updateThresholds(t.copy(docMinChars = (it / 20f).roundToInt() * 20)) },
            )

            ThresholdCard(
                title = "Yemek güven eşiği",
                valueLabel = "%${(t.foodMinScore * 100).roundToInt()}",
                hint = "Yükseldikçe sadece çok net yemek fotoğrafları gelir.",
                value = t.foodMinScore,
                range = 0.40f..0.90f,
                steps = 9,
                onChange = { vm.updateThresholds(t.copy(foodMinScore = (it * 20f).roundToInt() / 20f)) },
            )

            ThresholdCard(
                title = "Bulanıklık eşiği",
                valueLabel = "${t.blurMax.roundToInt()}",
                hint = "Yükseldikçe hafif bulanık kareler de 'Kötü çekim'e girer.",
                value = t.blurMax,
                range = 10f..120f,
                steps = 10,
                onChange = { vm.updateThresholds(t.copy(blurMax = (it / 5f).roundToInt() * 5f)) },
            )

            ThresholdCard(
                title = "Düşük çözünürlük / meme",
                valueLabel = "${t.lowResMax} px altı",
                hint = "Kısa kenarı bu değerin altındaki görseller.",
                value = t.lowResMax.toFloat(),
                range = 300f..1200f,
                steps = 8,
                onChange = { vm.updateThresholds(t.copy(lowResMax = (it / 100f).roundToInt() * 100)) },
            )

            ThresholdCard(
                title = "Eski WhatsApp süresi",
                valueLabel = "${t.oldWhatsappDays} gün",
                hint = "Bu günden eski WhatsApp görselleri listelenir.",
                value = t.oldWhatsappDays.toFloat(),
                range = 30f..365f,
                steps = 10,
                onChange = { vm.updateThresholds(t.copy(oldWhatsappDays = (it / 15f).roundToInt() * 15)) },
            )

            ThresholdCard(
                title = "Benzerlik hassasiyeti",
                valueLabel = "Hamming ≤ ${t.dupHammingMax}",
                hint = "Düşük değer daha katı eşleşme, yüksek değer daha geniş gruplama yapar.",
                value = t.dupHammingMax.toFloat(),
                range = 2f..8f,
                steps = 5,
                onChange = { vm.updateThresholds(t.copy(dupHammingMax = it.roundToInt())) },
            )

            JunkPointsCard(t, candidateCount, vm::updateThresholds)

            OutlinedButton(
                onClick = { vm.updateThresholds(FilterThresholds()) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Varsayılanlara sıfırla")
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("İnceleme geçmişi ('Kalsın' işaretleri)", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Yanlışlıkla veya hızlıca 'Kalsın' dediklerin tekrar destede görünsün mü?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

@Composable
private fun JunkPointsCard(t: FilterThresholds, candidateCount: Int, onChange: (FilterThresholds) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("Silinme adayı puanları", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("%,d aday".format(candidateCount), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            StepperRow("Adaylık sınırı", t.junkMinScore, JunkSignal.MIN_SCORE_RANGE, bold = true) {
                onChange(t.copy(junkMinScore = it))
            }
            HorizontalDivider()
            JunkSignal.entries.forEach { s ->
                StepperRow(s.label, t.pointsOf(s), JunkSignal.POINTS_RANGE) {
                    onChange(t.copy(junkPoints = t.junkPoints + (s to it)))
                }
            }
            TextButton(
                onClick = {
                    onChange(t.copy(junkMinScore = JunkSignal.DEFAULT_MIN_SCORE, junkPoints = JunkSignal.DEFAULT_POINTS))
                },
            ) { Text("Puanları sıfırla") }
        }
    }
}

@Composable
private fun StepperRow(label: String, value: Int, range: IntRange, bold: Boolean = false, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = if (bold) FontWeight.SemiBold else null)
        TextButton(
            onClick = { onChange(value - 1) },
            enabled = value > range.first,
            modifier = Modifier.semantics { contentDescription = "$label azalt" },
        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(
            if (value > 0 && !bold) "+$value" else "$value".replace('-', '−'),
            Modifier.width(32.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
        )
        TextButton(
            onClick = { onChange(value + 1) },
            enabled = value < range.last,
            modifier = Modifier.semantics { contentDescription = "$label artır" },
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable
private fun ThresholdCard(
    title: String,
    valueLabel: String,
    hint: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(valueLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onChange,
                valueRange = range,
                steps = steps,
            )
        }
    }
}

