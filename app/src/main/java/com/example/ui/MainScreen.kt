package com.example.ui

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PantryItem
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

// Category helper
val FOOD_CATEGORIES = listOf(
    "Vegetables", "Fruits", "Dairy", "Meat", "Grains", "Pantry", "Beverages", "Spices", "Sweets", "Other"
)

fun getCategoryEmoji(category: String): String {
    return when (category.lowercase(Locale.ROOT)) {
        "vegetables", "vegetable" -> "🥦"
        "fruits", "fruit" -> "🍎"
        "dairy & eggs", "dairy", "eggs" -> "🥛"
        "meat & seafood", "meat", "seafood", "poultry" -> "🍗"
        "bakery & grains", "bakery", "grains", "bread" -> "🍞"
        "pantry & cans", "pantry", "cans", "canned" -> "🥫"
        "beverages", "beverage", "drinks" -> "🥤"
        "herbs & spices", "spices", "herbs" -> "🍃"
        "cheese" -> "🧀"
        "sweets & frozen", "frozen", "sweets" -> "🍦"
        else -> "🍽️"
    }
}

// Convert image URI to Bitmap
fun uriToBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
        BitmapFactory.decodeStream(inputStream).also {
            inputStream?.close()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: PantryViewModel = viewModel()
) {
    var selectedTab by remember { mutableStateOf(0) }
    val pantryItems by viewModel.allItems.collectAsState()
    val scanState by viewModel.scanState.collectAsState()
    val recipeState by viewModel.recipeState.collectAsState()
    val selectedItemIds by viewModel.selectedItemIds.collectAsState()

    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    // Edge-to-edge support configuration - scaffold respects bottom insets
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "🥗 SmartFridge",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(24.getBadgeSizeByItemCount(pantryItems))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = pantryItems.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(onClick = { viewModel.clearAllItems() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Empty Pantry",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier.navigationBarsPadding() // Ensures safety overlay for system gesture pill
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Menu, contentDescription = "Pantry") },
                    label = { Text("Pantry", fontWeight = FontWeight.SemiBold) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Search, contentDescription = "AI Scanner") },
                    label = { Text("Receipt AI", fontWeight = FontWeight.SemiBold) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Star, contentDescription = "Chef Studio") },
                    label = { Text("Chef Recipes", fontWeight = FontWeight.SemiBold) }
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    text = { Text("Add Food", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Add Food") },
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.95f)
                        )
                    )
                )
        ) {
            when (selectedTab) {
                0 -> PantryTab(
                    pantryItems = pantryItems,
                    selectedItemIds = selectedItemIds,
                    onToggleJoinRecipe = { viewModel.toggleItemSelection(it) },
                    onDelete = { viewModel.deleteItem(it) },
                    onSuggestRecipesShortCut = {
                        selectedTab = 2
                        viewModel.generateRecipes()
                    }
                )
                1 -> ScannerTab(
                    scanState = scanState,
                    onScanText = { viewModel.scanReceiptText(it) },
                    onScanImage = { viewModel.scanReceiptImage(it) },
                    onSaveItems = { viewModel.saveScannedItems(it) },
                    onDismiss = { viewModel.dismissScanState() }
                )
                2 -> ChefRecipesTab(
                    recipeState = recipeState,
                    pantryItems = pantryItems,
                    selectedItemIds = selectedItemIds,
                    onToggleSelect = { viewModel.toggleItemSelection(it) },
                    onGenerate = { viewModel.generateRecipes() },
                    onDismiss = { viewModel.dismissRecipeState() },
                    onClearSelection = { viewModel.clearItemSelection() }
                )
            }

            if (showAddDialog) {
                AddManualFoodDialog(
                    onDismiss = { showAddDialog = false },
                    onConfirm = { name, category, days, qty, notes ->
                        val cal = Calendar.getInstance()
                        cal.add(Calendar.DAY_OF_YEAR, days)
                        viewModel.insertItem(name, category, cal.timeInMillis, qty, notes)
                        showAddDialog = false
                    }
                )
            }
        }
    }
}

// Small Int extension to calculate badge size elegantly
private fun Int.getBadgeSizeByItemCount(items: List<PantryItem>): androidx.compose.ui.unit.Dp {
    return if (items.isEmpty()) 0.dp else 24.dp
}

@Composable
fun PantryTab(
    pantryItems: List<PantryItem>,
    selectedItemIds: Set<Int>,
    onToggleJoinRecipe: (Int) -> Unit,
    onDelete: (PantryItem) -> Unit,
    onSuggestRecipesShortCut: () -> Unit
) {
    if (pantryItems.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "📦",
                    fontSize = 72.sp,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Your Fridge is Empty",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Add foods manually or use the AI Receipt Scanner to build your inventory of fresh ingredients!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        val now = System.currentTimeMillis()
        val sortedList = pantryItems.sortedBy { it.expiryDate }

        // Find items expiring within 3 days
        val dyingItems = sortedList.filter {
            val d = ((it.expiryDate - now) / (1000 * 60 * 60 * 24)).toInt()
            d <= 3
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 80.dp)
        ) {
            // "Use It or Lose It" alert pane if we have items expiring soon
            if (dyingItems.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp)
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "⚠️",
                                    fontSize = 24.sp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Use It or Lose It Alerts!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "You have ${dyingItems.size} food item(s) nearing expiration! Prevent wasting them by generating a healthy custom recipe right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onSuggestRecipesShortCut,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Find Recipe",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Make Recipe", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Pantry statistics metrics banner
            item {
                PantryMetricsHeader(totalItems = pantryItems.size, criticalItems = dyingItems.size)
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Inventory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "Tap circle to cook",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                }
            }

            items(sortedList, key = { it.id }) { item ->
                PantryItemRow(
                    item = item,
                    selected = selectedItemIds.contains(item.id),
                    onToggleRecipe = { onToggleJoinRecipe(item.id) },
                    onDelete = { onDelete(item) }
                )
            }
        }
    }
}

@Composable
fun PantryMetricsHeader(totalItems: Int, criticalItems: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = totalItems.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Active Items",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(40.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val color = if (criticalItems > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                Text(
                    text = criticalItems.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = color
                )
                Text(
                    text = "Nearing Spoiling",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(40.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val score = if (totalItems == 0) "—" else if (criticalItems == 0) "100%" else if (criticalItems <= 2) "85%" else "60%"
                Text(
                    text = score,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = "Freshness Score",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PantryItemRow(
    item: PantryItem,
    selected: Boolean,
    onToggleRecipe: () -> Unit,
    onDelete: () -> Unit
) {
    val expiryDays = ((item.expiryDate - System.currentTimeMillis()) / (24 * 60 * 60 * 1000)).toInt()

    val colors = when {
        expiryDays < 0 -> ColorTriple(
            cardBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f),
            textColor = MaterialTheme.colorScheme.error,
            badgeText = "Expired"
        )
        expiryDays <= 3 -> ColorTriple(
            cardBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.15f),
            textColor = MaterialTheme.colorScheme.tertiary,
            badgeText = if (expiryDays == 0) "Today!" else "$expiryDays Days Left"
        )
        else -> ColorTriple(
            cardBg = MaterialTheme.colorScheme.surface,
            textColor = MaterialTheme.colorScheme.primary,
            badgeText = "$expiryDays Days Left"
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circle checklist selector for creating recipes
            IconButton(
                onClick = onToggleRecipe,
                modifier = Modifier.size(36.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxSize(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = getCategoryEmoji(item.category),
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${item.quantity}  •  ${item.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Expiry countdown pill
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.textColor.copy(alpha = 0.1f),
            ) {
                Text(
                    text = colors.badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textColor,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Item",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

data class ColorTriple(val cardBg: Color, val textColor: Color, val badgeText: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerTab(
    scanState: ReceiptScanState,
    onScanText: (String) -> Unit,
    onScanImage: (Bitmap) -> Unit,
    onSaveItems: (List<ScannedItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var inputReceiptText by remember { mutableStateOf("") }

    // Contracts for capturing image from System camera / Picker
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = uriToBitmap(context, uri)
            if (bitmap != null) {
                onScanImage(bitmap)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            onScanImage(bitmap)
        }
    }

    // Beautiful Preset receipts for effortless simulator testing
    val presets = listOf(
        PresetReceipt(
            title = "🥖 Sage Bakery",
            content = "SAGE ARTISANAL BAKERY\n-------------------\nWHOLE SOURDOUGH BREAK  4.99\nFRESH FRENCH BAGUETTES 2.49\nCREAM CHEESE SPREAD   3.19\n-------------------\nTHANK YOU!"
        ),
        PresetReceipt(
            title = "🥦 Sage Greens",
            content = "SAGE GREENS GROCERS\n-------------------\nORGANIC SPINACH BAG   1.99\nFRESH BUNCH CORIANDER  0.89\nSWEET CHERRY TOMATOES  2.29\nRIPE HASS AVOCADOS 3CT  3.49\nCHICKEN BREAST 500G    5.99\n-------------------\nTOTAL $14.65"
        ),
        PresetReceipt(
            title = "🥛 Healthy Dairy",
            content = "ORGANIC DAIRY HOUSE\n-------------------\nFRESH WHOLE MILK 2L     3.99\nFREE RANGE EGGS 12PK    4.59\nGREEK YOGURT STRAWBERRY 2.49\nMILD CHEDDAR CHEESE BLOCK 4.29\n-------------------\nTOTAL $15.36"
        )
    )

    when (scanState) {
        is ReceiptScanState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 4.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Chef AI Parsing Receipt...",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Gemini is scanning food names, categorizing ingredients, and predicting shelf lives to populate your digital fridge.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        is ReceiptScanState.Success -> {
            ReviewScannedItemsDialog(
                scannedItems = scanState.items,
                onConfirm = onSaveItems,
                onDismiss = onDismiss
            )
        }

        is ReceiptScanState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("❌", fontSize = 54.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "AI Scanner Failed",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = scanState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = onDismiss) {
                        Text("Try Again", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        is ReceiptScanState.Idle -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 60.dp)
            ) {
                item {
                    Text(
                        text = "Receipt Scan & Scribe",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Scan a physical receipt with your camera, pick a photo, or utilize our scribe keyboard to insert items.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Camera & Gallery Scanner",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Take a crisp picture of your grocery checkout receipt. Gemini's Multimodal AI will digest names, calculate shelf life, and update your stocks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { cameraLauncher.launch() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Camera")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Camera", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Gallery")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gallery", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Demo presets section to ensure zero friction experience in emulator
                item {
                    Column {
                        Text(
                            text = "💡 Tap a Demo Receipt (Instant Simulator)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            presets.forEach { preset ->
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onScanText(preset.content) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Pantry Scribe Keyboard",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Don't have a visual receipt? Comma-separate some foods (e.g., '1 milk, 12 eggs, chicken breast, bread') and witness chef AI digest them instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = inputReceiptText,
                                onValueChange = { inputReceiptText = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("E.g., spinach bunch, 1 Greek milk, sourdough loaf, 5 red apples") },
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = false,
                                maxLines = 4,
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(10.dp)
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (inputReceiptText.isNotBlank()) {
                                        onScanText(inputReceiptText)
                                    }
                                },
                                enabled = inputReceiptText.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, contentDescription = "Parse Scribe")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("AI Scribe Digest", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class PresetReceipt(val title: String, val content: String)

@Composable
fun ReviewScannedItemsDialog(
    scannedItems: List<ScannedItem>,
    onConfirm: (List<ScannedItem>) -> Unit,
    onDismiss: () -> Unit
) {
    // Hold local states for items to enable editing before import
    val activeList = remember { mutableStateListOf<LocalScannedItemState>().apply {
        addAll(scannedItems.map { LocalScannedItemState(it.name, it.category, it.quantity, it.estimatedDaysToLive.toString()) })
    }}

    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("👩‍🌾", fontSize = 28.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Chef AI Review Desk",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Adjust lists, quantities, and expirations before stock import.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(activeList) { index, item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = item.name,
                                    onValueChange = { activeList[index] = item.copy(name = it) },
                                    label = { Text("Name", fontSize = 10.sp) },
                                    modifier = Modifier.weight(1.5f),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                OutlinedTextField(
                                    value = item.quantity,
                                    onValueChange = { activeList[index] = item.copy(quantity = it) },
                                    label = { Text("Qty", fontSize = 10.sp) },
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Expiry textbox
                                OutlinedTextField(
                                    value = item.daysToExpiry,
                                    onValueChange = { activeList[index] = item.copy(daysToExpiry = it) },
                                    label = { Text("Shelf Life (Days)", fontSize = 10.sp) },
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))

                                // Category Dropdown (or a simple text box that parses nicely)
                                OutlinedTextField(
                                    value = item.category,
                                    onValueChange = { activeList[index] = item.copy(category = it) },
                                    label = { Text("Category", fontSize = 10.sp) },
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )

                                Spacer(modifier = Modifier.width(4.dp))

                                IconButton(onClick = { activeList.removeAt(index) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Remove item",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Discard", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val finalItems = activeList.map {
                            val days = it.daysToExpiry.toIntOrNull() ?: 7
                            ScannedItem(it.name, it.category, it.quantity, days)
                        }
                        onConfirm(finalItems)
                    },
                    modifier = Modifier.weight(1.5f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Import Items (${activeList.size})", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

data class LocalScannedItemState(
    val name: String,
    val category: String,
    val quantity: String,
    val daysToExpiry: String
)

@Composable
fun ChefRecipesTab(
    recipeState: RecipeState,
    pantryItems: List<PantryItem>,
    selectedItemIds: Set<Int>,
    onToggleSelect: (Int) -> Unit,
    onGenerate: () -> Unit,
    onDismiss: () -> Unit,
    onClearSelection: () -> Unit
) {
    if (recipeState is RecipeState.Loading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    strokeWidth = 4.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Chef AI Compiling Recipes...",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Utilizing ingredients nearest to expiration first to build mouthwatering zero-waste solutions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        }
    } else if (recipeState is RecipeState.Success) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 60.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Suggested Chef Creations",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Clear, contentDescription = "Close recipes")
                    }
                }
                Text(
                    text = "Chef AI suggested these recipes to minimize waste and deliver exquisite taste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }

            items(recipeState.recipes) { recipe ->
                ChefRecipeCard(recipe = recipe)
            }

            item {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Reset & Create Different Dishes", fontWeight = FontWeight.Bold)
                }
            }
        }
    } else if (recipeState is RecipeState.Error) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("👩‍🍳", fontSize = 64.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Chef AI Stumbled",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = recipeState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = onDismiss) {
                    Text("Resolve & Retry", fontWeight = FontWeight.Bold)
                }
            }
        }
    } else {
        // Recipe compiler customization panel: choose item tags, or let AI auto-target soon-expiring items
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            item {
                Text(
                    text = "Chef AI Recipe Builder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Force-feed specific ingredients or hit 'Auto-Chef' below to let AI automatically target things expiring first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Chef Formulation Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            if (selectedItemIds.isNotEmpty()) {
                                TextButton(onClick = onClearSelection) {
                                    Text("Clear Choice", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (pantryItems.isEmpty()) {
                            Text(
                                text = "Digital fridge empty. Populate foods first to utilize the Chef Builder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Selected items: ${selectedItemIds.size}. If empty, Chef AI automatically uses items nearest expiration.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            // Quick horizontal selector list
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(pantryItems) { item ->
                                    val isChosen = selectedItemIds.contains(item.id)
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = { onToggleSelect(item.id) },
                                        label = {
                                            Text(
                                                text = "${getCategoryEmoji(item.category)} ${item.name}",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onGenerate,
                            enabled = pantryItems.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("💡", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (selectedItemIds.isEmpty()) "Auto-Chef Expiring Items" else "Recipe My Choice (${selectedItemIds.size})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChefRecipeCard(recipe: Recipe) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = recipe.recipeName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = recipe.prepTime,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Difficulty: ${recipe.difficulty}  •  ${recipe.usedIngredients.size} items saved!",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = recipe.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Divider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Saved Ingredients Used:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    recipe.usedIngredients.forEach { ing ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Text("✅", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = ing,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (recipe.extraIngredients.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Extra items you might need:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        recipe.extraIngredients.forEach { extra ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Text("➕", fontSize = 12.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = extra,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Cooking instructions:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    recipe.instructions.forEachIndexed { i, step ->
                        var isStepChecked by remember { mutableStateOf(false) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isStepChecked = !isStepChecked }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = isStepChecked,
                                onCheckedChange = { isStepChecked = it },
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${i + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isStepChecked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (expanded) "Tap to collapse ▲" else "Tap to view full recipe details ▼",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun AddManualFoodDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: String, daysToExpiry: Int, quantity: String, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Vegetables") }
    var quantity by remember { mutableStateOf("") }
    var daysSlider by remember { mutableFloatStateOf(7f) }
    var notes by remember { mutableStateOf("") }

    val context = LocalContext.current
    var isDatePickerChosen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "🥗 Add Food Manually",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Food Name") },
                    placeholder = { Text("E.g., Organic Bananas") },
                    textStyle = MaterialTheme.typography.bodySmall,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Quantity & Units") },
                    placeholder = { Text("E.g., 5 units or 200g") },
                    textStyle = MaterialTheme.typography.bodySmall,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Text(
                        text = "Category: $category",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    // Flow selector of category tags
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(FOOD_CATEGORIES) { cat ->
                            val selected = category == cat
                            FilterChip(
                                selected = selected,
                                onClick = { category = cat },
                                label = { Text("${getCategoryEmoji(cat)} $cat", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                // Slider of estimated shelf life
                Column {
                    val daysInt = daysSlider.toInt()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Estimated Shelf-life: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$daysInt days",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Slider(
                        value = daysSlider,
                        onValueChange = { daysSlider = it },
                        valueRange = 1f..31f,
                        steps = 30
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(3, 7, 14, 21).forEach { dayVal ->
                            OutlinedButton(
                                onClick = { daysSlider = dayVal.toFloat() },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("$dayVal d", fontSize = 10.sp)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Extra notes (optional)") },
                    textStyle = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val qty = quantity.ifBlank { "1 unit" }
                        onConfirm(name.trim(), category, daysSlider.toInt(), qty, notes.trim())
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Confirm", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
