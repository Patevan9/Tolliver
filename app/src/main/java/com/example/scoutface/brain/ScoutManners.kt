package com.example.scoutface.brain

/** What is polite to mention, and how to say it. */
object ScoutManners {
    /**
     * Things people wear, carry on them or rely on. He never brings these up: "I see Ann and
     * glasses" is a remark about Ann. Left out even with no face in view, because somebody who
     * looks away for a moment is still there.
     */
    private val PERSONAL = setOf(
        "glasses", "sunglasses", "cane", "walker", "wheelchair", "crutches", "bandage", "medicine", "scale",
        "shirt", "tshirt", "t-shirt", "blouse", "sweater", "hoodie", "jacket", "coat", "vest", "dress", "skirt",
        "jeans", "pants", "shorts", "leggings", "socks", "underwear", "bra", "pajamas", "robe",
        "shoe", "shoes", "sneakers", "boot", "boots", "sandals", "slippers", "cleat",
        "hat", "cap", "scarf", "glove", "gloves", "belt", "tie", "helmet",
        "watch", "bracelet", "necklace", "ring", "earring", "brooch", "locket", "pendant", "lanyard", "nail",
        "lipstick", "mascara", "eyeliner", "foundation", "powder", "blush", "concealer", "diaper"
    )

    /** Said without "a" or "an". */
    private val NO_ARTICLE = setOf(
        "laundry", "food", "water", "juice", "coffee", "tea", "milk", "soda", "cola", "lemonade", "beer", "wine",
        "bread", "rice", "pasta", "bacon", "ham", "beef", "cheese", "butter", "yogurt", "fruit", "candy", "chocolate",
        "corn", "broccoli", "lettuce", "chicken", "turkey", "steak", "shrimp", "fish", "paper", "toilet paper", "soap",
        "shampoo", "conditioner", "toothpaste", "mouthwash", "floss", "deodorant", "perfume", "cologne", "detergent",
        "paint", "wrapping paper", "keys", "scissors", "headphones", "earbuds", "binoculars", "blocks", "wipes",
        "staples", "skis", "clippers", "tongs"
    )

    fun mayMention(label: String): Boolean = label.lowercase().trim() !in PERSONAL

    fun withArticle(label: String): String {
        val clean = label.lowercase().trim()
        return when {
            clean.isEmpty() -> "something"
            clean in NO_ARTICLE -> clean
            clean.first() in "aeiou" -> "an $clean"
            else -> "a $clean"
        }
    }
}
