package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.skills.ContainerRef
import ch.zizka.luanti.avatar.skills.SlotRef
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/** Reads MCP arguments with friendly errors and lenient numeric parsing. */
internal class Arguments(private val values: JsonObject) {
    fun has(name: String): Boolean = values[name]?.let { it != JsonNull } == true

    fun raw(name: String): JsonElement? = values[name]

    fun requiredString(name: String): String = string(name) ?: invalid(name, "is required")

    fun string(name: String, default: String? = null): String? {
        val value = values[name] ?: return default
        if (value == JsonNull) return default
        val primitive = value as? JsonPrimitive ?: invalid(name, "must be a string")
        if (!primitive.isString) invalid(name, "must be a string")
        return primitive.content
    }

    /** A list of strings; a single string is split at commas. Null when the argument is absent. */
    fun strings(name: String): List<String>? {
        val value = values[name] ?: return null
        if (value == JsonNull) return null
        val items = when (value) {
            is JsonArray -> value.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: invalid(name, "must be a list of strings") }
            is JsonPrimitive -> if (value.isString) value.content.split(',') else invalid(name, "must be a list of strings")
            else -> invalid(name, "must be a list of strings")
        }
        return items.map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun requiredInt(name: String): Int = int(name) ?: invalid(name, "is required")

    fun int(name: String, default: Int? = null): Int? {
        val value = values[name] ?: return default
        if (value == JsonNull) return default
        val primitive = value as? JsonPrimitive ?: invalid(name, "must be an integer")
        val number = numericValue(name, primitive)
        if (number % 1.0 != 0.0 || number < Int.MIN_VALUE || number > Int.MAX_VALUE) {
            invalid(name, "must be an integer")
        }
        return number.toInt()
    }

    fun requiredDouble(name: String): Double = double(name) ?: invalid(name, "is required")

    fun double(name: String, default: Double? = null): Double? {
        val value = values[name] ?: return default
        if (value == JsonNull) return default
        val primitive = value as? JsonPrimitive ?: invalid(name, "must be a number")
        return numericValue(name, primitive)
    }

    fun bool(name: String, default: Boolean = false): Boolean {
        val value = values[name] ?: return default
        if (value == JsonNull) return default
        val primitive = value as? JsonPrimitive ?: invalid(name, "must be a boolean")
        return primitive.booleanOrNull ?: invalid(name, "must be a boolean")
    }

    fun enum(name: String, allowed: Set<String>, default: String? = null): String? {
        val raw = string(name, default) ?: return null
        val normalized = raw.lowercase()
        if (normalized !in allowed) invalid(name, "must be one of ${allowed.sorted().joinToString(", ")}")
        return normalized
    }

    fun requiredEnum(name: String, allowed: Set<String>): String =
        enum(name, allowed) ?: invalid(name, "is required")

    fun position(prefix: String = ""): NodePos {
        fun coordinate(axis: String): Int = requiredInt("$prefix$axis")
        return NodePos(coordinate("x"), coordinate("y"), coordinate("z"))
    }

    fun positions(name: String, minimum: Int = 0, maximum: Int = Int.MAX_VALUE): List<NodePos> {
        val elements = (values[name] as? JsonArray) ?: invalid(name, "must be a list of [x, y, z] positions")
        if (elements.size !in minimum..maximum) invalid(name, "must contain between $minimum and $maximum positions")
        return elements.mapIndexed { index, element ->
            val row = element as? JsonArray ?: invalid("$name[$index]", "must be [x, y, z]")
            if (row.size != 3) invalid("$name[$index]", "must contain exactly three coordinates")
            NodePos(
                row[0].intValue("$name[$index][0]"),
                row[1].intValue("$name[$index][1]"),
                row[2].intValue("$name[$index][2]"),
            )
        }
    }

    fun slotRef(name: String): SlotRef {
        val objectValue = values[name] as? JsonObject ?: invalid(name, "must be an object with list and index")
        val reader = Arguments(objectValue)
        return SlotRef(reader.requiredString("list"), reader.requiredInt("index"))
    }

    fun containerRef(name: String): ContainerRef? {
        val value = values[name] ?: return null
        if (value == JsonNull) return null
        val position = when (value) {
            is JsonArray -> {
                if (value.size != 3) invalid(name, "must contain exactly three coordinates")
                NodePos(
                    value[0].intValue("$name[0]"),
                    value[1].intValue("$name[1]"),
                    value[2].intValue("$name[2]"),
                )
            }
            is JsonObject -> {
                val reader = Arguments(value)
                NodePos(reader.requiredInt("x"), reader.requiredInt("y"), reader.requiredInt("z"))
            }
            else -> invalid(name, "must be [x, y, z] or an object with x, y, z")
        }
        return ContainerRef(position)
    }

    fun positionsOrCoordinates(name: String = "target"): NodePos? {
        if (values.keys.containsAll(setOf("x", "y", "z"))) return position()
        val raw = values[name] ?: return null
        val array = raw as? JsonArray ?: invalid(name, "must be [x, y, z]")
        if (array.size != 3) invalid(name, "must contain exactly three coordinates")
        return NodePos(
            array[0].intValue("$name[0]"),
            array[1].intValue("$name[1]"),
            array[2].intValue("$name[2]"),
        )
    }

    private fun numericValue(name: String, primitive: JsonPrimitive): Double {
        if (primitive.booleanOrNull != null) invalid(name, "must be a number")
        val number = primitive.doubleOrNull ?: if (primitive.isString) primitive.content.toDoubleOrNull()
            ?: invalid(name, "must be a number") else invalid(name, "must be a number")
        if (!number.isFinite()) invalid(name, "must be a finite number")
        return number
    }

    private fun JsonElement.intValue(name: String): Int {
        val primitive = this as? JsonPrimitive ?: invalid(name, "must be an integer")
        val number = numericValue(name, primitive)
        if (number % 1.0 != 0.0 || number < Int.MIN_VALUE || number > Int.MAX_VALUE) {
            invalid(name, "must be an integer")
        }
        return number.toInt()
    }

    private fun invalid(name: String, problem: String): Nothing =
        throw InvalidArgumentException("Argument '$name' $problem.")
}

internal class InvalidArgumentException(message: String) : IllegalArgumentException(message)
