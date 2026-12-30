package `in`.hydrovision.feedcalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt

private val HvRed = Color(0xFFE53935)
private val HvDark = Color(0xFF171717)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HydroVisionApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HydroVisionApp() {
    var operation by remember { mutableStateOf("VMC Milling") }
    var mode by remember { mutableStateOf("Automatic") }
    var material by remember { mutableStateOf("MS") }
    var diameter by remember { mutableStateOf("32") }
    var vc by remember { mutableStateOf("160") }
    var teeth by remember { mutableStateOf("3") }
    var fz by remember { mutableStateOf("0.10") }
    var rpmManual by remember { mutableStateOf("1500") }
    var feedManual by remember { mutableStateOf("450") }
    var doc by remember { mutableStateOf("1.0") }
    var machineLimit by remember { mutableStateOf("8000") }

    val d = diameter.toDoubleOrNull() ?: 0.0
    val z = teeth.toIntOrNull() ?: 0
    val v = vc.toDoubleOrNull() ?: 0.0
    val toothFeed = fz.toDoubleOrNull() ?: 0.0
    val autoRpm = if (d > 0) (1000.0 * v / (PI * d)).roundToInt() else 0
    val rpmLimit = machineLimit.toIntOrNull() ?: 8000
    val rpm = if (mode == "Automatic") minOf(autoRpm, rpmLimit) else (rpmManual.toIntOrNull() ?: 0)
    val feed = if (mode == "Automatic") rpm * z * toothFeed else (feedManual.toDoubleOrNull() ?: 0.0)
    val turningFeed = feedManual.toDoubleOrNull() ?: 0.0
    val turningRpm = if (mode == "Automatic" && d > 0) (1000.0 * v / (PI * d)).roundToInt().coerceAtMost(rpmLimit) else rpm

    MaterialTheme(colorScheme = darkColorScheme(primary = HvRed, background = HvDark, surface = Color(0xFF242424))) {
        Scaffold(containerColor = HvDark, topBar = {
            TopAppBar(
                title = { Column { Text("HYDRO VISION", fontWeight = FontWeight.Bold); Text("FEED CALCULATOR", style = MaterialTheme.typography.labelSmall, color = Color.LightGray) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF101010), titleContentColor = Color.White)
            )
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("MACHINING CALCULATOR", color = HvRed, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VMC Milling", "CNC Turning").forEach { item ->
                        FilterChip(selected = operation == item, onClick = { operation = item }, label = { Text(item) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Automatic", "Manual").forEach { item ->
                        FilterChip(selected = mode == item, onClick = { mode = item }, label = { Text(item) })
                    }
                }
                Text("INPUT PARAMETERS", color = Color.White, fontWeight = FontWeight.Bold)
                HvField("Material", material) { material = it }
                if (operation == "VMC Milling") {
                    HvField("Cutter diameter (mm)", diameter) { diameter = it }
                    HvField("Cutting speed Vc (m/min)", vc) { vc = it }
                    HvField("Number of inserts / teeth (Z)", teeth) { teeth = it }
                    HvField("Feed per tooth fz (mm/tooth)", fz) { fz = it }
                    HvField("Machine maximum RPM", machineLimit) { machineLimit = it }
                    HvField("Depth of cut Ap (mm)", doc) { doc = it }
                    if (mode == "Manual") {
                        HvField("Manual RPM", rpmManual) { rpmManual = it }
                        HvField("Manual feed (mm/min)", feedManual) { feedManual = it }
                    }
                    ResultCard("Calculated RPM", rpm.toString(), "Calculated feed rate", "%.1f mm/min".format(feed),
                        "Feed per tooth", "$toothFeed mm/tooth", "Depth of cut", "$doc mm")
                } else {
                    HvField("Workpiece diameter (mm)", diameter) { diameter = it }
                    HvField("Cutting speed Vc (m/min)", vc) { vc = it }
                    HvField("Feed per revolution (mm/rev)", fz) { fz = it }
                    HvField("Machine maximum RPM", machineLimit) { machineLimit = it }
                    if (mode == "Manual") {
                        HvField("Manual RPM", rpmManual) { rpmManual = it }
                        HvField("Manual feed (mm/min)", feedManual) { feedManual = it }
                    }
                    val turningFeedRate = if (mode == "Automatic") turningRpm * toothFeed else turningFeed
                    ResultCard("Spindle RPM", turningRpm.toString(), "Feed rate", "%.1f mm/min".format(turningFeedRate),
                        "Feed per revolution", "$toothFeed mm/rev", "Cutting speed", "$v m/min")
                }
                Text("Note: Automatic values are starting estimates. Verify insert/tool-maker data, workholding, rigidity, coolant and machine limits before cutting.", color = Color(0xFFFFCC80), style = MaterialTheme.typography.bodySmall)
                Text("HYDRO VISION • Offline machining reference", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun HvField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValue, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = HvRed, focusedLabelColor = HvRed, cursorColor = HvRed,
            unfocusedTextColor = Color.White, focusedTextColor = Color.White
        ))
}

@Composable
private fun ResultCard(label1: String, value1: String, label2: String, value2: String, label3: String, value3: String, label4: String, value4: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF292929)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("CALCULATION RESULTS", color = HvRed, fontWeight = FontWeight.Bold)
            listOf(label1 to value1, label2 to value2, label3 to value3, label4 to value4).forEach { (label, value) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = Color.LightGray)
                    Text(value, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
