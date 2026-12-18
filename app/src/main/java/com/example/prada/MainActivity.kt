package com.example.prada

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel

data class Dish(val id: Int, val name: String, val price: Int, val category: String)
data class Review(val dishId: Int, val stars: Int, val comment: String)

data class PaymentRecord(
    val id: Int,
    val table: Int,
    val itemsCount: Int,
    val subtotal: Double,
    val gst: Double,
    val total: Double,
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: Int,
    val sender: String, // "user" or "bot"
    val message: String
)

class PradaViewModel : ViewModel() {
    val menu = mutableStateListOf(
        Dish(1, "Paneer Tikka", 220, "Starters"),
        Dish(2, "Chicken 65", 260, "Starters"),
        Dish(3, "Veg Biryani", 240, "Main Course"),
        Dish(4, "Butter Chicken", 320, "Main Course"),
        Dish(5, "Butter Naan", 60, "Main Course"),
        Dish(6, "Gulab Jamun", 110, "Desserts"),
        Dish(7, "Fresh Lime Soda", 80, "Drinks")
    )
    var table by mutableIntStateOf(1)
    var role by mutableStateOf("Guest") // Guest, Staff, Manager

    // key = table to dish id, value = quantity
    val carts = mutableStateMapOf<Pair<Int, Int>, Int>()   // not yet ordered
    val orders = mutableStateMapOf<Pair<Int, Int>, Int>()  // ordered, to be billed
    val reviews = mutableStateListOf<Review>()

    // Paid orders history for daily revenue tracking
    val paymentHistory = mutableStateListOf<PaymentRecord>()

    // AI Chat Bot messages list
    val chatMessages = mutableStateListOf(
        ChatMessage(1, "bot", "Welcome to Prada Fine Dining! 🍷 I am your AI Culinary Assistant. How can I help you with recommendations, food pairings, or spice levels today?")
    )

    fun change(dishId: Int, by: Int) {
        val key = table to dishId
        val qty = (carts[key] ?: 0) + by
        if (qty > 0) carts[key] = qty else carts.remove(key)
    }

    fun lines(map: Map<Pair<Int, Int>, Int>) =
        menu.mapNotNull { d -> map[table to d.id]?.let { d to it } }

    fun totalCartItems(): Int = menu.sumOf { d -> carts[table to d.id] ?: 0 }

    fun placeOrder() = lines(carts).forEach { (d, qty) ->
        val key = table to d.id
        orders[key] = (orders[key] ?: 0) + qty
        carts.remove(key)
    }

    fun pay(): PaymentRecord? {
        val currentLines = lines(orders)
        if (currentLines.isEmpty()) return null

        val subtotal = currentLines.sumOf { (d, qty) -> d.price * qty }.toDouble()
        val gst = subtotal * 0.05
        val total = subtotal + gst
        val itemsCount = currentLines.sumOf { it.second }

        val record = PaymentRecord(
            id = paymentHistory.size + 1,
            table = table,
            itemsCount = itemsCount,
            subtotal = subtotal,
            gst = gst,
            total = total
        )
        paymentHistory.add(record)

        // Clear paid orders for current table
        currentLines.forEach { (d, _) -> orders.remove(table to d.id) }
        return record
    }

    fun totalDailyRevenue(): Double = paymentHistory.sumOf { it.total }
    fun totalDailySubtotal(): Double = paymentHistory.sumOf { it.subtotal }
    fun totalDailyGST(): Double = paymentHistory.sumOf { it.gst }
    fun totalOrdersPaid(): Int = paymentHistory.size

    fun addDish(name: String, price: Int, category: String) =
        menu.add(Dish((menu.maxOfOrNull { it.id } ?: 0) + 1, name, price, category))

    fun sendChatMessage(userText: String) {
        if (userText.isBlank()) return
        val userMsg = ChatMessage(chatMessages.size + 1, "user", userText.trim())
        chatMessages.add(userMsg)

        // AI Response Logic based on keywords
        val response = generateAiReply(userText.trim())
        chatMessages.add(ChatMessage(chatMessages.size + 1, "bot", response))
    }

    private fun generateAiReply(text: String): String {
        val query = text.lowercase()
        return when {
            query.contains("starter") || query.contains("appetizer") ->
                "For starters, I highly recommend our signature Paneer Tikka (₹220) for rich tandoori flavors or Chicken 65 (₹260) if you love a crispy, spicy bite! 🌶️"
            query.contains("main") || query.contains("biryani") || query.contains("curry") ->
                "Our top main course pairing is Veg Biryani (₹240) or Butter Chicken (₹320) served hot with garlic Butter Naan (₹60)! 🥘"
            query.contains("spicy") || query.contains("spice") ->
                "Paneer Tikka has a mild, aromatic spice level. Chicken 65 packs a bold, authentic spicy kick! You can customize spice levels with your server."
            query.contains("dessert") || query.contains("sweet") ->
                "Indulge in our classic warm Gulab Jamun (₹110) or pair it with a refreshing Fresh Lime Soda (₹80)! 🍨"
            query.contains("upi") || query.contains("pay") || query.contains("qr") ->
                "You can scan and pay instantly using our UPI QR code on the Bill page: 6361637010@pthdfc via GPay, PhonePe, or Paytm! 📲"
            query.contains("recommend") || query.contains("popular") || query.contains("best") ->
                "Our Chef's Special recommendation today: Butter Chicken + Butter Naan followed by warm Gulab Jamun! ⭐"
            else ->
                "Prada AI Note: You can explore our menu categories above, customize dish quantities (+/−), or check out instantly via UPI on the Billing page! Is there a specific cuisine or dish you'd like to ask about?"
        }
    }
}

// Professional Luxury Palette (Wine, Gold, Soft Warm Neutral)
private val WinePrimary = Color(0xFF5A1224)
private val WineDark = Color(0xFF3B0B17)
private val WineLightContainer = Color(0xFFF9ECED)
private val GoldAccent = Color(0xFFD4AF37)
private val GoldLight = Color(0xFFFDF8EA)
private val DarkText = Color(0xFF22191B)
private val SubtitleText = Color(0xFF756568)
private val LuxuryBgStart = Color(0xFFFAF6F0)
private val LuxuryBgEnd = Color(0xFFF3ECE1)
private val CardBorderColor = Color(0xFFEBE2D7)

class MainActivity : ComponentActivity() {
    private val vm: PradaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = WinePrimary,
                    primaryContainer = WineLightContainer,
                    secondary = GoldAccent,
                    secondaryContainer = GoldLight,
                    background = LuxuryBgStart,
                    surface = Color.White
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LuxuryBgStart
                ) {
                    PradaApp(vm)
                }
            }
        }
    }
}

@Composable
fun PradaApp(vm: PradaViewModel) {
    var page by remember { mutableStateOf("Home") } // Home, Cart, Bill
    var showAccountDialog by remember { mutableStateOf(false) }
    var showAiChatDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(LuxuryBgStart, LuxuryBgEnd)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header Bar with Prada Logo & Right Top Account Button
            TopHeaderBar(
                role = vm.role,
                onAccountClick = { showAccountDialog = true }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Main Page Navigation Tabs: Home (Menu) -> Cart -> Bill
            NavigationPillBar(
                currentPage = page,
                cartCount = vm.totalCartItems(),
                onPageSelected = { page = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Table Selection Carousel
            TableSelectorRow(
                selectedTable = vm.table,
                onTableSelected = { vm.table = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Content Area
            Box(modifier = Modifier.weight(1f)) {
                when (page) {
                    "Home" -> MenuPage(vm)
                    "Cart" -> CartPage(vm) { page = "Bill" }
                    "Bill" -> BillPage(vm) { page = "Home" }
                }
            }
        }

        // Floating Professional AI Assistant Chat Button
        FloatingActionButton(
            onClick = { showAiChatDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 24.dp, end = 16.dp),
            containerColor = WinePrimary,
            contentColor = GoldAccent,
            elevation = FloatingActionButtonDefaults.elevation(6.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🤖", fontSize = 18.sp)
                Text(
                    text = "Prada AI",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }

    // Right-Top Account Modal Dialog
    if (showAccountDialog) {
        AccountDialog(
            vm = vm,
            onDismiss = { showAccountDialog = false }
        )
    }

    // Professional AI Chatbot Dialog
    if (showAiChatDialog) {
        AiChatBotDialog(
            vm = vm,
            onDismiss = { showAiChatDialog = false }
        )
    }
}

@Composable
fun TopHeaderBar(
    role: String,
    onAccountClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Logo & Title
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(WinePrimary, WineDark)
                        )
                    )
                    .border(1.5.dp, GoldAccent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "P",
                    color = GoldAccent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "PRADA",
                    color = WinePrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Fine Dining & Lounge",
                    color = SubtitleText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Right Top Account Option
        Surface(
            onClick = onAccountClick,
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardBorderColor),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(WineLightContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (role == "Guest") "👤" else "🔑",
                        fontSize = 12.sp
                    )
                }
                Column {
                    Text(
                        text = "Account",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WinePrimary
                    )
                    Text(
                        text = role,
                        fontSize = 10.sp,
                        color = SubtitleText
                    )
                }
            }
        }
    }
}

@Composable
fun NavigationPillBar(
    currentPage: String,
    cartCount: Int,
    onPageSelected: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, CardBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val tabs = listOf(
                "Home" to "🍽️ Menu",
                "Cart" to "🛒 Cart",
                "Bill" to "🧾 Bill"
            )

            tabs.forEach { (key, label) ->
                val isSelected = currentPage == key
                Surface(
                    onClick = { onPageSelected(key) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) WinePrimary else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) GoldAccent else DarkText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        if (key == "Cart" && cartCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) GoldAccent else WinePrimary)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$cartCount",
                                    color = if (isSelected) WinePrimary else Color.White,
                                    fontSize = 11.sp,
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
fun TableSelectorRow(
    selectedTable: Int,
    onTableSelected: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Table:",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = WinePrimary,
            modifier = Modifier.padding(end = 4.dp)
        )
        (1..8).forEach { num ->
            val isSelected = selectedTable == num
            FilterChip(
                selected = isSelected,
                onClick = { onTableSelected(num) },
                label = {
                    Text(
                        text = "Table $num",
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WinePrimary,
                    selectedLabelColor = GoldAccent,
                    containerColor = Color.White,
                    labelColor = DarkText
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = CardBorderColor,
                    selectedBorderColor = GoldAccent,
                    borderWidth = 1.dp
                )
            )
        }
    }
}

@Composable
fun MenuPage(vm: PradaViewModel) {
    var category by remember { mutableStateOf("All") }
    var ratingDish by remember { mutableStateOf<Dish?>(null) }
    var showCustomDishDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Category Filter Chips & Custom Item Add Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val categories = listOf("All") + vm.menu.map { it.category }.distinct()
                categories.forEach { cat ->
                    val isSelected = category == cat
                    ElevatedFilterChip(
                        selected = isSelected,
                        onClick = { category = cat },
                        label = { Text(cat, fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldAccent,
                            selectedLabelColor = WineDark,
                            containerColor = Color.White,
                            labelColor = DarkText
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Custom Adding Menu Button directly on Home Page
            Button(
                onClick = { showCustomDishDialog = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WinePrimary,
                    contentColor = GoldAccent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("+ Custom", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Food Items List
        val filteredList = vm.menu.filter { category == "All" || it.category == category }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(filteredList, key = { it.id }) { d ->
                val qtyInCart = vm.carts[vm.table to d.id] ?: 0
                val reviewsForDish = vm.reviews.filter { it.dishId == d.id }

                FoodItemCard(
                    dish = d,
                    qtyInCart = qtyInCart,
                    reviews = reviewsForDish,
                    onAdd = { vm.change(d.id, 1) },
                    onSubtract = { vm.change(d.id, -1) },
                    onFeedback = { ratingDish = d }
                )
            }
        }
    }

    ratingDish?.let { dish ->
        FeedbackDialog(vm = vm, dish = dish, close = { ratingDish = null })
    }

    if (showCustomDishDialog) {
        CustomDishDialog(
            onAddDish = { name, price, cat ->
                vm.addDish(name, price, cat)
                showCustomDishDialog = false
            },
            onDismiss = { showCustomDishDialog = false }
        )
    }
}

@Composable
fun CustomDishDialog(
    onAddDish: (String, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var priceStr by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Starters") }
    var errorMsg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Custom Menu Item",
                fontWeight = FontWeight.Bold,
                color = WinePrimary,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter details to create a new food dish for the menu:", fontSize = 12.sp, color = SubtitleText)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Food Item Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it.filter(Char::isDigit) },
                    label = { Text("Price (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Starters", "Main Course", "Desserts", "Drinks").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }

                if (errorMsg.isNotEmpty()) {
                    Text(errorMsg, color = WinePrimary, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceStr.toIntOrNull()
                    if (name.isBlank() || price == null || price <= 0) {
                        errorMsg = "Please enter valid item name and price"
                    } else {
                        onAddDish(name.trim(), price, category)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WinePrimary)
            ) {
                Text("Add to Menu", color = GoldAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SubtitleText)
            }
        }
    )
}

@Composable
fun FoodItemCard(
    dish: Dish,
    qtyInCart: Int,
    reviews: List<Review>,
    onAdd: () -> Unit,
    onSubtract: () -> Unit,
    onFeedback: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dish.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dish.category,
                        fontSize = 12.sp,
                        color = SubtitleText
                    )
                }

                // Price Tag
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WineLightContainer,
                    border = BorderStroke(1.dp, WinePrimary.copy(alpha = 0.2f))
                ) {
                    Text(
                        text = "₹${dish.price}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WinePrimary
                    )
                }
            }

            // Rating display if available
            if (reviews.isNotEmpty()) {
                val avgStars = reviews.map { it.stars }.average()
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "★ %.1f".format(avgStars),
                        color = GoldAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " (${reviews.size} reviews)",
                        color = SubtitleText,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "“${reviews.last().comment.ifBlank { "Good taste" }}”",
                        color = DarkText.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Row: Quantity Stepper (Add & Subtract) + Feedback Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Feedback Text Button
                TextButton(onClick = onFeedback) {
                    Text("★ Feedback", color = SubtitleText, fontSize = 13.sp)
                }

                // Quantity Control Stepper (+ and -)
                if (qtyInCart == 0) {
                    Button(
                        onClick = onAdd,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WinePrimary,
                            contentColor = GoldAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        Text("+ Add", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WineLightContainer,
                        border = BorderStroke(1.dp, WinePrimary)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            // Subtract button
                            IconButton(
                                onClick = onSubtract,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Text(
                                    text = "−",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WinePrimary
                                )
                            }

                            // Quantity count display
                            Text(
                                text = "$qtyInCart",
                                modifier = Modifier.padding(horizontal = 8.dp),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WinePrimary
                            )

                            // Add button
                            IconButton(
                                onClick = onAdd,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Text(
                                    text = "+",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WinePrimary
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
fun FeedbackDialog(vm: PradaViewModel, dish: Dish, close: () -> Unit) {
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = close,
        title = {
            Text(
                "Feedback for ${dish.name}",
                fontWeight = FontWeight.Bold,
                color = WinePrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tap to rate:", fontSize = 13.sp, color = SubtitleText)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (s in 1..5) {
                        IconButton(onClick = { stars = s }) {
                            Text(
                                text = if (s <= stars) "★" else "☆",
                                fontSize = 28.sp,
                                color = if (s <= stars) GoldAccent else Color.Gray
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Your comments (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = WinePrimary,
                        focusedLabelColor = WinePrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    vm.reviews.add(Review(dish.id, stars, comment.trim()))
                    close()
                },
                colors = ButtonDefaults.buttonColors(containerColor = WinePrimary)
            ) {
                Text("Submit Review", color = GoldAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = close) {
                Text("Cancel", color = SubtitleText)
            }
        }
    )
}

@Composable
fun CartPage(vm: PradaViewModel, toBill: () -> Unit) {
    val lines = vm.lines(vm.carts)
    val totalAmount = lines.sumOf { (d, qty) -> d.price * qty }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Cart for Table ${vm.table}",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = WinePrimary,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        if (lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🛒", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Your cart is empty for Table ${vm.table}",
                        fontSize = 16.sp,
                        color = SubtitleText
                    )
                    Text(
                        "Go back to Home menu to add delicious food items!",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(lines) { (d, qty) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("₹${d.price} each", fontSize = 13.sp, color = SubtitleText)
                                Text(
                                    "Subtotal: ₹${d.price * qty}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WinePrimary
                                )
                            }

                            // Stepper Controls
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(WineLightContainer)
                            ) {
                                IconButton(
                                    onClick = { vm.change(d.id, -1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = WinePrimary)
                                }
                                Text(
                                    text = "$qty",
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                IconButton(
                                    onClick = { vm.change(d.id, 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WinePrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Summary & Place Order Button
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cart Subtotal:", fontWeight = FontWeight.Medium)
                        Text("₹$totalAmount", fontWeight = FontWeight.Bold, color = WinePrimary)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            vm.placeOrder()
                            toBill()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WinePrimary,
                            contentColor = GoldAccent
                        )
                    ) {
                        Text("Place Order ➔ Move to Bill", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun BillRow(a: String, b: String, c: String, d: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(a, Modifier.weight(2f), fontWeight = weight, fontSize = 14.sp)
        for (t in listOf(b, c, d)) {
            Text(t, Modifier.weight(1f), fontWeight = weight, textAlign = TextAlign.End, fontSize = 14.sp)
        }
    }
}

@Composable
fun BillPage(vm: PradaViewModel, onBackToHome: () -> Unit) {
    val lines = vm.lines(vm.orders)
    var paymentStatusMessage by remember(vm.table) { mutableStateOf("") }
    var paidRecord by remember(vm.table) { mutableStateOf<PaymentRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Billing — Table ${vm.table}",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = WinePrimary,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Top Back to Home Button
            OutlinedButton(
                onClick = onBackToHome,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WinePrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("🏠 Home", fontSize = 12.sp, color = WinePrimary, fontWeight = FontWeight.Bold)
            }
        }

        if (lines.isEmpty() && paidRecord == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🧾", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = paymentStatusMessage.ifEmpty { "No active order to bill for Table ${vm.table}" },
                        fontSize = 16.sp,
                        color = SubtitleText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onBackToHome,
                        colors = ButtonDefaults.buttonColors(containerColor = WinePrimary)
                    ) {
                        Text("🏠 Back to Home Menu", color = GoldAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (paidRecord != null) {
            // Paid Receipt View
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.5.dp, GoldAccent)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("✅ PAYMENT RECEIVED", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = WinePrimary)
                    Text("Table ${paidRecord!!.table} • Receipt #${paidRecord!!.id}", fontSize = 13.sp, color = SubtitleText)
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    BillRow("Subtotal", "", "", "₹%.2f".format(paidRecord!!.subtotal))
                    BillRow("GST (5%)", "", "", "₹%.2f".format(paidRecord!!.gst))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    BillRow("Total Paid", "", "", "₹%.2f".format(paidRecord!!.total), bold = true)

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onBackToHome,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WinePrimary)
                        ) {
                            Text("🏠 Back to Home", color = GoldAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Active Unpaid Bill View
            val subtotal = lines.sumOf { (d, qty) -> d.price * qty }
            val gst = subtotal * 0.05
            val grandTotal = subtotal + gst

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "TAX INVOICE",
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold,
                        color = GoldAccent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BillRow("Dish", "Price", "Qty", "Amount", bold = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lines.forEach { (d, qty) ->
                            BillRow(d.name, "₹${d.price}", "$qty", "₹${d.price * qty}")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    BillRow("Subtotal", "", "", "₹$subtotal")
                    BillRow("GST (5%)", "", "", "₹%.2f".format(gst))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    BillRow("Grand Total", "", "", "₹%.2f".format(grandTotal), bold = true)

                    Spacer(modifier = Modifier.height(16.dp))

                    // UPI QR Scanner Container for 6361637010@pthdfc
                    UpiQrScannerCard(
                        upiId = "6361637010@pthdfc",
                        totalAmount = grandTotal
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Row with Mark as Paid and Back to Home Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                paidRecord = vm.pay()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WinePrimary,
                                contentColor = GoldAccent
                            )
                        ) {
                            Text("Verify & Mark Paid", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onBackToHome,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WinePrimary)
                        ) {
                            Text("🏠 Home", fontSize = 14.sp, color = WinePrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpiQrScannerCard(
    upiId: String,
    totalAmount: Double
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GoldLight),
        border = BorderStroke(1.dp, GoldAccent)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("📲", fontSize = 18.sp)
                Text(
                    text = "Scan & Pay via UPI",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = WinePrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Realistic UPI QR Code Visual Canvas Box
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(2.dp, WinePrimary, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tileSize = size.width / 7f
                    // Draw outer corner targets
                    // Top-Left corner finder pattern
                    drawRect(Color.Black, topLeft = Offset(0f, 0f), size = Size(tileSize * 2.2f, tileSize * 2.2f))
                    drawRect(Color.White, topLeft = Offset(tileSize * 0.4f, tileSize * 0.4f), size = Size(tileSize * 1.4f, tileSize * 1.4f))
                    drawRect(Color.Black, topLeft = Offset(tileSize * 0.7f, tileSize * 0.7f), size = Size(tileSize * 0.8f, tileSize * 0.8f))

                    // Top-Right corner finder pattern
                    drawRect(Color.Black, topLeft = Offset(size.width - tileSize * 2.2f, 0f), size = Size(tileSize * 2.2f, tileSize * 2.2f))
                    drawRect(Color.White, topLeft = Offset(size.width - tileSize * 1.8f, tileSize * 0.4f), size = Size(tileSize * 1.4f, tileSize * 1.4f))
                    drawRect(Color.Black, topLeft = Offset(size.width - tileSize * 1.5f, tileSize * 0.7f), size = Size(tileSize * 0.8f, tileSize * 0.8f))

                    // Bottom-Left corner finder pattern
                    drawRect(Color.Black, topLeft = Offset(0f, size.height - tileSize * 2.2f), size = Size(tileSize * 2.2f, tileSize * 2.2f))
                    drawRect(Color.White, topLeft = Offset(tileSize * 0.4f, size.height - tileSize * 1.8f), size = Size(tileSize * 1.4f, tileSize * 1.4f))
                    drawRect(Color.Black, topLeft = Offset(tileSize * 0.7f, size.height - tileSize * 1.5f), size = Size(tileSize * 0.8f, tileSize * 0.8f))

                    // Random QR data blocks simulation
                    val grid = listOf(
                        listOf(0,0,0,1,0,0,0),
                        listOf(0,1,0,0,1,1,0),
                        listOf(0,0,1,0,0,0,1),
                        listOf(1,0,0,1,0,1,0),
                        listOf(0,1,1,0,1,0,0),
                        listOf(0,0,0,1,0,0,0)
                    )
                    grid.forEachIndexed { r, row ->
                        row.forEachIndexed { c, valBit ->
                            if (valBit == 1) {
                                drawRect(
                                    Color.Black,
                                    topLeft = Offset(c * tileSize, r * tileSize),
                                    size = Size(tileSize * 0.9f, tileSize * 0.9f)
                                )
                            }
                        }
                    }
                }

                // Center Prada Logo Emblem inside QR Code
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(WinePrimary)
                        .border(1.dp, GoldAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("P", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Display VPA ID
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = WineLightContainer,
                border = BorderStroke(1.dp, WinePrimary.copy(alpha = 0.3f))
            ) {
                Text(
                    text = "UPI VPA: $upiId",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WinePrimary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Payable Amount: ₹%.2f".format(totalAmount),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
            Text(
                text = "Accepting Google Pay • PhonePe • Paytm • BHIM UPI",
                fontSize = 10.sp,
                color = SubtitleText
            )
        }
    }
}

@Composable
fun AiChatBotDialog(
    vm: PradaViewModel,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🤖", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Prada AI Assistant", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WinePrimary)
                        Text("Dining Concierge & Menu Expert", fontSize = 10.sp, color = SubtitleText)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Quick Suggestion Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val prompts = listOf(
                        "Recommend starters",
                        "What is spicy?",
                        "Best main course?",
                        "How to pay via UPI?"
                    )
                    prompts.forEach { p ->
                        Surface(
                            onClick = { vm.sendChatMessage(p) },
                            shape = RoundedCornerShape(12.dp),
                            color = WineLightContainer,
                            border = BorderStroke(1.dp, WinePrimary.copy(alpha = 0.2f))
                        ) {
                            Text(
                                text = p,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = WinePrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Chat Messages History
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vm.chatMessages) { chat ->
                        val isBot = chat.sender == "bot"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isBot) Arrangement.Start else Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    topEnd = 12.dp,
                                    bottomStart = if (isBot) 2.dp else 12.dp,
                                    bottomEnd = if (isBot) 12.dp else 2.dp
                                ),
                                color = if (isBot) Color.White else WinePrimary,
                                border = BorderStroke(1.dp, if (isBot) CardBorderColor else WinePrimary),
                                shadowElevation = 1.dp
                            ) {
                                Text(
                                    text = chat.message,
                                    modifier = Modifier.padding(10.dp),
                                    fontSize = 12.sp,
                                    color = if (isBot) DarkText else GoldAccent,
                                    fontWeight = if (isBot) FontWeight.Normal else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Message Input Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask Prada AI...", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WinePrimary,
                            focusedLabelColor = WinePrimary
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                vm.sendChatMessage(inputText)
                                inputText = ""
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(WinePrimary)
                    ) {
                        Text("➔", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close Chat", color = WinePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun AccountDialog(
    vm: PradaViewModel,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var dishName by remember { mutableStateOf("") }
    var dishPrice by remember { mutableStateOf("") }
    var dishCategory by remember { mutableStateOf("Starters") }
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Account & Revenue Portal",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = WinePrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Current Role Status
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WineLightContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Access Role:", fontSize = 13.sp, color = SubtitleText)
                        Text(
                            text = vm.role,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = WinePrimary
                        )
                    }
                }

                // Daily Revenue Calculation Card
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = GoldLight),
                    border = BorderStroke(1.dp, GoldAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "📊 DAILY REVENUE REPORT",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = WinePrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Paid Orders:", fontSize = 12.sp)
                            Text("${vm.totalOrdersPaid()}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Food Subtotal:", fontSize = 12.sp)
                            Text("₹%.2f".format(vm.totalDailySubtotal()), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("GST Collected (5%):", fontSize = 12.sp)
                            Text("₹%.2f".format(vm.totalDailyGST()), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Daily Revenue:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = WinePrimary)
                            Text("₹%.2f".format(vm.totalDailyRevenue()), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = WinePrimary)
                        }
                    }
                }

                if (vm.role == "Guest") {
                    Text("Staff / Manager Login", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Enter PIN (Manager: 1111, Staff: 2222)", fontSize = 12.sp, color = SubtitleText)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            when (pin) {
                                "1111" -> {
                                    vm.role = "Manager"
                                    message = "Logged in as Manager"
                                }
                                "2222" -> {
                                    vm.role = "Staff"
                                    message = "Logged in as Staff"
                                }
                                else -> {
                                    message = "Invalid PIN"
                                }
                            }
                            pin = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WinePrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Authenticate", color = GoldAccent)
                    }
                } else {
                    // Logged in actions
                    Text("Manage Menu Items", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    OutlinedTextField(
                        value = dishName,
                        onValueChange = { dishName = it },
                        label = { Text("Dish Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dishPrice,
                        onValueChange = { dishPrice = it.filter(Char::isDigit) },
                        label = { Text("Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Starters", "Main Course", "Desserts", "Drinks").forEach { cat ->
                            FilterChip(
                                selected = dishCategory == cat,
                                onClick = { dishCategory = cat },
                                label = { Text(cat, fontSize = 12.sp) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val amount = dishPrice.toIntOrNull()
                            if (dishName.isBlank() || amount == null) {
                                message = "Enter valid name and price"
                            } else {
                                vm.addDish(dishName.trim(), amount, dishCategory)
                                message = "Added '${dishName.trim()}' to $dishCategory"
                                dishName = ""
                                dishPrice = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WinePrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Dish to Menu", color = GoldAccent)
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            vm.role = "Guest"
                            message = "Logged out"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Switch to Guest / Logout", color = WinePrimary)
                    }
                }

                if (message.isNotEmpty()) {
                    Text(
                        text = message,
                        fontSize = 12.sp,
                        color = WinePrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = WinePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}
