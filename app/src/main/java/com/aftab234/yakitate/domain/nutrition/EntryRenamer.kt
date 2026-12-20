package com.aftab234.yakitate.domain.nutrition

/** Names for renaming foods, recipes and diary entries, and how a rename carries into logged entries. */
object EntryRenamer {
    /** The name as typed, with extra spaces removed; empty if there is nothing left. */
    fun clean(input: String): String = input.trim().replace(Regex("\\s+"), " ")

    /** How a pantry food is named in the diary: "Name (Brand)", or just the name with no brand. */
    fun loggedFoodName(name: String, brand: String): String =
        if (brand.isNotBlank()) "$name ($brand)" else name

    /**
     * A recipe entry is logged as "Recipe (1.5 srv)". The entry's name once [oldRecipe] is renamed
     * to [newRecipe], keeping the servings part, or null if the entry isn't from that recipe.
     */
    fun renamedRecipeLog(logName: String, oldRecipe: String, newRecipe: String): String? {
        if (!logName.startsWith("$oldRecipe (") || !logName.endsWith(" srv)")) return null
        val servings = logName.substring(oldRecipe.length + 2, logName.length - " srv)".length)
        if (servings.isEmpty() || !servings.all { it.isDigit() || it == '.' || it == ',' }) return null
        return newRecipe + logName.substring(oldRecipe.length)
    }
}
