package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.api.Content
import com.example.api.GeminiRequest
import com.example.api.GenerationConfig
import com.example.api.InlineData
import com.example.api.Part
import com.example.api.RetrofitClient
import com.example.data.PantryDatabase
import com.example.data.PantryItem
import com.example.data.PantryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Calendar

sealed interface ReceiptScanState {
    object Idle : ReceiptScanState
    object Loading : ReceiptScanState
    data class Success(val items: List<ScannedItem>) : ReceiptScanState
    data class Error(val message: String) : ReceiptScanState
}

data class ScannedItem(
    val name: String,
    val category: String,
    val quantity: String,
    val estimatedDaysToLive: Int
)

sealed interface RecipeState {
    object Idle : RecipeState
    object Loading : RecipeState
    data class Success(val recipes: List<Recipe>) : RecipeState
    data class Error(val message: String) : RecipeState
}

data class Recipe(
    val recipeName: String,
    val description: String,
    val usedIngredients: List<String>,
    val extraIngredients: List<String>,
    val instructions: List<String>,
    val prepTime: String,
    val difficulty: String
)

class PantryViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PantryDatabase.getDatabase(application)
    private val repository = PantryRepository(database.pantryDao())

    // All active pantry items
    val allItems: StateFlow<List<PantryItem>> = repository.allItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Set of selected item IDs for the custom recipe generator
    private val _selectedItemIds = MutableStateFlow<Set<Int>>(emptySet())
    val selectedItemIds = _selectedItemIds.asStateFlow()

    // Receipt OCR/Scan state
    private val _scanState = MutableStateFlow<ReceiptScanState>(ReceiptScanState.Idle)
    val scanState = _scanState.asStateFlow()

    // Recipe generator state
    private val _recipeState = MutableStateFlow<RecipeState>(RecipeState.Idle)
    val recipeState = _recipeState.asStateFlow()

    fun toggleItemSelection(id: Int) {
        val current = _selectedItemIds.value
        _selectedItemIds.value = if (current.contains(id)) {
            current - id
        } else {
            current + id
        }
    }

    fun clearItemSelection() {
        _selectedItemIds.value = emptySet()
    }

    fun insertItem(name: String, category: String, expiryTime: Long, quantity: String, notes: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertItem(
                PantryItem(
                    name = name,
                    category = category,
                    expiryDate = expiryTime,
                    quantity = quantity,
                    notes = notes
                )
            )
        }
    }

    fun deleteItem(item: PantryItem) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteItem(item)
            // Remove from selection if deleted
            if (_selectedItemIds.value.contains(item.id)) {
                _selectedItemIds.value = _selectedItemIds.value - item.id
            }
        }
    }

    fun updateItem(item: PantryItem) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateItem(item)
        }
    }

    fun clearAllItems() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAll()
            _selectedItemIds.value = emptySet()
        }
    }

    fun dismissScanState() {
        _scanState.value = ReceiptScanState.Idle
    }

    fun dismissRecipeState() {
        _recipeState.value = RecipeState.Idle
    }

    /**
     * Accepts a list of parsed ScannedItems from the user review dialog
     * and persists them to the Room Database after calculating expiration timestamp.
     */
    fun saveScannedItems(items: List<ScannedItem>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (item in items) {
                val calendar = Calendar.getInstance()
                calendar.add(Calendar.DAY_OF_YEAR, item.estimatedDaysToLive)
                repository.insertItem(
                    PantryItem(
                        name = item.name,
                        category = item.category,
                        expiryDate = calendar.timeInMillis,
                        quantity = item.quantity,
                        notes = "Scanned receipt item"
                    )
                )
            }
            _scanState.value = ReceiptScanState.Idle
        }
    }

    /**
     * Converts a bitmap into JPEG base64 and calls Gemini OCR/Scan to extract items.
     */
    fun scanReceiptImage(bitmap: Bitmap) {
        _scanState.value = ReceiptScanState.Loading
        viewModelScope.launch {
            try {
                val base64Image = withContext(Dispatchers.IO) {
                    val outputStream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
                    Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                }

                val prompt = "You are an expert grocery receipt parser. Organize this receipt image and extract all purchased food items. " +
                        "For each food item, identify its category (strictly must be one of: Vegetables, Fruits, Dairy, Meat, Grains, Pantry, Beverages, Spices, Sweets, Other), " +
                        "approximate quantity with units (e.g., '1 pack', '500g', '1L', estimate if not printed), and estimate its normal shelf life starting from today in days (e.g. fresh spinach: 5 days, apples: 14 days, beef: 3 days, bread: 7 days, eggs: 14 days, milk: 7 days). " +
                        "Provide the results STRICTLY as a JSON array where each object has: " +
                        "\"name\" (capitalized name of food item), \"category\" (matching the allowed list), \"quantity\" (string), and \"estimatedDaysToLive\" (integer). " +
                        "Return only the raw JSON. Do NOT include markdown delimiters (no three backticks block) or explanations."

                val key = BuildConfig.GEMINI_API_KEY
                if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
                    _scanState.value = ReceiptScanState.Error("Gemini API key is not configured in Secrets panel!")
                    return@launch
                }

                val request = GeminiRequest(
                    contents = listOf(
                        Content(
                            parts = listOf(
                                Part(text = prompt),
                                Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Image))
                            )
                        )
                    ),
                    generationConfig = GenerationConfig(responseMimeType = "application/json")
                )

                val response = RetrofitClient.service.generateContent(key, request)
                val rawText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: throw Exception("Empty response from Gemini")

                val parsedItems = parseScannedItemsJson(rawText)
                _scanState.value = ReceiptScanState.Success(parsedItems)

            } catch (e: Exception) {
                Log.e("PantryViewModel", "Error scanning image", e)
                _scanState.value = ReceiptScanState.Error("Failed to parse receipt: ${e.message}")
            }
        }
    }

    /**
     * Alternative scan for typed list of items or copy-pasted receipt text.
     */
    fun scanReceiptText(text: String) {
        _scanState.value = ReceiptScanState.Loading
        viewModelScope.launch {
            try {
                val prompt = "You are an expert grocery organizer. Analyze this typed grocery list or receipt text: \"$text\". " +
                        "Extract all purchased food items. For each food item, identify its category (strictly must be one of: Vegetables, Fruits, Dairy, Meat, Grains, Pantry, Beverages, Spices, Sweets, Other), " +
                        "approximate quantity with units (estimate if not clear), and estimate its remaining shelf life starting today in days (e.g. spinach: 5 days, apples: 14 days, beef: 3 days, bread: 7 days, eggs: 14 days, milk: 7 days). " +
                        "Provide the results STRICTLY as a JSON array where each object has: " +
                        "\"name\" (capitalized name of food item), \"category\" (matching the allowed list), \"quantity\" (string), and \"estimatedDaysToLive\" (integer). " +
                        "Return only the raw JSON. Do NOT include markdown delimiters or formatting, just the raw JSON array."

                val key = BuildConfig.GEMINI_API_KEY
                if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
                    _scanState.value = ReceiptScanState.Error("Gemini API key is not configured in Secrets panel!")
                    return@launch
                }

                val request = GeminiRequest(
                    contents = listOf(
                        Content(
                            parts = listOf(Part(text = prompt))
                        )
                    ),
                    generationConfig = GenerationConfig(responseMimeType = "application/json")
                )

                val response = RetrofitClient.service.generateContent(key, request)
                val rawText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: throw Exception("Empty response from Gemini")

                val parsedItems = parseScannedItemsJson(rawText)
                _scanState.value = ReceiptScanState.Success(parsedItems)

            } catch (e: Exception) {
                Log.e("PantryViewModel", "Error scanning text", e)
                _scanState.value = ReceiptScanState.Error("Failed to parse list: ${e.message}")
            }
        }
    }

    /**
     * Generates custom recipes based on selected pantry items, or automatically
     * targets expiring food if nothing is selected (preventing food waste proactively!).
     */
    fun generateRecipes() {
        _recipeState.value = RecipeState.Loading
        viewModelScope.launch {
            try {
                val currentItems = allItems.value
                if (currentItems.isEmpty()) {
                    _recipeState.value = RecipeState.Error("Your digital pantry is currently empty. Add ingredients to generate recipes!")
                    return@launch
                }

                // Determine active ingredients to feed Gemini
                val selectedIds = _selectedItemIds.value
                val targetItems = if (selectedIds.isEmpty()) {
                    // Fallback: Use all items, prioritizing those closest to expiring!
                    currentItems.sortedBy { it.expiryDate }
                } else {
                    currentItems.filter { selectedIds.contains(it.id) }
                }

                val ingredientsDescription = targetItems.joinToString("\n") { item ->
                    val daysLeft = ((item.expiryDate - System.currentTimeMillis()) / (24 * 60 * 60 * 1000)).toInt()
                    val expStatus = if (daysLeft < 0) "Expired!" else if (daysLeft <= 3) "$daysLeft days left (Expiring soon!)" else "$daysLeft days left"
                    "- ${item.name} (${item.quantity}, Category: ${item.category}, Expiry Status: $expStatus)"
                }

                val prompt = "You are an award-winning chef specializing in zero-waste kitchen management. " +
                        "Based on the following ingredients currently available in the user's pantry, suggest 3 creative, delicious recipes. " +
                        "You MUST prioritize utilizing ingredients that are flagged as expiring soon to reduce food waste. " +
                        "Here are the available ingredients:\n\n$ingredientsDescription\n\n" +
                        "Provide the results STRICTLY as a JSON array of objects. Each recipe must include: " +
                        "\"recipeName\" (string), " +
                        "\"description\" (1-2 sentence description highlighting how it saves expiring ingredients), " +
                        "\"usedIngredients\" (array of strings, listing the exact available ingredients used), " +
                        "\"extraIngredients\" (array of strings, listing standard kitchen basics like salt, water, cooking oil, or minor extras the user might need), " +
                        "\"instructions\" (array of strings, step-by-step cooking steps), " +
                        "\"prepTime\" (string, e.g. '15 mins'), " +
                        "\"difficulty\" (string, e.g. 'Easy', 'Medium', 'Hard'). " +
                        "Return only the raw JSON array. Do NOT wrap in markdown coding blocks like three backticks."

                val key = BuildConfig.GEMINI_API_KEY
                if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
                    _recipeState.value = RecipeState.Error("Gemini API key is not configured in Secrets panel!")
                    return@launch
                }

                val request = GeminiRequest(
                    contents = listOf(
                        Content(
                            parts = listOf(Part(text = prompt))
                        )
                    ),
                    generationConfig = GenerationConfig(responseMimeType = "application/json")
                )

                val response = RetrofitClient.service.generateContent(key, request)
                val rawText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: throw Exception("Empty response from Gemini Chef")

                val parsedRecipes = parseRecipesJson(rawText)
                _recipeState.value = RecipeState.Success(parsedRecipes)

            } catch (e: Exception) {
                Log.e("PantryViewModel", "Error generating recipes", e)
                _recipeState.value = RecipeState.Error("Failed to generate recipes: ${e.message}")
            }
        }
    }

    private fun cleanJsonString(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json")) {
            clean = clean.removePrefix("```json")
        } else if (clean.startsWith("```")) {
            clean = clean.removePrefix("```")
        }
        if (clean.endsWith("```")) {
            clean = clean.removeSuffix("```")
        }
        return clean.trim()
    }

    private fun parseScannedItemsJson(raw: String): List<ScannedItem> {
        val result = mutableListOf<ScannedItem>()
        val cleaned = cleanJsonString(raw)
        try {
            val jsonArray = JSONArray(cleaned)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                result.add(
                    ScannedItem(
                        name = obj.getString("name"),
                        category = obj.getString("category"),
                        quantity = obj.optString("quantity", "1 unit"),
                        estimatedDaysToLive = obj.optInt("estimatedDaysToLive", 7)
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("PantryViewModel", "Error decoding parsed items JSON", e)
            throw Exception("Response format invalid: could not parse items list.")
        }
        return result
    }

    private fun parseRecipesJson(raw: String): List<Recipe> {
        val result = mutableListOf<Recipe>()
        val cleaned = cleanJsonString(raw)
        try {
            val jsonArray = JSONArray(cleaned)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)

                val usedArray = obj.getJSONArray("usedIngredients")
                val used = List(usedArray.length()) { usedArray.getString(it) }

                val extraArray = obj.getJSONArray("extraIngredients")
                val extra = List(extraArray.length()) { extraArray.getString(it) }

                val instArray = obj.getJSONArray("instructions")
                val inst = List(instArray.length()) { instArray.getString(it) }

                result.add(
                    Recipe(
                        recipeName = obj.getString("recipeName"),
                        description = obj.getString("description"),
                        usedIngredients = used,
                        extraIngredients = extra,
                        instructions = inst,
                        prepTime = obj.optString("prepTime", "20 mins"),
                        difficulty = obj.optString("difficulty", "Easy")
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("PantryViewModel", "Error decoding recipes JSON", e)
            throw Exception("Chef response is in an invalid format. Please try again!")
        }
        return result
    }
}
