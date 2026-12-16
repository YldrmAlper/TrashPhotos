package com.alper.trashphotos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.scan.FilterThresholds
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val t by vm.thresholds.collectAsStateWithLifecycle()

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

            OutlinedButton(
                onClick = { vm.updateThresholds(FilterThresholds()) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Varsayılanlara sıfırla")
            }
        }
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
