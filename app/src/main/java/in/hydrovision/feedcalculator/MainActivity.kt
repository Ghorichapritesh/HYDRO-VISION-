package `in`.hydrovision.feedcalculator

import android.os.Bundle
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlin.math.PI
import kotlin.math.roundToInt

private val HvRed = Color(0xFFE12D38)
private val HvBlack = Color(0xFF070A0F)
private val HvPanel = Color(0xFF111923)
private val HvLine = Color(0xFF46596D)
private val HvMuted = Color(0xFFB7C2CE)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = android.graphics.Color.rgb(9, 10, 12)
        window.navigationBarColor = android.graphics.Color.rgb(9, 10, 12)
        window.decorView.systemUiVisibility = 0
        setContent { HydroVisionApp() }
    }
}

private data class HvSavedTool(val id: Long, val name: String, val material: String, val diameter: String, val vc: String, val teeth: String, val feed: String, val maxRpm: String)

private class HvToolLibraryDb(context: android.content.Context) : SQLiteOpenHelper(context, "hydro_vision_tools.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE vmc_tools (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE, material TEXT, diameter TEXT, vc TEXT, teeth TEXT, feed TEXT, max_rpm TEXT)")
        db.execSQL("CREATE TABLE cnc_tools (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE, material TEXT, diameter TEXT, vc TEXT, teeth TEXT, feed TEXT, max_rpm TEXT)")
        db.execSQL("CREATE TABLE materials (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE)")
        listOf("MS (Mild Steel)", "EN8 / C45", "EN24", "SS304", "SS316", "Aluminium", "Cast Iron", "Brass", "Copper", "Tool Steel").forEach { name -> db.execSQL("INSERT OR IGNORE INTO materials(name) VALUES(?)", arrayOf(name)) }
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS materials (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE)")
            listOf("MS (Mild Steel)", "EN8 / C45", "EN24", "SS304", "SS316", "Aluminium", "Cast Iron", "Brass", "Copper", "Tool Steel").forEach { name -> db.execSQL("INSERT OR IGNORE INTO materials(name) VALUES(?)", arrayOf(name)) }
        }
    }
    fun listMaterials(): List<String> {
        val items = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT name FROM materials ORDER BY name COLLATE NOCASE", null).use { c -> while (c.moveToNext()) items.add(c.getString(0)) }
        return items
    }
    fun addMaterial(name: String) { val v = ContentValues().apply { put("name", name.trim()) }; writableDatabase.insertWithOnConflict("materials", null, v, SQLiteDatabase.CONFLICT_IGNORE) }
    fun deleteMaterial(name: String) { writableDatabase.delete("materials", "name=?", arrayOf(name)) }
    fun updateMaterial(oldName: String, newName: String) { val v = ContentValues().apply { put("name", newName.trim()) }; writableDatabase.update("materials", v, "name=?", arrayOf(oldName)) }
    private fun table(operation: String) = if (operation == "VMC Milling") "vmc_tools" else "cnc_tools"
    fun list(operation: String): List<HvSavedTool> {
        val items = mutableListOf<HvSavedTool>()
        readableDatabase.query(table(operation), null, null, null, null, null, "name COLLATE NOCASE").use { c ->
            while (c.moveToNext()) items.add(HvSavedTool(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getString(3) ?: "", c.getString(4) ?: "", c.getString(5) ?: "", c.getString(6) ?: "", c.getString(7) ?: ""))
        }
        return items
    }
    fun save(operation: String, t: HvSavedTool) {
        val v = ContentValues().apply { put("name", t.name.trim()); put("material", t.material); put("diameter", t.diameter); put("vc", t.vc); put("teeth", t.teeth); put("feed", t.feed); put("max_rpm", t.maxRpm) }
        writableDatabase.insertWithOnConflict(table(operation), null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun update(operation: String, t: HvSavedTool) {
        val v = ContentValues().apply { put("name", t.name.trim()); put("material", t.material); put("diameter", t.diameter); put("vc", t.vc); put("teeth", t.teeth); put("feed", t.feed); put("max_rpm", t.maxRpm) }
        writableDatabase.update(table(operation), v, "id=?", arrayOf(t.id.toString()))
    }
    fun delete(operation: String, id: Long) { writableDatabase.delete(table(operation), "id=?", arrayOf(id.toString())) }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HydroVisionApp() {
    var operation by remember { mutableStateOf("VMC Milling") }
    var material by remember { mutableStateOf("MS (Mild Steel)") }
    var materialMenuExpanded by remember { mutableStateOf(false) }
    var materials by remember { mutableStateOf(emptyList<String>()) }
    var showMaterialManager by remember { mutableStateOf(false) }
    var newMaterialName by remember { mutableStateOf("") }
    var editingMaterial by remember { mutableStateOf<String?>(null) }
    var diameter by remember { mutableStateOf("") }
    var vc by remember { mutableStateOf("") }
    var teeth by remember { mutableStateOf("") }
    var feedInput by remember { mutableStateOf("") }
    var machineLimit by remember { mutableStateOf("8000") }
    var fixedRpm by remember { mutableStateOf("") }
    val appContext = LocalContext.current
    var selectedTab by remember { mutableStateOf("Dashboard") }
    var designSourceUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var designSourceName by remember { mutableStateOf("") }
    var cadShape by remember { mutableStateOf("Solid Cylinder") }
    var cadDiameter by remember { mutableStateOf("50") }
    var cadLength by remember { mutableStateOf("100") }
    var cadWidth by remember { mutableStateOf("60") }
    var cadHeight by remember { mutableStateOf("30") }
    var cadWall by remember { mutableStateOf("5") }
    var cadMesh by remember { mutableStateOf<HvCadMesh?>(null) }
    var cadStlBytes by remember { mutableStateOf(ByteArray(0)) }
    val cadStlSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("model/stl")) { uri ->
        if (uri != null && cadStlBytes.isNotEmpty()) {
            try { appContext.contentResolver.openOutputStream(uri)?.use { it.write(cadStlBytes) } } catch (_: Exception) {}
        }
    }
    val designFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { appContext.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            designSourceUri = uri
            designSourceName = appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "Selected drawing"
        }
    }
    var resultRpm by remember { mutableIntStateOf(0) }
    var resultFeed by remember { mutableDoubleStateOf(0.0) }
    var hasCalculated by remember { mutableStateOf(false) }
    val toolDb = remember { HvToolLibraryDb(appContext) }
    LaunchedEffect(toolDb) { materials = toolDb.listMaterials() }
    var toolName by remember { mutableStateOf("") }
    var savedTools by remember { mutableStateOf(toolDb.list(operation)) }
    var showToolLibrary by remember { mutableStateOf(false) }
    var libraryOperation by remember { mutableStateOf("VMC Milling") }
    var editingTool by remember { mutableStateOf<HvSavedTool?>(null) }
    var editName by remember { mutableStateOf("") }
    var editMaterial by remember { mutableStateOf("") }
    var editDiameter by remember { mutableStateOf("") }
    var editVc by remember { mutableStateOf("") }
    var editTeeth by remember { mutableStateOf("") }
    var editFeed by remember { mutableStateOf("") }
    var editMaxRpm by remember { mutableStateOf("") }
    var toolMessage by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    // Tool Data
    var toolDiameter by remember { mutableStateOf("10") }
    var toolVc by remember { mutableStateOf("120") }
    var toolFlutes by remember { mutableStateOf("4") }
    var toolFz by remember { mutableStateOf("0.04") }
    // G-code generator
    var gcOperation by remember { mutableStateOf("Facing") }
    var gcDiameter by remember { mutableStateOf("50") }
    var gcDepth by remember { mutableStateOf("1") }
    var gcFeed by remember { mutableStateOf("150") }
    var gcRpm by remember { mutableStateOf("1000") }
    var gcOutput by remember { mutableStateOf("") }
    // Tap and clearance
    var tapSize by remember { mutableStateOf("M10") }
    // Settings
    var defaultMaxRpm by remember { mutableStateOf("8000") }
    var unitSystem by remember { mutableStateOf("Metric (mm)") }

    val isMetric = unitSystem == "Metric (mm)"
    val d = diameter.toDoubleOrNull() ?: 0.0
    val z = teeth.toIntOrNull() ?: 0
    val enteredVc = vc.toDoubleOrNull() ?: 0.0
    val fpu = feedInput.toDoubleOrNull() ?: 0.0
    val enteredRpm = fixedRpm.toDoubleOrNull() ?: 0.0
    val limit = machineLimit.toIntOrNull() ?: 8000
    val rpmFromSpeed = if (d > 0 && enteredVc > 0) {
        if (isMetric) (1000.0 * enteredVc / (PI * d)).roundToInt()
        else (3.82 * enteredVc / d).roundToInt()
    } else 0
    val rawRpm = if (enteredRpm > 0) enteredRpm.roundToInt() else rpmFromSpeed
    val currentRpm = if (rawRpm > 0) rawRpm.coerceAtMost(limit.coerceAtLeast(0)) else 0
    val effectiveVc = if (enteredVc > 0) enteredVc else if (currentRpm > 0 && d > 0) {
        if (isMetric) PI * d * currentRpm / 1000.0 else d * currentRpm / 3.82
    } else 0.0
    val currentFeed = if (currentRpm > 0 && fpu > 0 && (operation != "VMC Milling" || z > 0)) {
        if (operation == "VMC Milling") currentRpm * z * fpu else currentRpm * fpu
    } else 0.0
    val lengthUnit = if (isMetric) "mm" else "in"
    val speedUnit = if (isMetric) "m/min" else "SFM"
    val feedUnit = if (isMetric) "mm/min" else "IPM"
    val canCalculate = currentRpm > 0 || (d > 0 && effectiveVc > 0)
    val rpmDisplay = if (currentRpm > 0) "$currentRpm RPM" else "—"
    val feedDisplay = if (currentFeed > 0) "%.2f %s".format(currentFeed, feedUnit) else "Need RPM + feed data"

    MaterialTheme(colorScheme = darkColorScheme(primary = HvRed, onPrimary = Color.White, background = HvBlack, surface = HvPanel, onSurface = Color.White, secondary = Color(0xFFBFC4CB))) {
        Scaffold(containerColor = HvBlack, topBar = {
            Row(Modifier.fillMaxWidth().background(Color(0xFF101923)).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                HvLogoMark()
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("HYDRO ", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, letterSpacing = 0.3.sp)
                        Text("VISION", color = HvRed, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, letterSpacing = 0.3.sp)
                    }
                    Text("PRECISION ENGINEERING", color = HvMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.7.sp)
                }
                IconButton(onClick = { selectedTab = "Settings" }) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White) }
            }
        }, bottomBar = {
            Row(Modifier.fillMaxWidth().background(Color(0xFF101923)).navigationBarsPadding().padding(horizontal = 2.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                listOf("Home", "Calculate", "Tools", "Reference", "More").forEach { item ->
                    val target = when (item) {
                        "Home" -> "Dashboard"
                        "Calculate" -> "Feed Rate"
                        "Tools" -> "Tool Library"
                        "Reference" -> "Tap & Clearance"
                        else -> "More"
                    }
                    val active = when (item) {
                        "Home" -> selectedTab == "Dashboard"
                        "Calculate" -> selectedTab == "Feed Rate"
                        "Tools" -> selectedTab == "Tool Library"
                        "Reference" -> selectedTab == "Tap & Clearance"
                        else -> selectedTab in listOf("More", "G-Code", "Settings")
                    }
                    Surface(onClick = { selectedTab = target }, color = if (active) Color(0xFF35262D) else Color.Transparent, shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.width(70.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(when (item) {
                                "Home" -> Icons.Default.Home
                                "Calculate" -> Icons.Default.Calculate
                                "Tools" -> Icons.Default.Build
                                "Reference" -> Icons.Default.BarChart
                                else -> Icons.Default.Code
                            }, contentDescription = item, tint = if (active) Color(0xFFD17A80) else HvMuted, modifier = Modifier.size(21.dp))
                            Text(item, color = if (active) Color(0xFFD17A80) else HvMuted, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (selectedTab) {
                    "Dashboard" -> {
                        DashboardScreen(
                            onCalculate = { selectedTab = "Feed Rate" },
                            onTools = { selectedTab = "Tool Library" },
                            onReference = { selectedTab = "Tap & Clearance" },
                            onCnc = { selectedTab = "G-Code" },
                            onMore = { selectedTab = "More" }
                        )
                    }
                    "More" -> {
                        PageHeading("ENGINEERING SUITE", "All HYDRO VISION modules", "HV / 00")
                        SectionHeader("AVAILABLE MODULES", "Open a working module")
                        DashboardModuleCard("CNC Programming", "G-code templates and programming tools", "OPEN", Icons.Default.Code) { selectedTab = "G-Code" }
                        DashboardModuleCard("Engineering Charts", "Thread, tap and machining references", "OPEN", Icons.Default.BarChart) { selectedTab = "Tap & Clearance" }
                        SectionHeader("PLANNED MODULES", "Included in the suite roadmap; not active yet")
                        listOf(
                            Triple("Hydraulic Engineering", "Cylinder, pump, flow and pressure calculations", Icons.Default.Speed),
                            Triple("Design Tools", "HV AI Design Studio • drawing to CAD workflow", Icons.Default.Tune),
                            Triple("Workshop Management", "Setup sheets, inspection and production", Icons.Default.Build)
                        ).forEach { (name, description, icon) -> DashboardModuleCard(name, description, if (name == "Design Tools") "OPEN" else "COMING SOON", icon) { if (name == "Design Tools") selectedTab = "Design Studio" } }
                        DashboardModuleCard("Settings", "Machine defaults and app preferences", "OPEN", Icons.Default.Settings) { selectedTab = "Settings" }
                    }
                    "Design Studio" -> {
                        HvDesignStudioScreen(sourceName = designSourceName, onPickDrawing = { designFilePicker.launch(arrayOf("application/pdf", "image/*")) }, onClear = { designSourceUri = null; designSourceName = "" }, shape = cadShape, onShape = { cadShape = it; cadMesh = null }, diameter = cadDiameter, onDiameter = { cadDiameter = it; cadMesh = null }, length = cadLength, onLength = { cadLength = it; cadMesh = null }, width = cadWidth, onWidth = { cadWidth = it; cadMesh = null }, height = cadHeight, onHeight = { cadHeight = it; cadMesh = null }, wall = cadWall, onWall = { cadWall = it; cadMesh = null }, mesh = cadMesh, onGenerate = { cadMesh = HvCadEngine.build(cadShape, cadDiameter.toDoubleOrNull() ?: 0.0, cadLength.toDoubleOrNull() ?: 0.0, cadWidth.toDoubleOrNull() ?: 0.0, cadHeight.toDoubleOrNull() ?: 0.0, cadWall.toDoubleOrNull() ?: 0.0) }, onExport = { cadMesh?.let { cadStlBytes = HvCadEngine.toBinaryStl(it); cadStlSaver.launch("HV_${cadShape.replace(" ", "_")}.stl") } })
                    }
                    "Feed Rate" -> {
                        PageHeading("FEED RATE CALCULATOR", "Calculate • Optimize • Machine Better", "HV / 01")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("VMC Milling", "CNC Turning").forEach { item ->
                                Box(Modifier.weight(1f)) { SelectTile(item, operation == item) { operation = item; hasCalculated = false } }
                            }
                        }
                        SectionHeader("TOOL IDENTIFICATION", "Save current cutting parameters to the selected tool library")
                        Panel {
                            HvField("Tool name / ID", toolName) { toolName = it }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    if (toolName.isBlank()) toolMessage = "Enter a tool name before saving."
                                    else { toolDb.save(operation, HvSavedTool(0, toolName, material, diameter, vc, teeth, feedInput, machineLimit)); savedTools = toolDb.list(operation); toolMessage = "Tool saved in the selected library." }
                                }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = HvRed)) { Text("SAVE TOOL") }
                            }
                            if (toolMessage.isNotBlank()) Text(toolMessage, color = HvMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        if (showMaterialManager) AlertDialog(
                            onDismissRequest = { showMaterialManager = false; editingMaterial = null; newMaterialName = "" },
                            title = { Text(if (editingMaterial == null) "MATERIAL LIBRARY" else "EDIT MATERIAL") },
                            text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add new material or edit / delete an existing entry.", color = HvMuted)
                                OutlinedTextField(value = newMaterialName, onValueChange = { newMaterialName = it }, label = { Text(if (editingMaterial == null) "New material name" else "Material name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(onClick = {
                                    if (newMaterialName.isNotBlank()) {
                                        if (editingMaterial == null) toolDb.addMaterial(newMaterialName) else toolDb.updateMaterial(editingMaterial!!, newMaterialName)
                                        materials = toolDb.listMaterials()
                                        if (editingMaterial == material || newMaterialName.trim() in materials) material = newMaterialName.trim().takeIf { it in materials } ?: material
                                        editingMaterial = null; newMaterialName = ""
                                    }
                                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = HvRed)) { Text(if (editingMaterial == null) "ADD MATERIAL" else "SAVE CHANGES") }
                                materials.forEach { m ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(m, color = if (m == material) HvRed else Color.White, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { editingMaterial = m; newMaterialName = m }) { Icon(Icons.Default.Edit, contentDescription = "Edit material", tint = HvMuted) }
                                        IconButton(onClick = { toolDb.deleteMaterial(m); materials = toolDb.listMaterials(); if (material == m) material = materials.firstOrNull() ?: ""; if (editingMaterial == m) { editingMaterial = null; newMaterialName = "" } }) { Icon(Icons.Default.Delete, contentDescription = "Delete material", tint = HvRed) }
                                    }
                                }
                            } },
                            confirmButton = { TextButton(onClick = { showMaterialManager = false; editingMaterial = null; newMaterialName = "" }) { Text("DONE") } }
                        )
                        if (showToolLibrary) AlertDialog(
                            onDismissRequest = { showToolLibrary = false },
                            title = { Text(if (operation == "VMC Milling") "VMC MILLING TOOL LIBRARY" else "CNC TURNING TOOL LIBRARY") },
                            text = { Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                if (savedTools.isEmpty()) Text("No saved tools yet.", color = HvMuted)
                                savedTools.forEach { tool ->
                                    Surface(color = Color(0xFF17232E), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, HvLine)) {
                                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) { Text(tool.name, color = Color.White, fontWeight = FontWeight.Bold); Text("D ${tool.diameter.ifBlank { "—" }} • Vc ${tool.vc.ifBlank { "—" }} • F ${tool.feed.ifBlank { "—" }}", color = HvMuted, style = MaterialTheme.typography.bodySmall) }
                                            TextButton(onClick = { toolName = tool.name; material = tool.material; diameter = tool.diameter; vc = tool.vc; teeth = tool.teeth; feedInput = tool.feed; machineLimit = tool.maxRpm; hasCalculated = false; showToolLibrary = false }) { Text("LOAD") }
                                            IconButton(onClick = { toolDb.delete(operation, tool.id); savedTools = toolDb.list(operation) }) { Icon(Icons.Default.Tune, "Delete", tint = HvRed) }
                                        }
                                    }
                                }
                            } },
                            confirmButton = { TextButton(onClick = { showToolLibrary = false }) { Text("CLOSE") } }
                        )
                        SectionHeader("MEASUREMENT STANDARD", "Choose metric or inch units")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("Metric (mm)", "Inch (in)").forEach { unit ->
                                Surface(onClick = { unitSystem = unit; hasCalculated = false }, modifier = Modifier.weight(1f).height(58.dp), color = Color.Transparent, shape = RoundedCornerShape(13.dp), border = BorderStroke(1.5.dp, if (unitSystem == unit) HvRed else HvLine)) {
                                    Row(Modifier.background(if (unitSystem == unit) Brush.verticalGradient(listOf(Color(0xFFB51F2B), Color(0xFF4B1119))) else Brush.verticalGradient(listOf(Color(0xFF1A2733), Color(0xFF0C121A)))), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Text(if (unit == "Metric (mm)") "MM  Metric" else "IN  Inch", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                        SectionHeader("INPUT PARAMETERS", "Enter any known cutting data; leave unknown values blank")
                        Panel {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("Material", color = HvMuted, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                        ExposedDropdownMenuBox(expanded = materialMenuExpanded, onExpandedChange = { materialMenuExpanded = !materialMenuExpanded }) {
                                            OutlinedTextField(value = material, onValueChange = {}, readOnly = true, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = materialMenuExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth(), shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = HvRed, unfocusedBorderColor = HvLine, focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                                            ExposedDropdownMenu(expanded = materialMenuExpanded, onDismissRequest = { materialMenuExpanded = false }) {
                                                materials.forEach { m -> DropdownMenuItem(text = { Text(m) }, onClick = { material = m; materialMenuExpanded = false; hasCalculated = false }) }
                                                HorizontalDivider()
                                                DropdownMenuItem(text = { Text("＋  Add / Edit / Delete Materials", color = HvRed, fontWeight = FontWeight.Bold) }, onClick = { materialMenuExpanded = false; showMaterialManager = true })
                                            }
                                        }
                                    }
                                    HvField(if (operation == "VMC Milling") "Cutter diameter ($lengthUnit)" else "Workpiece diameter ($lengthUnit)", diameter) { diameter = it; hasCalculated = false }
                                    HvField("Fixed spindle RPM", fixedRpm) { fixedRpm = it; hasCalculated = false }
                                    if (operation == "VMC Milling") HvField("Flutes / inserts Z", teeth) { teeth = it; hasCalculated = false }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    HvField("Cutting speed $speedUnit", vc) { vc = it; hasCalculated = false }
                                    HvField(if (operation == "VMC Milling") "Feed per tooth ($lengthUnit)" else "Feed per rev ($lengthUnit)", feedInput) { feedInput = it; hasCalculated = false }
                                    HvField("Machine maximum RPM", machineLimit) { machineLimit = it; hasCalculated = false }
                                    Surface(color = Color(0xFF0A1119), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, HvLine)) {
                                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("LIVE RESULT", color = HvMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            Text(rpmDisplay, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                            Text(feedDisplay, color = HvRed, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Button(onClick = {
                                focusManager.clearFocus()
                                resultRpm = currentRpm
                                resultFeed = currentFeed
                                hasCalculated = true
                            }, enabled = canCalculate, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB51F2B))) {
                                Icon(Icons.Default.Calculate, null)
                                Spacer(Modifier.width(10.dp))
                                Text("CALCULATE", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp, fontSize = 17.sp)
                                Spacer(Modifier.weight(1f))
                                Text("»", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        SectionHeader("CALCULATION RESULTS", if (hasCalculated) "Calculated result" else "Press CALCULATE to update result")
                        Panel {
                            val shownRpm = if (hasCalculated) resultRpm else currentRpm
                            val shownFeed = if (hasCalculated) resultFeed else currentFeed
                            val rpmWasCalculated = fixedRpm.toDoubleOrNull()?.let { it <= 0.0 } ?: true
                            val vcWasCalculated = vc.toDoubleOrNull()?.let { it <= 0.0 } ?: true
                            if (rpmWasCalculated && shownRpm > 0) {
                                ResultRow("Calculated spindle speed", "$shownRpm RPM")
                            }
                            if (rpmWasCalculated && shownRpm > 0 && shownFeed > 0) HorizontalDivider(color = HvLine)
                            if (shownFeed > 0) {
                                ResultRow("Calculated feed rate", "%.2f %s".format(shownFeed, feedUnit))
                            }
                            if (vcWasCalculated && effectiveVc > 0) {
                                if ((rpmWasCalculated && shownRpm > 0) || shownFeed > 0) HorizontalDivider(color = HvLine)
                                ResultRow("Calculated cutting speed", "%.1f %s".format(effectiveVc, speedUnit))
                            }
                            if (!(rpmWasCalculated && shownRpm > 0) && shownFeed <= 0 && !(vcWasCalculated && effectiveVc > 0)) {
                                Text("No calculated output available. Enter enough input data.", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text("NOTE  RPM is calculated from cutting speed and diameter, then limited by machine maximum RPM. Verify tool-maker data, workholding, rigidity, coolant and machine limits before machining.", color = Color(0xFFFFC66D), style = MaterialTheme.typography.bodySmall)
                    }
                    "Tool Library" -> {
                        PageHeading("TOOL LIBRARY", "Manage saved machining tools independently", "HV / TL")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            listOf("VMC Milling", "CNC Turning").forEach { kind ->
                                Surface(onClick = { libraryOperation = kind; savedTools = toolDb.list(kind) }, modifier = Modifier.weight(1f), color = if (libraryOperation == kind) Color(0xFF6F1B25) else Color(0xFF17232E), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.3.dp, if (libraryOperation == kind) HvRed else HvLine)) {
                                    Text(if (kind == "VMC Milling") "VMC MILLING" else "CNC TURNING", modifier = Modifier.padding(vertical = 15.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        Panel {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(if (libraryOperation == "VMC Milling") "VMC saved tools" else "CNC saved tools", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("${savedTools.size} TOOLS", color = HvRed, fontWeight = FontWeight.ExtraBold)
                            }
                            if (savedTools.isEmpty()) Text("No tools saved in this library yet.", color = HvMuted)
                            savedTools.forEach { tool ->
                                Surface(color = Color(0xFF17232E), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HvLine)) {
                                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text(tool.name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        Text("Material: ${tool.material.ifBlank { "—" }}  •  D: ${tool.diameter.ifBlank { "—" }}  •  Vc: ${tool.vc.ifBlank { "—" }}", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                                        Text("Z: ${tool.teeth.ifBlank { "—" }}  •  Feed: ${tool.feed.ifBlank { "—" }}  •  Max RPM: ${tool.maxRpm.ifBlank { "—" }}", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { operation = libraryOperation; toolName = tool.name; material = tool.material; diameter = tool.diameter; vc = tool.vc; teeth = tool.teeth; feedInput = tool.feed; machineLimit = tool.maxRpm; hasCalculated = false; selectedTab = "Feed Rate" }, modifier = Modifier.weight(1f)) { Text("LOAD TO CALCULATOR") }
                                            OutlinedButton(onClick = {
                                                editingTool = tool; editName = tool.name; editMaterial = tool.material; editDiameter = tool.diameter; editVc = tool.vc; editTeeth = tool.teeth; editFeed = tool.feed; editMaxRpm = tool.maxRpm
                                            }, modifier = Modifier.weight(0.7f)) { Text("EDIT") }
                                            IconButton(onClick = { toolDb.delete(libraryOperation, tool.id); savedTools = toolDb.list(libraryOperation) }) { Icon(Icons.Default.Delete, contentDescription = "Delete tool", tint = HvRed) }
                                        }
                                    }
                                }
                            }
                        }
                        if (editingTool != null) AlertDialog(
                            onDismissRequest = { editingTool = null },
                            title = { Text("EDIT SAVED TOOL") },
                            text = { Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HvField("Tool name / ID", editName) { editName = it }
                                HvField("Material", editMaterial) { editMaterial = it }
                                HvField("Diameter", editDiameter) { editDiameter = it }
                                HvField("Cutting speed Vc", editVc) { editVc = it }
                                HvField("Flutes / inserts Z", editTeeth) { editTeeth = it }
                                HvField("Feed per tooth / rev", editFeed) { editFeed = it }
                                HvField("Machine maximum RPM", editMaxRpm) { editMaxRpm = it }
                            } },
                            confirmButton = { TextButton(onClick = {
                                val old = editingTool
                                if (old != null && editName.isNotBlank()) {
                                    toolDb.update(libraryOperation, old.copy(name = editName.trim(), material = editMaterial, diameter = editDiameter, vc = editVc, teeth = editTeeth, feed = editFeed, maxRpm = editMaxRpm))
                                    savedTools = toolDb.list(libraryOperation)
                                    editingTool = null
                                }
                            }) { Text("SAVE CHANGES") } },
                            dismissButton = { TextButton(onClick = { editingTool = null }) { Text("CANCEL") } }
                        )
                        Text("VMC Milling and CNC Turning tools are stored separately on this device.", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    "Tool Data" -> {
                        PageHeading("TOOL DATA CALCULATOR", "Milling tool speed and feed", "HV / 02")
                        Panel {
                            HvField("Tool diameter (mm)", toolDiameter) { toolDiameter = it }
                            HvField("Cutting speed Vc (m/min)", toolVc) { toolVc = it }
                            HvField("Number of flutes (Z)", toolFlutes) { toolFlutes = it }
                            HvField("Feed per tooth fz (mm/tooth)", toolFz) { toolFz = it }
                            val td = toolDiameter.toDoubleOrNull() ?: 0.0
                            val tv = toolVc.toDoubleOrNull() ?: 0.0
                            val tz = toolFlutes.toIntOrNull() ?: 0
                            val tf = toolFz.toDoubleOrNull() ?: 0.0
                            val trpm = if (td > 0 && tv > 0) (1000 * tv / (PI * td)).roundToInt() else 0
                            ResultRow("Calculated RPM", "$trpm RPM")
                            ResultRow("Feed rate", "%.1f mm/min".format(trpm * tz * tf))
                            ResultRow("Chip load", "$tf mm/tooth")
                            Text("Formula: RPM = (1000 × Vc) ÷ (π × D); Feed = RPM × Z × fz", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    "G-Code" -> {
                        PageHeading("G-CODE GENERATOR", "Basic Fanuc-style templates", "HV / 03")
                        Panel {
                            Text("Operation", color = HvMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("Facing", "Drilling", "Milling").forEach { SelectTile(it, gcOperation == it) { gcOperation = it } }
                            }
                            HvField("Diameter / X size (mm)", gcDiameter) { gcDiameter = it }
                            HvField("Depth (mm)", gcDepth) { gcDepth = it }
                            HvField("Feed (mm/min)", gcFeed) { gcFeed = it }
                            HvField("Spindle RPM", gcRpm) { gcRpm = it }
                            Button(onClick = {
                                val depth = gcDepth.toDoubleOrNull() ?: 0.0
                                val feed = gcFeed.toDoubleOrNull() ?: 0.0
                                val rpm = gcRpm.toIntOrNull() ?: 0
                                val size = gcDiameter.toDoubleOrNull() ?: 0.0
                                gcOutput = when (gcOperation) {
                                    "Facing" -> """O0100 (FACING - VERIFY OFFSETS)
G21 G40 G99
T0101
G97 S$rpm M03
G00 X${size + 2} Z2
G01 Z0 F${"%.2f".format(feed / rpm.coerceAtLeast(1))}
G01 X0
G00 X${size + 5} Z5
M05
M30"""
                                    "Drilling" -> """O0101 (DRILLING - VERIFY DEPTH)
G21 G17 G90 G94
T0202
S$rpm M03
G00 X0 Y0 Z5
G01 Z-${"%.2f".format(depth)} F${"%.1f".format(feed)}
G00 Z10
M05
M30"""
                                    else -> """O0102 (MILLING TEMPLATE - VERIFY PATH)
G21 G17 G90 G94
T0303
S$rpm M03
G00 X0 Y0 Z5
G01 Z-${"%.2f".format(depth)} F${"%.1f".format(feed)}
(ADD VERIFIED XY TOOLPATH)
G00 Z50
M05
M30"""
                                }
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = HvRed)) { Text("GENERATE G-CODE") }
                            if (gcOutput.isNotBlank()) {
                                OutlinedTextField(value = gcOutput, onValueChange = { gcOutput = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp), label = { Text("Generated program") })
                                OutlinedButton(onClick = { /* Copy handled by Android clipboard in next native integration. */ }, modifier = Modifier.fillMaxWidth()) { Text("Review code above and copy manually") }
                            }
                            Text("WARNING: Templates are examples only. Simulate, check tool offsets, clearances, workholding and machine-specific syntax before running.", color = Color(0xFFFFC66D), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    "Tap & Clearance" -> {
                        PageHeading("TAP & CLEARANCE", "Metric coarse tap drill reference", "HV / 04")
                        Panel {
                            Text("Select metric thread", color = HvMuted)
                            val tapSizes = listOf("M3","M4","M5","M6","M8","M10","M12","M14","M16","M18","M20","M22","M24")
                            var expanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                                OutlinedTextField(value = tapSize, onValueChange = {}, readOnly = true, label = { Text("Thread size") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    tapSizes.forEach { size -> DropdownMenuItem(text = { Text(size) }, onClick = { tapSize = size; expanded = false }) }
                                }
                            }
                            val data = mapOf("M3" to Triple(0.5,2.5,3.2),"M4" to Triple(0.7,3.3,4.3),"M5" to Triple(0.8,4.2,5.3),"M6" to Triple(1.0,5.0,6.4),"M8" to Triple(1.25,6.8,8.4),"M10" to Triple(1.5,8.5,10.5),"M12" to Triple(1.75,10.2,13.0),"M14" to Triple(2.0,12.0,15.0),"M16" to Triple(2.0,14.0,17.0),"M18" to Triple(2.5,15.5,19.0),"M20" to Triple(2.5,17.5,21.0),"M22" to Triple(2.5,19.5,23.0),"M24" to Triple(3.0,21.0,25.0))
                            val t = data[tapSize] ?: Triple(1.5,8.5,10.5)
                            ResultRow("Thread pitch", "${t.first} mm")
                            ResultRow("Tap drill (basic)", "${t.second} mm")
                            ResultRow("Clearance drill (normal)", "${t.third} mm")
                            Text("Reference values for metric coarse threads. Confirm fit class, material and applicable standard before production.", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        SectionHeader("METRIC COARSE TAP DRILL CHART", "Basic reference sizes")
                        Panel {
                            Text("Size       Pitch       Tap drill       Clearance", color = Color.White, fontWeight = FontWeight.Bold)
                            listOf("M3  0.5  2.5  3.2","M4  0.7  3.3  4.3","M5  0.8  4.2  5.3","M6  1.0  5.0  6.4","M8  1.25  6.8  8.4","M10  1.5  8.5  10.5","M12  1.75  10.2  13","M14  2.0  12  15","M16  2.0  14  17","M18  2.5  15.5  19","M20  2.5  17.5  21","M22  2.5  19.5  23","M24  3.0  21  25").forEach { Text(it, color = HvMuted, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                    else -> {
                        PageHeading("SETTINGS", "Machine defaults and display", "HV / 05")
                        Panel {
                            HvField("Default machine maximum RPM", defaultMaxRpm) { defaultMaxRpm = it }
                            ResultRow("Feed calculator standard", unitSystem)
                            Text("Metric: mm, m/min, mm/min. Inch: in, SFM, IPM.", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { machineLimit = defaultMaxRpm; hasCalculated = false }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = HvRed)) { Text("APPLY DEFAULT RPM TO FEED CALCULATOR") }
                            Text("App version 1.1 • HYDRO VISION • Offline calculator", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                            Text("Settings are local to this app session in this build. Machine values must be checked against the actual machine specification.", color = Color(0xFFFFC66D), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text("HYDRO VISION  •  CNC & VMC ENGINEERING", color = HvMuted, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    onCalculate: () -> Unit,
    onTools: () -> Unit,
    onReference: () -> Unit,
    onCnc: () -> Unit,
    onMore: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("ENGINEERING WORKSPACE", color = HvRed, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Text("Welcome to HYDRO VISION", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Precision tools for your workshop.", color = HvMuted, style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("QUICK ACCESS", "Jump back into your daily engineering tasks")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardModuleCard("Feed Calculator", "RPM, feed and cutting speed", "OPEN", Icons.Default.Calculate, Modifier.weight(1f), onCalculate)
            DashboardModuleCard("Tool Library", "Saved VMC and CNC tools", "OPEN", Icons.Default.Build, Modifier.weight(1f), onTools)
        }
        SectionHeader("ENGINEERING MODULES", "Your connected engineering workspace")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardModuleCard("Machining", "Cutting data and machining", "OPEN", Icons.Default.Speed, Modifier.weight(1f), onCalculate)
            DashboardModuleCard("Reference Charts", "Thread and drill references", "OPEN", Icons.Default.BarChart, Modifier.weight(1f), onReference)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardModuleCard("CNC Programming", "G-code templates", "OPEN", Icons.Default.Code, Modifier.weight(1f), onCnc)
            DashboardModuleCard("More Modules", "Explore the full suite", "VIEW", Icons.Default.Tune, Modifier.weight(1f), onMore)
        }
        Surface(color = Color(0xFF111923), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, HvLine)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = HvRed, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("OFFLINE ENGINEERING SUITE", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Your tools and saved tool data stay on this device.", color = HvMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun DashboardModuleCard(
    title: String,
    description: String,
    status: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 142.dp),
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, HvLine),
        shadowElevation = 4.dp
    ) {
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF1B2936), Color(0xFF0D141D)))).padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0xFF321820), shape = RoundedCornerShape(11.dp)) {
                    Icon(icon, contentDescription = title, tint = HvRed, modifier = Modifier.padding(9.dp).size(24.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(status, color = if (status == "COMING SOON") HvMuted else HvRed, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(description, color = HvMuted, style = MaterialTheme.typography.bodySmall, minLines = 2)
        }
    }
}

@Composable
private fun PageHeading(title: String, subtitle: String, code: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(8.dp).height(48.dp).background(Brush.horizontalGradient(listOf(Color(0xFFFF4652), Color(0xFF8E101B))), RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp)
            Text(subtitle, color = HvMuted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        Surface(color = Color(0xFF1B0C11), shape = RoundedCornerShape(9.dp), border = BorderStroke(1.5.dp, HvRed)) {
            Text(code, color = HvRed, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Color.Transparent, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.4.dp, HvLine), shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF18232F), Color(0xFF0A1017)))).padding(14.dp), verticalArrangement = Arrangement.spacedBy(13.dp), content = content)
    }
}

@Composable
private fun HvLogoMark() {
    Image(
        painter = painterResource(id = R.drawable.ic_hv_mark),
        contentDescription = "HYDRO VISION logo",
        modifier = Modifier.size(66.dp)
    )
}

@Composable
private fun SelectTile(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(16.dp), border = BorderStroke(if (selected) 2.dp else 1.4.dp, if (selected) Color(0xFFFF4652) else HvLine), shadowElevation = if (selected) 7.dp else 2.dp) {
        Row(Modifier.fillMaxWidth().height(88.dp).background(if (selected) Brush.linearGradient(listOf(Color(0xFFB92330), Color(0xFF3B1119), Color(0xFF101923))) else Brush.linearGradient(listOf(Color(0xFF24313E), Color(0xFF0B1119)))).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(if (text == "VMC Milling") Icons.Default.Build else Icons.Default.Speed, null, tint = Color.White, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(9.dp))
            Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = HvMuted, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(value = value, onValueChange = onValue, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = HvRed, cursorColor = HvRed,
                unfocusedBorderColor = HvLine, unfocusedTextColor = Color.White, focusedTextColor = Color.White))
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = HvMuted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

private data class HvCadVertex(val x: Double, val y: Double, val z: Double)
private data class HvCadTriangle(val a: HvCadVertex, val b: HvCadVertex, val c: HvCadVertex)
private data class HvCadMesh(val triangles: List<HvCadTriangle>, val label: String)

private object HvCadEngine {
    fun build(shape: String, diameter: Double, length: Double, width: Double, height: Double, wall: Double): HvCadMesh? {
        if (shape == "Solid Cylinder" && diameter > 0 && length > 0) return cylinder(diameter / 2.0, length, 0.0, "Solid Cylinder")
        if (shape == "Hollow Tube" && diameter > 0 && length > 0 && wall > 0 && wall < diameter / 2.0) return cylinder(diameter / 2.0, length, diameter / 2.0 - wall, "Hollow Tube")
        if (shape == "Rectangular Block" && width > 0 && length > 0 && height > 0) return block(width, length, height)
        return null
    }
    private fun cylinder(ro: Double, len: Double, ri: Double, label: String): HvCadMesh {
        val tris = mutableListOf<HvCadTriangle>(); val n = 64
        fun v(r: Double, i: Int, z: Double): HvCadVertex { val a = 2.0 * Math.PI * i / n; return HvCadVertex(r * kotlin.math.cos(a), r * kotlin.math.sin(a), z) }
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ob0=v(ro,i,0.0); val ob1=v(ro,j,0.0); val ot0=v(ro,i,len); val ot1=v(ro,j,len)
            tris.add(HvCadTriangle(ob0,ob1,ot1)); tris.add(HvCadTriangle(ob0,ot1,ot0))
            if (ri == 0.0) {
                tris.add(HvCadTriangle(HvCadVertex(0.0,0.0,0.0),ob1,ob0))
                tris.add(HvCadTriangle(HvCadVertex(0.0,0.0,len),ot0,ot1))
            } else {
                val ib0=v(ri,i,0.0); val ib1=v(ri,j,0.0); val it0=v(ri,i,len); val it1=v(ri,j,len)
                tris.add(HvCadTriangle(ib0,it1,ib1)); tris.add(HvCadTriangle(ib0,it0,it1))
                tris.add(HvCadTriangle(ob0,ot0,it0)); tris.add(HvCadTriangle(ob0,it0,ib0))
                tris.add(HvCadTriangle(ob1,ib1,it1)); tris.add(HvCadTriangle(ob1,it1,ot1))
            }
        }
        return HvCadMesh(tris,label)
    }
    private fun block(w: Double, l: Double, h: Double): HvCadMesh {
        val x=w/2; val y=l/2; val z=h/2
        val p=listOf(HvCadVertex(-x,-y,-z),HvCadVertex(x,-y,-z),HvCadVertex(x,y,-z),HvCadVertex(-x,y,-z),HvCadVertex(-x,-y,z),HvCadVertex(x,-y,z),HvCadVertex(x,y,z),HvCadVertex(-x,y,z))
        val faces=listOf(intArrayOf(0,2,1,0,3,2),intArrayOf(4,5,6,4,6,7),intArrayOf(0,1,5,0,5,4),intArrayOf(1,2,6,1,6,5),intArrayOf(2,3,7,2,7,6),intArrayOf(3,0,4,3,4,7))
        val t=mutableListOf<HvCadTriangle>(); faces.forEach { f -> for(i in f.indices step 3) t.add(HvCadTriangle(p[f[i]],p[f[i+1]],p[f[i+2]])) }
        return HvCadMesh(t,"Rectangular Block")
    }
    fun toBinaryStl(mesh: HvCadMesh): ByteArray {
        val out=java.io.ByteArrayOutputStream(); val d=java.io.DataOutputStream(out)
        d.write(ByteArray(80)); writeIntLE(d,mesh.triangles.size)
        mesh.triangles.forEach { t ->
            val ux=t.b.x-t.a.x; val uy=t.b.y-t.a.y; val uz=t.b.z-t.a.z
            val vx=t.c.x-t.a.x; val vy=t.c.y-t.a.y; val vz=t.c.z-t.a.z
            var nx=uy*vz-uz*vy; var ny=uz*vx-ux*vz; var nz=ux*vy-uy*vx
            val mag=kotlin.math.sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(1e-12); nx/=mag; ny/=mag; nz/=mag
            listOf(nx,ny,nz,t.a.x,t.a.y,t.a.z,t.b.x,t.b.y,t.b.z,t.c.x,t.c.y,t.c.z).forEach { writeFloatLE(d,it.toFloat()) }
            d.writeByte(0); d.writeByte(0)
        }
        return out.toByteArray()
    }
    private fun writeIntLE(d: java.io.DataOutputStream,v:Int) { d.writeByte(v); d.writeByte(v ushr 8); d.writeByte(v ushr 16); d.writeByte(v ushr 24) }
    private fun writeFloatLE(d: java.io.DataOutputStream,v:Float) = writeIntLE(d,java.lang.Float.floatToIntBits(v))
}

@Composable
private fun HvCadPreview(mesh: HvCadMesh) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(210.dp).background(Color(0xFF080E15),RoundedCornerShape(12.dp))) {
        val all=mesh.triangles.flatMap { listOf(it.a,it.b,it.c) }
        val maxDim=(all.maxOf { maxOf(kotlin.math.abs(it.x),kotlin.math.abs(it.y),kotlin.math.abs(it.z)) }).coerceAtLeast(1.0)
        fun project(v: HvCadVertex): androidx.compose.ui.geometry.Offset {
            val px=(v.x-v.y)*0.866; val py=(v.x+v.y)*0.5-v.z
            val scale=(size.minDimension*0.72/maxDim).toFloat()
            return androidx.compose.ui.geometry.Offset(size.width/2+px.toFloat()*scale,size.height/2+py.toFloat()*scale)
        }
        mesh.triangles.forEach { tri ->
            val a=project(tri.a); val b=project(tri.b); val c=project(tri.c)
            drawLine(Color(0xFFB7C2CE),a,b,1.2f); drawLine(Color(0xFFB7C2CE),b,c,1.2f); drawLine(Color(0xFFB7C2CE),c,a,1.2f)
        }
    }
}

@Composable
private fun HvDesignStudioScreen(
    sourceName: String, onPickDrawing: () -> Unit, onClear: () -> Unit,
    shape: String, onShape: (String) -> Unit, diameter: String, onDiameter: (String) -> Unit,
    length: String, onLength: (String) -> Unit, width: String, onWidth: (String) -> Unit,
    height: String, onHeight: (String) -> Unit, wall: String, onWall: (String) -> Unit,
    mesh: HvCadMesh?, onGenerate: () -> Unit, onExport: () -> Unit
) {
    var shapeMenu by remember { mutableStateOf(false) }
    PageHeading("HV 3D CAD STUDIO", "Parametric modelling • mesh preview • STL export", "HV / CAD")
    Panel {
        SectionHeader("01  DRAWING SOURCE", "Attach a reference photo or PDF for manual dimension checking")
        Text(if (sourceName.isBlank()) "No drawing selected" else sourceName, color = Color.White, fontWeight = FontWeight.Bold)
        Button(onClick = onPickDrawing, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = HvRed)) { Text("SELECT PHOTO / PDF") }
        if (sourceName.isNotBlank()) TextButton(onClick = onClear) { Text("REMOVE FILE",color=HvRed) }
        Text("The attached drawing is a reference only in this build; dimensions are entered below. Automatic drawing recognition is not yet connected.",color=HvMuted,style=MaterialTheme.typography.bodySmall)
    }
    SectionHeader("02  PARAMETRIC 3D MODEL", "Enter verified dimensions in millimetres")
    Panel {
        ExposedDropdownMenuBox(expanded=shapeMenu,onExpandedChange={shapeMenu=!shapeMenu}) {
            OutlinedTextField(value=shape,onValueChange={},readOnly=true,label={Text("Component type")},modifier=Modifier.menuAnchor().fillMaxWidth())
            ExposedDropdownMenu(expanded=shapeMenu,onDismissRequest={shapeMenu=false}) {
                listOf("Solid Cylinder","Hollow Tube","Rectangular Block").forEach { item -> DropdownMenuItem(text={Text(item)},onClick={onShape.also { shapeMenu=false }.let { { onShape(item); shapeMenu=false } }) }
            }
        }
        if (shape=="Rectangular Block") {
            HvField("Width (mm)",width,onWidth); HvField("Length (mm)",length,onLength); HvField("Height (mm)",height,onHeight)
        } else {
            HvField("Outside diameter (mm)",diameter,onDiameter); HvField("Length (mm)",length,onLength)
            if (shape=="Hollow Tube") HvField("Wall thickness (mm)",wall,onWall)
        }
        Button(onClick=onGenerate,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=HvRed)) { Text("GENERATE 3D MODEL") }
        if (mesh!=null) {
            Text("MODEL READY  •  ${mesh.triangles.size} TRIANGLES",color=Color(0xFF75D69A),fontWeight=FontWeight.Bold)
            HvCadPreview(mesh)
            Button(onClick=onExport,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF263747))) { Text("EXPORT BINARY STL") }
        } else Text("Supported: solid cylinder, hollow tube and rectangular block.",color=HvMuted,style=MaterialTheme.typography.bodySmall)
    }
    SectionHeader("03  CAD OUTPUT ROADMAP", "Additional native CAD formats are separate engine integrations")
    Panel {
        ResultRow("Available in this build","STL mesh export")
        ResultRow("Planned","STEP / SolidWorks")
        ResultRow("Planned","DXF / PDF drawing")
        Text("STL is a faceted mesh, not an editable parametric SolidWorks feature tree. STEP and native drawing export are not included yet.",color=Color(0xFFFFC66D),style=MaterialTheme.typography.bodySmall)
    }
    Text("Manufacturing note: verify all dimensions, wall thickness, tolerances and geometry before machining or release.",color=HvMuted,style=MaterialTheme.typography.bodySmall)
}
