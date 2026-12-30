package com.example.scoutface.brain

/**
 * Says who he sees, and says so plainly when he is not sure. Names given here must already be
 * confirmed (ScoutWhoIsHere, ScoutGreetingIdentity); an unconfirmed name is passed as null.
 */
object ScoutWhoLine {
    fun forFaces(count: Int, first: String?, second: String? = null): String {
        val names = listOfNotNull(first, second).map { it.trim() }.filter { it.isNotEmpty() }
        return when {
            count >= 3 -> "I see several people."
            count == 2 && names.size == 2 -> "I see ${names[0]} and ${names[1]}."
            count == 2 && names.size == 1 -> "I see ${names[0]} and someone else, but I'm not sure who."
            count == 2 -> "I see two people, but I'm not sure who they are."
            names.isNotEmpty() -> "I see ${names[0]}."
            else -> "I see someone, but I'm not sure who it is."
        }
    }
}
