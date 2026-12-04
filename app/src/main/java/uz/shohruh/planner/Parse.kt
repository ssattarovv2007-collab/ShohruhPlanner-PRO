package uz.shohruh.planner

data class Cat(val name: String, val icon: String, val kw: List<String>)
data class Prod(val name: String, val kw: List<String>)
data class Parsed(val amount: Long, val category: String, val product: String)

val CATEGORIES = listOf(
    Cat("Transport", "🚌", listOf("avtobus", "taksi", "benzin", "metro", "marshrutka", "transport", "yo'l")),
    Cat("Oziq-ovqat", "🛒", listOf("oziq", "ovqat", "mahsulot", "non", "gosht", "go'sht", "sut", "tuxum", "sabzavot", "meva", "bozor", "market")),
    Cat("Uy", "🏠", listOf("ijara", "kommunal", "gaz", "svet", "elektr", "uy")),
    Cat("Kiyim", "👕", listOf("kiyim", "poyabzal", "ko'ylak")),
    Cat("Salomatlik", "💊", listOf("dori", "shifokor", "apteka", "kasalxona")),
    Cat("Ko'ngilochar", "🎮", listOf("kino", "kafe", "o'yin")),
    Cat("Boshqa", "📦", emptyList())
)

val PRODUCTS = listOf(
    Prod("Non", listOf("non")),
    Prod("Go'sht", listOf("gosht", "go'sht")),
    Prod("Sut", listOf("sut")),
    Prod("Tuxum", listOf("tuxum")),
    Prod("Sabzavot", listOf("sabzavot", "kartoshka", "piyoz", "pomidor")),
    Prod("Meva", listOf("meva", "olma", "banan", "uzum")),
    Prod("Boshqa", emptyList())
)

// "avtobus 2000" -> 2000, Transport; "oziq-ovqat non 30000" -> 30000, Oziq-ovqat / Non
fun parseExpense(text: String): Parsed {
    val t = text.lowercase()
    val digits = Regex("\\d+").find(t.replace(" ", ""))?.value
    val amount = digits?.toLongOrNull() ?: 0L
    val cat = CATEGORIES.firstOrNull { c -> c.kw.any { t.contains(it) } } ?: CATEGORIES.last()
    val prod = if (cat.name == "Oziq-ovqat") {
        PRODUCTS.firstOrNull { p -> p.kw.any { t.contains(it) } }?.name ?: "Boshqa"
    } else ""
    return Parsed(amount, cat.name, prod)
}
