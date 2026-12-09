package app.masroof.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Icons a category or goal can use, by name. */
object CategoryIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "cart" to Icons.Outlined.ShoppingCart, "food" to Icons.Outlined.Restaurant, "coffee" to Icons.Outlined.LocalCafe,
        "car" to Icons.Outlined.DirectionsCar, "fuel" to Icons.Outlined.LocalGasStation, "bag" to Icons.Outlined.ShoppingBag,
        "bill" to Icons.Outlined.Receipt, "phone" to Icons.Outlined.PhoneAndroid, "health" to Icons.Outlined.LocalHospital,
        "family" to Icons.Outlined.FamilyRestroom, "kid" to Icons.Outlined.ChildCare, "home" to Icons.Outlined.Home,
        "gift" to Icons.Outlined.CardGiftcard, "school" to Icons.Outlined.School, "plane" to Icons.Outlined.Flight,
        "sport" to Icons.Outlined.FitnessCenter, "pet" to Icons.Outlined.Pets, "shield" to Icons.Outlined.Shield,
        "savings" to Icons.Outlined.Savings, "other" to Icons.Outlined.Category,
    )
    fun of(name: String?): ImageVector = all.firstOrNull { it.first == name }?.second ?: Icons.Outlined.Category
}

/** Coloured rounded tile with an icon, used for categories and goals. */
@Composable
fun IconTile(icon: String?, color: Color, size: Int = 40) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) { Icon(CategoryIcons.of(icon), contentDescription = null, tint = color, modifier = Modifier.size((size / 2).dp)) }
}

/** Colours a user can give a category. */
val CategoryColors = listOf(
    0xFF1F7A47, 0xFFC2560C, 0xFF1D5FBF, 0xFF6B3FD1, 0xFF101312, 0xFFB4234A, 0xFF8A6A00, 0xFF0E7C86, 0xFF26357A, 0xFF5B625E,
)
