package app.masroof.data

/** Categories and merchant keywords the app starts with. Users can change all of them. */
object DefaultData {
    data class Seed(val key: String, val name: String, val nameAr: String, val color: Long, val keywords: List<String>, val icon: String)

    val categories = listOf(
        Seed("groceries", "Groceries", "بقالة", 0xFF1F7A47,
            listOf("CARREFOUR", "LULU", "MONOPRIX", "AL MEERA", "MEERA", "SPAR", "FAMILY FOOD", "GRAND MART", "SAFARI", "RAWABI", "QUALITY"), "cart"),
        Seed("food", "Food & dining", "مطاعم", 0xFFC2560C,
            listOf("TALABAT", "SNOONU", "DELIVEROO", "KEETA", "RAFEEQ", "STARBUCKS", "COSTA", "TIM HORTONS", "MCDONALD", "KFC", "BURGER", "PIZZA", "KARAK", "CAFE", "COFFEE", "RESTAURANT", "SHAWARMA"), "food"),
        Seed("transport", "Transport", "مواصلات", 0xFF1D5FBF,
            listOf("WOQOD", "UBER", "KARWA", "CAREEM", "METRO", "PETROL", "PARKING", "MOWASALAT"), "car"),
        Seed("shopping", "Shopping", "تسوق", 0xFF6B3FD1,
            listOf("AMAZON", "NOON", "IKEA", "H&M", "ZARA", "CENTREPOINT", "MAX ", "SPLASH", "VIRGIN", "JARIR", "APPLE", "SHEIN", "ALIEXPRESS"), "bag"),
        Seed("bills", "Bills", "فواتير", 0xFF101312,
            listOf("OOREDOO", "VODAFONE", "KAHRAMAA", "NETFLIX", "SPOTIFY", "ICLOUD", "GOOGLE", "OSN", "SHAHID", "YOUTUBE"), "bill"),
        Seed("health", "Health", "صحة", 0xFFB4234A,
            listOf("PHARMACY", "WELLCARE", "HOSPITAL", "CLINIC", "MEDICAL", "DENTAL", "ASTER"), "health"),
        Seed("family", "Family", "عائلة", 0xFF8A6A00, emptyList(), "family"),
        Seed("other", "Other", "أخرى", 0xFF5B625E, emptyList(), "other"),
    )
}
