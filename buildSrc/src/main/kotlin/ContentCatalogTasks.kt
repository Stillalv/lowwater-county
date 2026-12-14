import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Strict RFC-8259 JSON parser with zero external runtime dependencies.
 * Rejects duplicate keys inside JSON objects, trailing garbage, and malformed numbers/strings
 * with exact file name, line, and column diagnostics.
 */
internal object StrictJsonParser {

    fun parseObject(file: File): Map<String, Any?> {
        val root = Parser(file.name, file.readText(Charsets.UTF_8)).parseRoot()
        if (root !is Map<*, *>) {
            throw GradleException("[${file.name}] Root JSON value must be an object.")
        }
        @Suppress("UNCHECKED_CAST")
        return root as Map<String, Any?>
    }

    private class Parser(private val fileName: String, private val src: String) {
        private var pos = 0
        private var line = 1
        private var col = 1

        fun parseRoot(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos < src.length) {
                fail("Unexpected trailing character '${src[pos]}'")
            }
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) fail("Unexpected end of JSON input")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> fail("Unexpected character '$ch'")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            skipWhitespace()
            val map = LinkedHashMap<String, Any?>()
            if (peek() == '}') {
                advance()
                return map
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("Expected quoted object key")
                val keyLine = line
                val keyCol = col
                val key = parseString()
                if (map.containsKey(key)) {
                    throw GradleException("[$fileName:$keyLine:$keyCol] Duplicate JSON key '$key'")
                }
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> {
                        advance()
                        continue
                    }
                    '}' -> {
                        advance()
                        return map
                    }
                    else -> fail("Expected ',' or '}' in JSON object")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            skipWhitespace()
            val list = ArrayList<Any?>()
            if (peek() == ']') {
                advance()
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> {
                        advance()
                        continue
                    }
                    ']' -> {
                        advance()
                        return list
                    }
                    else -> fail("Expected ',' or ']' in JSON array")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = advance()
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (pos >= src.length) fail("Unterminated escape sequence")
                        when (val esc = advance()) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) fail("Incomplete unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: fail("Invalid unicode escape '\\u$hex'")
                                repeat(4) { advance() }
                                sb.append(code.toChar())
                            }
                            else -> fail("Invalid escape character '\\$esc'")
                        }
                    }
                    ch.code < 0x20 -> fail("Unescaped control character in string")
                    else -> sb.append(ch)
                }
            }
            fail("Unterminated string literal")
        }

        private fun parseLiteral(expected: String, value: Any?): Any? {
            if (!src.startsWith(expected, pos)) fail("Expected '$expected'")
            repeat(expected.length) { advance() }
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') advance()
            if (pos >= src.length) fail("Invalid number")
            if (peek() == '0') {
                advance()
            } else if (peek() in '1'..'9') {
                while (pos < src.length && peek() in '0'..'9') advance()
            } else {
                fail("Invalid number format")
            }
            var isFloat = false
            if (pos < src.length && peek() == '.') {
                isFloat = true
                advance()
                if (pos >= src.length || peek() !in '0'..'9') fail("Invalid fractional number")
                while (pos < src.length && peek() in '0'..'9') advance()
            }
            if (pos < src.length && (peek() == 'e' || peek() == 'E')) {
                isFloat = true
                advance()
                if (pos < src.length && (peek() == '+' || peek() == '-')) advance()
                if (pos >= src.length || peek() !in '0'..'9') fail("Invalid exponent in number")
                while (pos < src.length && peek() in '0'..'9') advance()
            }
            val raw = src.substring(start, pos)
            return if (isFloat) {
                raw.toDoubleOrNull() ?: fail("Invalid decimal number '$raw'")
            } else {
                raw.toLongOrNull() ?: fail("Invalid integer number '$raw'")
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos] in charArrayOf(' ', '\t', '\r', '\n')) {
                advance()
            }
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                fail("Expected '$expected'")
            }
            advance()
        }

        private fun advance(): Char {
            val ch = src[pos++]
            if (ch == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            return ch
        }

        private fun fail(reason: String): Nothing {
            throw GradleException("[$fileName:$line:$col] $reason")
        }
    }
}

internal data class ValidatedCatalog(
    val formatVersion: Int,
    val contentVersion: String,
    val itemAliases: Map<String, String>,
    val items: List<ParsedItem>,
    val cookRecipes: List<ParsedCookRecipe>,
    val smeltRecipes: List<ParsedSmeltRecipe>,
    val workbenchGearRecipes: List<ParsedWorkbenchGearRecipe>,
    val craftToolRecipes: List<ParsedCraftToolRecipe>,
    val lootTables: List<ParsedLootTable>
)

internal data class ParsedItem(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val displayName: String,
    val category: String,
    val rarity: String,
    val weightHalfLb: Int,
    val maxStack: Int,
    val sellPrice: Int?,
    val buyPrice: Int?,
    val iconAsset: String,
    val description: String,
    val usageHint: String,
    val sourceHint: String,
    val hungerRestore: Int,
    val waterRestore: Int,
    val staminaRestore: Int,
    val healthRestore: Int,
    val wellFedMinutes: Int,
    val hydratedMinutes: Int,
    val curesBruised: Boolean,
    val curesSoaked: Boolean,
    val returnsEmptyBottle: Boolean,
    val isEquipTool: Boolean,
    val equipSlot: String?,
    val backpackBaseSlots: Int,
    val backpackBaseWeightHalfLb: Int,
    val rideSlotsBonus: Int,
    val rideWeightHalfLbBonus: Int,
    val blueprintForToolId: String?
)

internal data class ParsedIngredient(val itemId: String, val qty: Int)

internal data class ParsedCookRecipe(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val outputQty: Int,
    val ingredients: List<ParsedIngredient>,
    val minutes: Int,
    val requiresStove: Boolean,
    val requiredFacilityLevel: Int
)

internal data class ParsedSmeltRecipe(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val outputQty: Int,
    val ingredients: List<ParsedIngredient>,
    val minutes: Int,
    val requiredFacilityLevel: Int
)

internal data class ParsedWorkbenchGearRecipe(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val ingredients: List<ParsedIngredient>,
    val cashCost: Int,
    val minutes: Int,
    val requiredFacilityLevel: Int
)

internal data class ParsedCraftToolRecipe(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val blueprintItemId: String,
    val ingredients: List<ParsedIngredient>,
    val cashCost: Int,
    val minutes: Int
)

internal data class ParsedLootEntry(
    val id: String,
    val weight: Int,
    val items: List<ParsedIngredient>,
    val cash: Int,
    val spotScore: Int,
    val clueKey: String,
    val clueEn: String,
    val clueId: String
)

internal data class ParsedLootTable(
    val id: String,
    val description: String,
    val entries: List<ParsedLootEntry>
)

internal object ContentCatalogValidator {
    private val VALID_CATEGORIES = setOf("MATERIAL", "QUEST", "SUPPLY", "PRODUCE", "GEAR")
    private val VALID_RARITIES = setOf("COMMON", "UNCOMMON", "RARE", "EPIC")
    private val VALID_EQUIP_SLOTS = setOf("RIDE", "BACKPACK", "HAND", "BODY")
    private val VALID_RECIPE_TYPES = setOf("COOK", "SMELT", "WORKBENCH_GEAR", "CRAFT_TOOL")

    private val MANIFEST_KEYS = setOf("formatVersion", "contentVersion", "baselineCommit", "files", "aliases")
    private val ITEM_KEYS = setOf(
        "id", "enumName", "rngOrdinal", "displayName", "category", "rarity",
        "weightHalfLb", "maxStack", "sellPrice", "buyPrice", "iconAsset",
        "description", "usageHint", "sourceHint", "hungerRestore", "waterRestore",
        "staminaRestore", "healthRestore", "wellFedMinutes", "hydratedMinutes",
        "curesBruised", "curesSoaked", "returnsEmptyBottle", "isEquipTool",
        "equipSlot", "backpackBaseSlots", "backpackBaseWeightHalfLb",
        "rideSlotsBonus", "rideWeightHalfLbBonus", "blueprintForTool"
    )
    private val COOK_KEYS = setOf(
        "id", "enumName", "type", "rngOrdinal", "outputItem", "outputQty",
        "ingredients", "minutes", "requiresStove", "requiredFacilityLevel"
    )
    private val SMELT_KEYS = setOf(
        "id", "enumName", "type", "rngOrdinal", "outputItem", "outputQty",
        "ingredients", "minutes", "requiredFacilityLevel"
    )
    private val WORKBENCH_GEAR_KEYS = setOf(
        "id", "enumName", "type", "rngOrdinal", "outputItem", "outputQty",
        "ingredients", "cashCost", "minutes", "requiredFacilityLevel"
    )
    private val CRAFT_TOOL_KEYS = setOf(
        "id", "enumName", "type", "rngOrdinal", "outputItem", "outputQty",
        "blueprintItem", "ingredients", "cashCost", "minutes", "requiredFacilityLevel"
    )
    private val LOOT_TABLE_KEYS = setOf("id", "description", "entries")
    private val LOOT_ENTRY_KEYS = setOf("id", "weight", "items", "cash", "spotScore", "clueKey", "clueEn", "clueId")
    private val INGREDIENT_KEYS = setOf("itemId", "qty")

    fun validate(contentDir: File, assetsDir: File): ValidatedCatalog {
        val manifestFile = File(contentDir, "manifest.json")
        if (!manifestFile.isFile) {
            throw GradleException("[manifest.json] Missing required content manifest.")
        }
        val manifest = StrictJsonParser.parseObject(manifestFile)
        checkAllowedKeys("manifest.json", "manifest", manifest, MANIFEST_KEYS)
        val formatVersion = reqInt("manifest.json", "manifest", manifest, "formatVersion")
        if (formatVersion != 1) {
            err("manifest.json", "manifest", "formatVersion", "Unsupported formatVersion $formatVersion (expected 1)")
        }
        val contentVersion = reqNonBlankString("manifest.json", "manifest", manifest, "contentVersion")
        val filesObj = reqObject("manifest.json", "manifest", manifest, "files")
        checkAllowedKeys("manifest.json", "manifest.files", filesObj, setOf("items", "recipes", "lootTables"))
        val itemsFileName = reqNonBlankString("manifest.json", "manifest.files", filesObj, "items")
        val recipesFileName = reqNonBlankString("manifest.json", "manifest.files", filesObj, "recipes")
        val lootFileName = reqNonBlankString("manifest.json", "manifest.files", filesObj, "lootTables")

        val aliasesObj = reqObject("manifest.json", "manifest", manifest, "aliases")
        checkAllowedKeys("manifest.json", "manifest.aliases", aliasesObj, setOf("items"))
        val itemAliasesObj = reqObject("manifest.json", "manifest.aliases", aliasesObj, "items")
        val itemAliases = LinkedHashMap<String, String>()
        for ((aliasId, targetRaw) in itemAliasesObj) {
            if (aliasId.isBlank()) err("manifest.json", "aliases.items", aliasId, "Alias ID must not be blank")
            if (targetRaw !is String || targetRaw.isBlank()) {
                err("manifest.json", "aliases.items", aliasId, "Alias target must be a non-blank string")
            }
            itemAliases[aliasId] = targetRaw
        }

        // 1. Validate items.json
        val itemsFile = File(contentDir, itemsFileName)
        if (!itemsFile.isFile) err(itemsFileName, "root", "file", "Referenced items file does not exist")
        val itemsRoot = StrictJsonParser.parseObject(itemsFile)
        checkAllowedKeys(itemsFileName, "root", itemsRoot, setOf("formatVersion", "items"))
        val itemsFmt = reqInt(itemsFileName, "root", itemsRoot, "formatVersion")
        if (itemsFmt != formatVersion) {
            err(itemsFileName, "root", "formatVersion", "Expected formatVersion $formatVersion, got $itemsFmt")
        }
        val rawItems = reqList(itemsFileName, "root", itemsRoot, "items")
        if (rawItems.isEmpty()) err(itemsFileName, "root", "items", "Items list must not be empty")

        val items = ArrayList<ParsedItem>(rawItems.size)
        val seenItemIds = HashSet<String>()
        val seenItemEnums = HashSet<String>()
        val seenItemOrds = HashSet<Int>()

        for ((idx, entryRaw) in rawItems.withIndex()) {
            val ctx = "items[$idx]"
            val obj = asObject(itemsFileName, ctx, "item", entryRaw)
            checkAllowedKeys(itemsFileName, ctx, obj, ITEM_KEYS)

            val id = reqNonBlankString(itemsFileName, ctx, obj, "id")
            if (!seenItemIds.add(id)) err(itemsFileName, id, "id", "Duplicate item ID '$id'")
            val enumName = reqNonBlankString(itemsFileName, id, obj, "enumName")
            if (!seenItemEnums.add(enumName)) err(itemsFileName, id, "enumName", "Duplicate enumName '$enumName'")
            val rngOrdinal = reqNonNegativeInt(itemsFileName, id, obj, "rngOrdinal")
            if (!seenItemOrds.add(rngOrdinal)) err(itemsFileName, id, "rngOrdinal", "Duplicate rngOrdinal $rngOrdinal")

            val displayName = reqNonBlankString(itemsFileName, id, obj, "displayName")
            val category = reqNonBlankString(itemsFileName, id, obj, "category")
            if (category !in VALID_CATEGORIES) {
                err(itemsFileName, id, "category", "Invalid ItemCategory '$category' (allowed: $VALID_CATEGORIES)")
            }
            val rarity = reqNonBlankString(itemsFileName, id, obj, "rarity")
            if (rarity !in VALID_RARITIES) {
                err(itemsFileName, id, "rarity", "Invalid ItemRarity '$rarity' (allowed: $VALID_RARITIES)")
            }
            val weightHalfLb = reqNonNegativeInt(itemsFileName, id, obj, "weightHalfLb")
            val maxStack = reqInt(itemsFileName, id, obj, "maxStack")
            if (maxStack < 1) err(itemsFileName, id, "maxStack", "maxStack must be >= 1, got $maxStack")

            val sellPrice = optNullableNonNegativeInt(itemsFileName, id, obj, "sellPrice")
            val buyPrice = optNullableNonNegativeInt(itemsFileName, id, obj, "buyPrice")
            val iconAsset = reqNonBlankString(itemsFileName, id, obj, "iconAsset")
            val assetFile = File(assetsDir, iconAsset)
            if (!assetFile.isFile) {
                err(itemsFileName, id, "iconAsset", "Missing asset file 'app/src/main/assets/$iconAsset'")
            }

            val description = reqNonBlankString(itemsFileName, id, obj, "description")
            val usageHint = reqNonBlankString(itemsFileName, id, obj, "usageHint")
            val sourceHint = reqNonBlankString(itemsFileName, id, obj, "sourceHint")

            val hungerRestore = reqNonNegativeInt(itemsFileName, id, obj, "hungerRestore")
            val waterRestore = reqNonNegativeInt(itemsFileName, id, obj, "waterRestore")
            val staminaRestore = reqNonNegativeInt(itemsFileName, id, obj, "staminaRestore")
            val healthRestore = reqNonNegativeInt(itemsFileName, id, obj, "healthRestore")
            val wellFedMinutes = reqNonNegativeInt(itemsFileName, id, obj, "wellFedMinutes")
            val hydratedMinutes = reqNonNegativeInt(itemsFileName, id, obj, "hydratedMinutes")
            val curesBruised = reqBoolean(itemsFileName, id, obj, "curesBruised")
            val curesSoaked = reqBoolean(itemsFileName, id, obj, "curesSoaked")
            val returnsEmptyBottle = reqBoolean(itemsFileName, id, obj, "returnsEmptyBottle")
            val isEquipTool = reqBoolean(itemsFileName, id, obj, "isEquipTool")
            val equipSlot = optNullableString(itemsFileName, id, obj, "equipSlot")
            if (equipSlot != null && equipSlot !in VALID_EQUIP_SLOTS) {
                err(itemsFileName, id, "equipSlot", "Invalid EquipSlot '$equipSlot' (allowed: $VALID_EQUIP_SLOTS)")
            }
            if (equipSlot != null && !isEquipTool) {
                err(itemsFileName, id, "equipSlot", "Item with equipSlot '$equipSlot' must have isEquipTool=true")
            }
            val backpackBaseSlots = reqNonNegativeInt(itemsFileName, id, obj, "backpackBaseSlots")
            val backpackBaseWeightHalfLb = reqNonNegativeInt(itemsFileName, id, obj, "backpackBaseWeightHalfLb")
            val rideSlotsBonus = reqNonNegativeInt(itemsFileName, id, obj, "rideSlotsBonus")
            val rideWeightHalfLbBonus = reqNonNegativeInt(itemsFileName, id, obj, "rideWeightHalfLbBonus")
            val blueprintForToolId = optNullableString(itemsFileName, id, obj, "blueprintForTool")

            items.add(
                ParsedItem(
                    id = id,
                    enumName = enumName,
                    rngOrdinal = rngOrdinal,
                    displayName = displayName,
                    category = category,
                    rarity = rarity,
                    weightHalfLb = weightHalfLb,
                    maxStack = maxStack,
                    sellPrice = sellPrice,
                    buyPrice = buyPrice,
                    iconAsset = iconAsset,
                    description = description,
                    usageHint = usageHint,
                    sourceHint = sourceHint,
                    hungerRestore = hungerRestore,
                    waterRestore = waterRestore,
                    staminaRestore = staminaRestore,
                    healthRestore = healthRestore,
                    wellFedMinutes = wellFedMinutes,
                    hydratedMinutes = hydratedMinutes,
                    curesBruised = curesBruised,
                    curesSoaked = curesSoaked,
                    returnsEmptyBottle = returnsEmptyBottle,
                    isEquipTool = isEquipTool,
                    equipSlot = equipSlot,
                    backpackBaseSlots = backpackBaseSlots,
                    backpackBaseWeightHalfLb = backpackBaseWeightHalfLb,
                    rideSlotsBonus = rideSlotsBonus,
                    rideWeightHalfLbBonus = rideWeightHalfLbBonus,
                    blueprintForToolId = blueprintForToolId
                )
            )
        }

        val itemsById = items.associateBy { it.id }

        // Validate item aliases: no conflict with active IDs, target exists, no chains/cycles
        for ((aliasId, targetId) in itemAliases) {
            if (aliasId in itemsById) {
                err("manifest.json", "aliases.items", aliasId, "Alias conflicts with active item ID '$aliasId'")
            }
            if (targetId !in itemsById) {
                err("manifest.json", "aliases.items", aliasId, "Alias target '$targetId' does not exist in items.json")
            }
            if (targetId in itemAliases) {
                err("manifest.json", "aliases.items", aliasId, "Chained/cyclic alias '$aliasId -> $targetId' is forbidden")
            }
        }

        // Validate bidirectional blueprint <-> tool consistency
        val blueprintByTool = HashMap<String, String>()
        for (it in items) {
            val targetId = it.blueprintForToolId ?: continue
            if (targetId == it.id) {
                err(itemsFileName, it.id, "blueprintForTool", "Blueprint cannot reference itself")
            }
            val target = itemsById[targetId]
                ?: err(itemsFileName, it.id, "blueprintForTool", "Broken item reference '$targetId'")
            if (!target.isEquipTool) {
                err(itemsFileName, it.id, "blueprintForTool", "Target '$targetId' must have isEquipTool=true")
            }
            val prevBp = blueprintByTool.put(targetId, it.id)
            if (prevBp != null) {
                err(itemsFileName, it.id, "blueprintForTool", "Tool '$targetId' is already targeted by blueprint '$prevBp'")
            }
        }

        // 2. Validate recipes.json
        val recipesFile = File(contentDir, recipesFileName)
        if (!recipesFile.isFile) err(recipesFileName, "root", "file", "Referenced recipes file does not exist")
        val recipesRoot = StrictJsonParser.parseObject(recipesFile)
        checkAllowedKeys(recipesFileName, "root", recipesRoot, setOf("formatVersion", "recipes"))
        val recFmt = reqInt(recipesFileName, "root", recipesRoot, "formatVersion")
        if (recFmt != formatVersion) {
            err(recipesFileName, "root", "formatVersion", "Expected formatVersion $formatVersion, got $recFmt")
        }
        val rawRecipes = reqList(recipesFileName, "root", recipesRoot, "recipes")
        if (rawRecipes.isEmpty()) err(recipesFileName, "root", "recipes", "Recipes list must not be empty")

        val cookRecipes = ArrayList<ParsedCookRecipe>()
        val smeltRecipes = ArrayList<ParsedSmeltRecipe>()
        val wbRecipes = ArrayList<ParsedWorkbenchGearRecipe>()
        val craftToolRecipes = ArrayList<ParsedCraftToolRecipe>()

        val seenRecipeIds = HashSet<String>()
        val seenEnumsByType = HashMap<String, MutableSet<String>>()
        val seenOrdsByType = HashMap<String, MutableSet<Int>>()

        for ((idx, rawRec) in rawRecipes.withIndex()) {
            val ctx = "recipes[$idx]"
            val obj = asObject(recipesFileName, ctx, "recipe", rawRec)
            val id = reqNonBlankString(recipesFileName, ctx, obj, "id")
            if (!seenRecipeIds.add(id)) err(recipesFileName, id, "id", "Duplicate recipe ID '$id'")
            val type = reqNonBlankString(recipesFileName, id, obj, "type")
            if (type !in VALID_RECIPE_TYPES) {
                err(recipesFileName, id, "type", "Invalid recipe type '$type' (allowed: $VALID_RECIPE_TYPES)")
            }
            val allowedKeys = when (type) {
                "COOK" -> COOK_KEYS
                "SMELT" -> SMELT_KEYS
                "WORKBENCH_GEAR" -> WORKBENCH_GEAR_KEYS
                "CRAFT_TOOL" -> CRAFT_TOOL_KEYS
                else -> error("unreachable")
            }
            checkAllowedKeys(recipesFileName, id, obj, allowedKeys)

            val enumName = reqNonBlankString(recipesFileName, id, obj, "enumName")
            if (!seenEnumsByType.getOrPut(type) { HashSet() }.add(enumName)) {
                err(recipesFileName, id, "enumName", "Duplicate enumName '$enumName' in recipe type $type")
            }
            val rngOrdinal = reqNonNegativeInt(recipesFileName, id, obj, "rngOrdinal")
            if (!seenOrdsByType.getOrPut(type) { HashSet() }.add(rngOrdinal)) {
                err(recipesFileName, id, "rngOrdinal", "Duplicate rngOrdinal $rngOrdinal in recipe type $type")
            }

            val outputItemId = reqNonBlankString(recipesFileName, id, obj, "outputItem")
            if (outputItemId !in itemsById) {
                err(recipesFileName, id, "outputItem", "Broken item reference '$outputItemId'")
            }
            val outputQty = reqPositiveInt(recipesFileName, id, obj, "outputQty")
            val ingredients = parseIngredients(recipesFileName, id, "ingredients", obj, itemsById, allowEmpty = false)
            val minutes = reqPositiveInt(recipesFileName, id, obj, "minutes")
            val reqLv = reqPositiveInt(recipesFileName, id, obj, "requiredFacilityLevel")

            when (type) {
                "COOK" -> {
                    val requiresStove = reqBoolean(recipesFileName, id, obj, "requiresStove")
                    cookRecipes.add(
                        ParsedCookRecipe(id, enumName, rngOrdinal, outputItemId, outputQty, ingredients, minutes, requiresStove, reqLv)
                    )
                }
                "SMELT" -> {
                    smeltRecipes.add(
                        ParsedSmeltRecipe(id, enumName, rngOrdinal, outputItemId, outputQty, ingredients, minutes, reqLv)
                    )
                }
                "WORKBENCH_GEAR" -> {
                    if (outputQty != 1) err(recipesFileName, id, "outputQty", "WORKBENCH_GEAR outputQty must be 1, got $outputQty")
                    val cashCost = reqNonNegativeInt(recipesFileName, id, obj, "cashCost")
                    wbRecipes.add(
                        ParsedWorkbenchGearRecipe(id, enumName, rngOrdinal, outputItemId, ingredients, cashCost, minutes, reqLv)
                    )
                }
                "CRAFT_TOOL" -> {
                    if (outputQty != 1) err(recipesFileName, id, "outputQty", "CRAFT_TOOL outputQty must be 1, got $outputQty")
                    val bpItemId = reqNonBlankString(recipesFileName, id, obj, "blueprintItem")
                    val bpItem = itemsById[bpItemId]
                        ?: err(recipesFileName, id, "blueprintItem", "Broken blueprint item reference '$bpItemId'")
                    val toolItem = itemsById.getValue(outputItemId)
                    if (!toolItem.isEquipTool) {
                        err(recipesFileName, id, "outputItem", "CRAFT_TOOL output '$outputItemId' must have isEquipTool=true")
                    }
                    if (bpItem.blueprintForToolId != outputItemId) {
                        err(
                            recipesFileName,
                            id,
                            "blueprintItem",
                            "Blueprint '$bpItemId' targets '${bpItem.blueprintForToolId}', expected '$outputItemId'"
                        )
                    }
                    val cashCost = reqNonNegativeInt(recipesFileName, id, obj, "cashCost")
                    craftToolRecipes.add(
                        ParsedCraftToolRecipe(id, enumName, rngOrdinal, outputItemId, bpItemId, ingredients, cashCost, minutes)
                    )
                }
            }
        }

        // Verify every blueprint item is bound to a CRAFT_TOOL recipe cleanly
        val craftToolsByBp = craftToolRecipes.associateBy { it.blueprintItemId }
        for (it in items) {
            if (it.blueprintForToolId != null && it.id !in craftToolsByBp) {
                err(recipesFileName, it.id, "blueprintItem", "Blueprint item '${it.id}' has no matching CRAFT_TOOL recipe")
            }
        }

        // 3. Validate loot_tables.json
        val lootFile = File(contentDir, lootFileName)
        if (!lootFile.isFile) err(lootFileName, "root", "file", "Referenced loot tables file does not exist")
        val lootRoot = StrictJsonParser.parseObject(lootFile)
        checkAllowedKeys(lootFileName, "root", lootRoot, setOf("formatVersion", "lootTables"))
        val lootFmt = reqInt(lootFileName, "root", lootRoot, "formatVersion")
        if (lootFmt != formatVersion) {
            err(lootFileName, "root", "formatVersion", "Expected formatVersion $formatVersion, got $lootFmt")
        }
        val rawTables = reqList(lootFileName, "root", lootRoot, "lootTables")
        if (rawTables.isEmpty()) err(lootFileName, "root", "lootTables", "Loot tables list must not be empty")

        val lootTables = ArrayList<ParsedLootTable>()
        val seenTableIds = HashSet<String>()
        for ((tIdx, rawTable) in rawTables.withIndex()) {
            val tCtx = "lootTables[$tIdx]"
            val tObj = asObject(lootFileName, tCtx, "lootTable", rawTable)
            checkAllowedKeys(lootFileName, tCtx, tObj, LOOT_TABLE_KEYS)
            val tableId = reqNonBlankString(lootFileName, tCtx, tObj, "id")
            if (!seenTableIds.add(tableId)) err(lootFileName, tableId, "id", "Duplicate loot table ID '$tableId'")
            val desc = reqNonBlankString(lootFileName, tableId, tObj, "description")
            val rawEntries = reqList(lootFileName, tableId, tObj, "entries")
            if (rawEntries.isEmpty()) err(lootFileName, tableId, "entries", "Loot table must contain at least one entry")

            val entries = ArrayList<ParsedLootEntry>()
            val seenEntryIds = HashSet<String>()
            var weightSum = 0
            for ((eIdx, rawEntry) in rawEntries.withIndex()) {
                val eCtx = "$tableId.entries[$eIdx]"
                val eObj = asObject(lootFileName, eCtx, "entry", rawEntry)
                checkAllowedKeys(lootFileName, eCtx, eObj, LOOT_ENTRY_KEYS)
                val entryId = reqNonBlankString(lootFileName, eCtx, eObj, "id")
                if (!seenEntryIds.add(entryId)) err(lootFileName, tableId, "entries.$entryId", "Duplicate loot entry ID '$entryId'")
                val weight = reqPositiveInt(lootFileName, "$tableId/$entryId", eObj, "weight")
                val entryItems = parseIngredients(lootFileName, "$tableId/$entryId", "items", eObj, itemsById, allowEmpty = true)
                val cash = reqNonNegativeInt(lootFileName, "$tableId/$entryId", eObj, "cash")
                if (entryItems.isEmpty() && cash == 0) {
                    err(lootFileName, "$tableId/$entryId", "items/cash", "Loot entry must award at least one item or positive cash")
                }
                val spotScore = reqNonNegativeInt(lootFileName, "$tableId/$entryId", eObj, "spotScore")
                val clueKey = reqNonBlankString(lootFileName, "$tableId/$entryId", eObj, "clueKey")
                val clueEn = reqNonBlankString(lootFileName, "$tableId/$entryId", eObj, "clueEn")
                val clueId = reqNonBlankString(lootFileName, "$tableId/$entryId", eObj, "clueId")
                weightSum += weight
                entries.add(ParsedLootEntry(entryId, weight, entryItems, cash, spotScore, clueKey, clueEn, clueId))
            }
            if (tableId == "rail_yard_ordinary_spot" && weightSum != 100) {
                err(lootFileName, tableId, "entries.weight", "Total weight for '$tableId' must equal 100, got $weightSum")
            }
            lootTables.add(ParsedLootTable(tableId, desc, entries))
        }
        if (lootTables.none { it.id == "rail_yard_ordinary_spot" }) {
            err(lootFileName, "root", "lootTables", "Required loot table 'rail_yard_ordinary_spot' is missing")
        }

        return ValidatedCatalog(
            formatVersion = formatVersion,
            contentVersion = contentVersion,
            itemAliases = itemAliases,
            items = items,
            cookRecipes = cookRecipes,
            smeltRecipes = smeltRecipes,
            workbenchGearRecipes = wbRecipes,
            craftToolRecipes = craftToolRecipes,
            lootTables = lootTables
        )
    }

    private fun parseIngredients(
        file: String,
        id: String,
        field: String,
        parent: Map<String, Any?>,
        itemsById: Map<String, ParsedItem>,
        allowEmpty: Boolean
    ): List<ParsedIngredient> {
        val rawList = reqList(file, id, parent, field)
        if (!allowEmpty && rawList.isEmpty()) {
            err(file, id, field, "List '$field' must not be empty")
        }
        val result = ArrayList<ParsedIngredient>(rawList.size)
        val seen = HashSet<String>()
        for ((i, raw) in rawList.withIndex()) {
            val obj = asObject(file, id, "$field[$i]", raw)
            checkAllowedKeys(file, "$id.$field[$i]", obj, INGREDIENT_KEYS)
            val itemId = reqNonBlankString(file, id, obj, "itemId")
            if (itemId !in itemsById) {
                err(file, id, "$field[$i].itemId", "Broken item reference '$itemId'")
            }
            if (!seen.add(itemId)) {
                err(file, id, "$field[$i].itemId", "Duplicate ingredient '$itemId' in '$field'")
            }
            val qty = reqPositiveInt(file, id, obj, "qty")
            result.add(ParsedIngredient(itemId, qty))
        }
        return result
    }

    private fun checkAllowedKeys(file: String, id: String, obj: Map<String, Any?>, allowed: Set<String>) {
        for (k in obj.keys) {
            if (k !in allowed) err(file, id, k, "Unknown field '$k'")
        }
    }

    private fun reqObject(file: String, id: String, obj: Map<String, Any?>, field: String): Map<String, Any?> {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required object field")
        return asObject(file, id, field, obj[field])
    }

    private fun asObject(file: String, id: String, field: String, value: Any?): Map<String, Any?> {
        if (value !is Map<*, *>) err(file, id, field, "Expected JSON object")
        @Suppress("UNCHECKED_CAST")
        return value as Map<String, Any?>
    }

    private fun reqList(file: String, id: String, obj: Map<String, Any?>, field: String): List<Any?> {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required array field")
        val v = obj[field]
        if (v !is List<*>) err(file, id, field, "Expected JSON array")
        return v
    }

    private fun reqNonBlankString(file: String, id: String, obj: Map<String, Any?>, field: String): String {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required string field")
        val v = obj[field]
        if (v !is String || v.isBlank()) err(file, id, field, "Expected non-blank string")
        return v
    }

    private fun optNullableString(file: String, id: String, obj: Map<String, Any?>, field: String): String? {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required nullable string field (use null explicitly)")
        val v = obj[field] ?: return null
        if (v !is String || v.isBlank()) err(file, id, field, "Expected non-blank string or null")
        return v
    }

    private fun reqBoolean(file: String, id: String, obj: Map<String, Any?>, field: String): Boolean {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required boolean field")
        val v = obj[field]
        if (v !is Boolean) err(file, id, field, "Expected boolean")
        return v
    }

    private fun reqInt(file: String, id: String, obj: Map<String, Any?>, field: String): Int {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required integer field")
        val v = obj[field]
        if (v !is Long || v < Int.MIN_VALUE || v > Int.MAX_VALUE) err(file, id, field, "Expected 32-bit integer")
        return v.toInt()
    }

    private fun reqNonNegativeInt(file: String, id: String, obj: Map<String, Any?>, field: String): Int {
        val n = reqInt(file, id, obj, field)
        if (n < 0) err(file, id, field, "Expected non-negative integer, got $n")
        return n
    }

    private fun reqPositiveInt(file: String, id: String, obj: Map<String, Any?>, field: String): Int {
        val n = reqInt(file, id, obj, field)
        if (n <= 0) err(file, id, field, "Expected positive integer (> 0), got $n")
        return n
    }

    private fun optNullableNonNegativeInt(file: String, id: String, obj: Map<String, Any?>, field: String): Int? {
        if (!obj.containsKey(field)) err(file, id, field, "Missing required nullable integer field (use null explicitly)")
        val v = obj[field] ?: return null
        if (v !is Long || v < 0 || v > Int.MAX_VALUE) err(file, id, field, "Expected non-negative integer or null")
        return v.toInt()
    }

    private fun err(file: String, id: String, field: String, reason: String): Nothing {
        throw GradleException("Content validation failed in [$file] (id='$id', field='$field'): $reason")
    }
}

internal object ContentCatalogCodegen {
    fun escapeKotlinString(value: String): String {
        val sb = StringBuilder(value.length + 8)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '$' -> sb.append("\\$")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun nullableStringExpr(value: String?): String =
        if (value == null) "null" else escapeKotlinString(value)

    private fun nullableIntExpr(value: Int?): String =
        value?.toString() ?: "null"

    private fun ingredientListExpr(list: List<ParsedIngredient>): String {
        if (list.isEmpty()) return "emptyList()"
        return list.joinToString(
            prefix = "listOf(",
            postfix = ")"
        ) { "IngredientAmount(${escapeKotlinString(it.itemId)}, ${it.qty})" }
    }

    fun generateKotlinSource(catalog: ValidatedCatalog): String {
        val sb = StringBuilder(32768)
        sb.append("// AUTO-GENERATED FROM app/src/main/content/*.json — DO NOT EDIT MANUALLY.\n")
        sb.append("package com.lowwatercounty.game.sim\n\n")
        sb.append("object GeneratedContentCatalog {\n")
        sb.append("    const val FORMAT_VERSION: Int = ${catalog.formatVersion}\n")
        sb.append("    const val CONTENT_VERSION: String = ${escapeKotlinString(catalog.contentVersion)}\n\n")

        if (catalog.itemAliases.isEmpty()) {
            sb.append("    val itemAliases: Map<String, String> = emptyMap()\n\n")
        } else {
            sb.append("    val itemAliases: Map<String, String> = mapOf(\n")
            catalog.itemAliases.entries.forEachIndexed { i, (k, v) ->
                val comma = if (i + 1 < catalog.itemAliases.size) "," else ""
                sb.append("        ${escapeKotlinString(k)} to ${escapeKotlinString(v)}$comma\n")
            }
            sb.append("    )\n\n")
        }

        sb.append("    val items: List<ItemDefinition> = listOf(\n")
        catalog.items.forEachIndexed { idx, it ->
            val comma = if (idx + 1 < catalog.items.size) "," else ""
            val slotExpr = if (it.equipSlot == null) "null" else "EquipSlot.${it.equipSlot}"
            sb.append("        ItemDefinition(\n")
            sb.append("            id = ${escapeKotlinString(it.id)},\n")
            sb.append("            enumName = ${escapeKotlinString(it.enumName)},\n")
            sb.append("            rngOrdinal = ${it.rngOrdinal},\n")
            sb.append("            displayName = ${escapeKotlinString(it.displayName)},\n")
            sb.append("            category = ItemCategory.${it.category},\n")
            sb.append("            rarity = ItemRarity.${it.rarity},\n")
            sb.append("            weightHalfLb = ${it.weightHalfLb},\n")
            sb.append("            maxStack = ${it.maxStack},\n")
            sb.append("            sellPrice = ${nullableIntExpr(it.sellPrice)},\n")
            sb.append("            buyPrice = ${nullableIntExpr(it.buyPrice)},\n")
            sb.append("            iconAsset = ${escapeKotlinString(it.iconAsset)},\n")
            sb.append("            description = ${escapeKotlinString(it.description)},\n")
            sb.append("            usageHint = ${escapeKotlinString(it.usageHint)},\n")
            sb.append("            sourceHint = ${escapeKotlinString(it.sourceHint)},\n")
            sb.append("            hungerRestore = ${it.hungerRestore},\n")
            sb.append("            waterRestore = ${it.waterRestore},\n")
            sb.append("            staminaRestore = ${it.staminaRestore},\n")
            sb.append("            healthRestore = ${it.healthRestore},\n")
            sb.append("            wellFedMinutes = ${it.wellFedMinutes},\n")
            sb.append("            hydratedMinutes = ${it.hydratedMinutes},\n")
            sb.append("            curesBruised = ${it.curesBruised},\n")
            sb.append("            curesSoaked = ${it.curesSoaked},\n")
            sb.append("            returnsEmptyBottle = ${it.returnsEmptyBottle},\n")
            sb.append("            isEquipTool = ${it.isEquipTool},\n")
            sb.append("            equipSlot = $slotExpr,\n")
            sb.append("            backpackBaseSlots = ${it.backpackBaseSlots},\n")
            sb.append("            backpackBaseWeightHalfLb = ${it.backpackBaseWeightHalfLb},\n")
            sb.append("            rideSlotsBonus = ${it.rideSlotsBonus},\n")
            sb.append("            rideWeightHalfLbBonus = ${it.rideWeightHalfLbBonus},\n")
            sb.append("            blueprintForToolId = ${nullableStringExpr(it.blueprintForToolId)}\n")
            sb.append("        )$comma\n")
        }
        sb.append("    )\n\n")

        sb.append("    val cookRecipes: List<CookRecipeDefinition> = listOf(\n")
        catalog.cookRecipes.forEachIndexed { idx, r ->
            val comma = if (idx + 1 < catalog.cookRecipes.size) "," else ""
            sb.append("        CookRecipeDefinition(\n")
            sb.append("            id = ${escapeKotlinString(r.id)},\n")
            sb.append("            enumName = ${escapeKotlinString(r.enumName)},\n")
            sb.append("            rngOrdinal = ${r.rngOrdinal},\n")
            sb.append("            outputItemId = ${escapeKotlinString(r.outputItemId)},\n")
            sb.append("            outputQty = ${r.outputQty},\n")
            sb.append("            ingredients = ${ingredientListExpr(r.ingredients)},\n")
            sb.append("            minutes = ${r.minutes},\n")
            sb.append("            requiresStove = ${r.requiresStove},\n")
            sb.append("            requiredStoveLevel = ${r.requiredFacilityLevel}\n")
            sb.append("        )$comma\n")
        }
        sb.append("    )\n\n")

        sb.append("    val smeltRecipes: List<SmeltRecipeDefinition> = listOf(\n")
        catalog.smeltRecipes.forEachIndexed { idx, r ->
            val comma = if (idx + 1 < catalog.smeltRecipes.size) "," else ""
            sb.append("        SmeltRecipeDefinition(\n")
            sb.append("            id = ${escapeKotlinString(r.id)},\n")
            sb.append("            enumName = ${escapeKotlinString(r.enumName)},\n")
            sb.append("            rngOrdinal = ${r.rngOrdinal},\n")
            sb.append("            outputItemId = ${escapeKotlinString(r.outputItemId)},\n")
            sb.append("            outputQty = ${r.outputQty},\n")
            sb.append("            ingredients = ${ingredientListExpr(r.ingredients)},\n")
            sb.append("            minutes = ${r.minutes},\n")
            sb.append("            requiredSmelterLevel = ${r.requiredFacilityLevel}\n")
            sb.append("        )$comma\n")
        }
        sb.append("    )\n\n")

        sb.append("    val workbenchGearRecipes: List<WorkbenchGearRecipeDefinition> = listOf(\n")
        catalog.workbenchGearRecipes.forEachIndexed { idx, r ->
            val comma = if (idx + 1 < catalog.workbenchGearRecipes.size) "," else ""
            sb.append("        WorkbenchGearRecipeDefinition(\n")
            sb.append("            id = ${escapeKotlinString(r.id)},\n")
            sb.append("            enumName = ${escapeKotlinString(r.enumName)},\n")
            sb.append("            rngOrdinal = ${r.rngOrdinal},\n")
            sb.append("            outputItemId = ${escapeKotlinString(r.outputItemId)},\n")
            sb.append("            ingredients = ${ingredientListExpr(r.ingredients)},\n")
            sb.append("            cashCost = ${r.cashCost},\n")
            sb.append("            minutes = ${r.minutes},\n")
            sb.append("            requiredBenchLevel = ${r.requiredFacilityLevel}\n")
            sb.append("        )$comma\n")
        }
        sb.append("    )\n\n")

        sb.append("    val craftToolRecipes: List<CraftToolRecipeDefinition> = listOf(\n")
        catalog.craftToolRecipes.forEachIndexed { idx, r ->
            val comma = if (idx + 1 < catalog.craftToolRecipes.size) "," else ""
            sb.append("        CraftToolRecipeDefinition(\n")
            sb.append("            id = ${escapeKotlinString(r.id)},\n")
            sb.append("            enumName = ${escapeKotlinString(r.enumName)},\n")
            sb.append("            rngOrdinal = ${r.rngOrdinal},\n")
            sb.append("            toolItemId = ${escapeKotlinString(r.outputItemId)},\n")
            sb.append("            blueprintItemId = ${escapeKotlinString(r.blueprintItemId)},\n")
            sb.append("            ingredients = ${ingredientListExpr(r.ingredients)},\n")
            sb.append("            cashCost = ${r.cashCost},\n")
            sb.append("            minutes = ${r.minutes}\n")
            sb.append("        )$comma\n")
        }
        sb.append("    )\n\n")

        sb.append("    val lootTables: List<LootTableDefinition> = listOf(\n")
        catalog.lootTables.forEachIndexed { tIdx, t ->
            val tComma = if (tIdx + 1 < catalog.lootTables.size) "," else ""
            sb.append("        LootTableDefinition(\n")
            sb.append("            id = ${escapeKotlinString(t.id)},\n")
            sb.append("            description = ${escapeKotlinString(t.description)},\n")
            sb.append("            entries = listOf(\n")
            t.entries.forEachIndexed { eIdx, e ->
                val eComma = if (eIdx + 1 < t.entries.size) "," else ""
                sb.append("                LootTableEntryDefinition(\n")
                sb.append("                    id = ${escapeKotlinString(e.id)},\n")
                sb.append("                    weight = ${e.weight},\n")
                sb.append("                    items = ${ingredientListExpr(e.items)},\n")
                sb.append("                    cash = ${e.cash},\n")
                sb.append("                    spotScore = ${e.spotScore},\n")
                sb.append("                    clueKey = ${escapeKotlinString(e.clueKey)},\n")
                sb.append("                    clueEn = ${escapeKotlinString(e.clueEn)},\n")
                sb.append("                    clueId = ${escapeKotlinString(e.clueId)}\n")
                sb.append("                )$eComma\n")
            }
            sb.append("            )\n")
            sb.append("        )$tComma\n")
        }
        sb.append("    )\n\n")

        sb.append("    val itemsById: Map<String, ItemDefinition> = items.associateBy { it.id }\n")
        sb.append("    val itemsByEnumName: Map<String, ItemDefinition> = items.associateBy { it.enumName }\n")
        sb.append("    val cookRecipesByEnumName: Map<String, CookRecipeDefinition> = cookRecipes.associateBy { it.enumName }\n")
        sb.append("    val smeltRecipesByEnumName: Map<String, SmeltRecipeDefinition> = smeltRecipes.associateBy { it.enumName }\n")
        sb.append("    val workbenchGearRecipesByEnumName: Map<String, WorkbenchGearRecipeDefinition> = workbenchGearRecipes.associateBy { it.enumName }\n")
        sb.append("    val craftToolRecipesByEnumName: Map<String, CraftToolRecipeDefinition> = craftToolRecipes.associateBy { it.enumName }\n")
        sb.append("    val lootTablesById: Map<String, LootTableDefinition> = lootTables.associateBy { it.id }\n\n")
        sb.append("    fun resolveItemId(rawId: String): String = itemAliases[rawId] ?: rawId\n")
        sb.append("}\n")
        return sb.toString()
    }
}

abstract class ValidateContentTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val assetsDir: DirectoryProperty

    @get:OutputFile
    abstract val stampFile: RegularFileProperty

    @TaskAction
    fun runValidation() {
        val validated = ContentCatalogValidator.validate(contentDir.get().asFile, assetsDir.get().asFile)
        val out = stampFile.get().asFile
        out.parentFile.mkdirs()
        out.writeText(
            "formatVersion=${validated.formatVersion}\n" +
                "contentVersion=${validated.contentVersion}\n" +
                "items=${validated.items.size}\n" +
                "cookRecipes=${validated.cookRecipes.size}\n" +
                "smeltRecipes=${validated.smeltRecipes.size}\n" +
                "workbenchGearRecipes=${validated.workbenchGearRecipes.size}\n" +
                "craftToolRecipes=${validated.craftToolRecipes.size}\n" +
                "lootTables=${validated.lootTables.size}\n",
            Charsets.UTF_8
        )
    }
}

abstract class GenerateContentTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val assetsDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun runGenerate() {
        val validated = ContentCatalogValidator.validate(contentDir.get().asFile, assetsDir.get().asFile)
        val rootOut = outputDir.get().asFile
        if (rootOut.exists()) {
            rootOut.deleteRecursively()
        }
        val pkgDir = File(rootOut, "com/lowwatercounty/game/sim")
        pkgDir.mkdirs()
        val targetFile = File(pkgDir, "GeneratedContentCatalog.kt")
        targetFile.writeText(ContentCatalogCodegen.generateKotlinSource(validated), Charsets.UTF_8)
    }
}
