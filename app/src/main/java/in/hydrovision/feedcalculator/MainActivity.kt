package `in`.hydrovision.feedcalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.roundToInt

private val HvRed = Color(0xFFE5232E)
private val HvBlack = Color(0xFF090A0C)
private val HvPanel = Color(0xFF141619)
private val HvLine = Color(0xFF34383E)
private val HvMuted = Color(0xFFA8ADB4)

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
    var material by remember { mutableStateOf("MS (Mild Steel)") }
    var diameter by remember { mutableStateOf("32") }
    var vc by remember { mutableStateOf("160") }
    var teeth by remember { mutableStateOf("3") }
    var feedInput by remember { mutableStateOf("0.10") }
    var rpmManual by remember { mutableStateOf("1500") }
    var feedManual by remember { mutableStateOf("450") }
    var machineLimit by remember { mutableStateOf("8000") }
    var selectedTab by remember { mutableStateOf("Feed Rate") }

    val d = diameter.toDoubleOrNull() ?: 0.0
    val z = teeth.toIntOrNull() ?: 0
    val v = vc.toDoubleOrNull() ?: 0.0
    val feedPerUnit = feedInput.toDoubleOrNull() ?: 0.0
    val limit = machineLimit.toIntOrNull() ?: 8000
    val calculatedRpm = if (d > 0.0) (1000.0 * v / (PI * d)).roundToInt() else 0
    val rpm = if (mode == "Automatic") calculatedRpm.coerceAtMost(limit) else (rpmManual.toIntOrNull() ?: 0)
    val feedRate = when {
        mode == "Manual" -> feedManual.toDoubleOrNull() ?: 0.0
        operation == "VMC Milling" -> rpm * z * feedPerUnit
        else -> rpm * feedPerUnit
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = HvRed, onPrimary = Color.White, background = HvBlack, surface = HvPanel, onSurface = Color.White, secondary = Color(0xFFBFC4CB))) {
        Scaffold(containerColor = HvBlack, topBar = {
            Column(Modifier.fillMaxWidth().background(HvBlack)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    HvLogoMark()
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("HYDRO ", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                            Text("VISION", color = HvRed, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                        }
                        Text("PRECISION ENGINEERING", color = HvMuted, style = MaterialTheme.typography.labelSmall, letterSpacing = 2.sp)
                    }
                    IconButton(onClick = { selectedTab = "Settings" }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("Feed Rate", "Tool Data", "G-Code", "Tap & Clearance", "Settings").forEach { tab ->
                        val icon = when (tab) {
                            "Feed Rate" -> Icons.Default.Calculate
                            "Tool Data" -> Icons.Default.Build
                            "G-Code" -> Icons.Default.Code
                            "Tap & Clearance" -> Icons.Default.Tune
                            else -> Icons.Default.Settings
                        }
                        Surface(onClick = { selectedTab = tab }, color = if (selectedTab == tab) HvRed else HvPanel, shape = RoundedCornerShape(9.dp), border = BorderStroke(1.dp, if (selectedTab == tab) HvRed else HvLine)) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tab, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                HorizontalDivider(color = HvLine)
            }
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (selectedTab == "Feed Rate") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("FEED RATE CALCULATOR", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Text("Calculate • Optimize • Machine Better", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        Surface(color = Color(0xFF261013), shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, HvRed)) {
                            Text("HV / 01", color = HvRed, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("VMC Milling", "CNC Turning").forEach { item -> SelectTile(item, operation == item) { operation = item } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Automatic", "Manual").forEach { item ->
                            FilterChip(selected = mode == item, onClick = { mode = item }, label = { Text(item) },
                                leadingIcon = if (mode == item) ({ Icon(Icons.Default.Speed, null, Modifier.size(16.dp)) }) else null,
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF3A171B), selectedLabelColor = Color.White))
                        }
                    }
                    SectionHeader("INPUT PARAMETERS", "Set your cutting data")
                    Surface(color = HvPanel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HvLine)) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HvField("Material", material) { material = it }
                            if (operation == "VMC Milling") {
                                HvField("Cutter diameter (mm)", diameter) { diameter = it }
                                HvField("Cutting speed Vc (m/min)", vc) { vc = it }
                                HvField("Number of flutes / inserts (Z)", teeth) { teeth = it }
                                HvField("Feed per tooth fz (mm/tooth)", feedInput) { feedInput = it }
                            } else {
                                HvField("Workpiece diameter (mm)", diameter) { diameter = it }
                                HvField("Cutting speed Vc (m/min)", vc) { vc = it }
                                HvField("Feed per revolution (mm/rev)", feedInput) { feedInput = it }
                            }
                            HvField("Machine maximum RPM", machineLimit) { machineLimit = it }
                            if (mode == "Manual") {
                                HvField("Manual spindle RPM", rpmManual) { rpmManual = it }
                                HvField("Manual feed rate (mm/min)", feedManual) { feedManual = it }
                            }
                            Button(onClick = { /* Values are calculated live from the entered parameters. */ }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = HvRed)) {
                                Icon(Icons.Default.Calculate, null)
                                Spacer(Modifier.width(9.dp))
                                Text("CALCULATE", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                        }
                    }
                    SectionHeader("CALCULATION RESULTS", "Live calculated values")
                    Surface(color = HvPanel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HvLine)) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ResultRow("Spindle speed", "$rpm RPM")
                            HorizontalDivider(color = HvLine)
                            ResultRow("Feed rate", "%.1f mm/min".format(feedRate))
                            HorizontalDivider(color = HvLine)
                            ResultRow(if (operation == "VMC Milling") "Feed per tooth" else "Feed per revolution", "$feedPerUnit mm/${if (operation == "VMC Milling") "tooth" else "rev"}")
                            HorizontalDivider(color = HvLine)
                            ResultRow("Cutting speed", "%.1f m/min".format(v))
                        }
                    }
                    Text("NOTE  Automatic values are starting estimates. Verify tool-maker data, workholding, rigidity, coolant and machine limits before machining.", color = Color(0xFFFFC66D), style = MaterialTheme.typography.bodySmall)
                } else {
                    SectionHeader(selectedTab.uppercase(), "Engineering reference module")
                    Surface(color = HvPanel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HvLine)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(selectedTab, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("This module is planned for the next development phase. The current Feed Rate Calculator remains available.", color = HvMuted)
                            OutlinedButton(onClick = { selectedTab = "Feed Rate" }, border = BorderStroke(1.dp, HvRed)) { Text("Back to Feed Rate", color = Color.White) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text("HYDRO VISION", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    Text("  •  CNC & VMC ENGINEERING", color = HvMuted, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HvLogoMark() {
    Surface(color = Color.Transparent, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, HvRed)) {
        Box(Modifier.size(width = 43.dp, height = 39.dp), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("H", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                Text("V", color = HvRed, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun SelectTile(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, color = if (selected) HvRed else HvPanel, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, if (selected) HvRed else HvLine)) {
        Text(text, color = Color.White, modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, color = HvMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HvField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValue, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(7.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = HvRed, focusedLabelColor = HvRed, cursorColor = HvRed,
            unfocusedBorderColor = HvLine, unfocusedLabelColor = HvMuted, unfocusedTextColor = Color.White, focusedTextColor = Color.White))
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = HvMuted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}
