package ch.zizka.luanti.avatar.protocol.defs

/** One occupied inventory slot. [name] is the registered item name; [meta] is whatever followed the wear field. */
data class ItemStack(val name: String, val count: Int = 1, val wear: Int = 0, val meta: String = "") {
    override fun toString(): String = buildString {
        append(name)
        if (count != 1 || wear != 0 || meta.isNotEmpty()) append(' ').append(count)
        if (wear != 0 || meta.isNotEmpty()) append(' ').append(wear)
        if (meta.isNotEmpty()) append(' ').append(meta)
    }

    companion object {
        /** Parses `name [count [wear [meta]]]`, where the name may be quoted. */
        fun parse(text: String): ItemStack {
            var rest = text.trim()
            val name: String
            if (rest.startsWith("\"")) {
                val end = closingQuote(rest)
                name = rest.substring(1, end).replace("\\\"", "\"").replace("\\\\", "\\")
                rest = rest.substring(minOf(end + 1, rest.length)).trim()
            } else {
                val sp = rest.indexOf(' ')
                name = if (sp < 0) rest else rest.substring(0, sp)
                rest = if (sp < 0) "" else rest.substring(sp + 1).trim()
            }
            if (rest.isEmpty()) return ItemStack(name)
            val parts = rest.split(' ', limit = 3)
            return ItemStack(name, parts[0].toIntOrNull() ?: 1, parts.getOrNull(1)?.toIntOrNull() ?: 0, parts.getOrNull(2) ?: "")
        }

        private fun closingQuote(s: String): Int {
            var i = 1
            while (i < s.length) {
                if (s[i] == '\\') i += 2 else if (s[i] == '"') return i else i++
            }
            return s.length
        }
    }
}

/** A named list; empty slots are null. */
data class InvList(val name: String, val width: Int, val slots: List<ItemStack?>)

/** All lists of one inventory, by name. */
data class InventoryData(val lists: Map<String, InvList>) {
    operator fun get(name: String): InvList? = lists[name]

    companion object {
        val EMPTY = InventoryData(emptyMap())

        /**
         * Parses the text format of INVENTORY. [previous] supplies the lists a `KeepList` line refers to;
         * lists that appear in neither are dropped, as the server intends.
         */
        fun parse(text: String, previous: InventoryData = EMPTY): InventoryData {
            val out = LinkedHashMap<String, InvList>()
            var name: String? = null
            var width = 0
            var slots = ArrayList<ItemStack?>()
            for (raw in text.lineSequence()) {
                val line = raw.trimEnd('\r')
                val head = line.substringBefore(' ')
                when {
                    head == "List" -> {
                        name = line.split(' ')[1]
                        slots = ArrayList(line.split(' ').getOrNull(2)?.toIntOrNull() ?: 0)
                        width = 0
                    }
                    head == "Width" -> width = line.substringAfter(' ').trim().toIntOrNull() ?: 0
                    head == "Empty" -> slots.add(null)
                    head == "Item" -> slots.add(ItemStack.parse(line.substringAfter(' ')))
                    head == "EndInventoryList" -> {
                        name?.let { out[it] = InvList(it, width, slots) }
                        name = null
                    }
                    head == "KeepList" -> line.substringAfter(' ').trim().let { keep -> previous.lists[keep]?.let { out[keep] = it } }
                    head == "EndInventory" -> break
                }
            }
            return InventoryData(out)
        }
    }
}
