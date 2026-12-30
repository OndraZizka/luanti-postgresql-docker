package ch.zizka.luanti.avatar.session

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Counts the packets (and payload bytes) exchanged with the server, by command type, to judge chattiness. */
class Traffic {
    class Counter {
        val count = AtomicLong()
        val bytes = AtomicLong()
    }

    private val received = ConcurrentHashMap<String, Counter>()
    private val sent = ConcurrentHashMap<String, Counter>()
    @Volatile private var startedNanos = System.nanoTime()

    fun reset() {
        received.clear()
        sent.clear()
        startedNanos = System.nanoTime()
    }

    fun received(type: String, bytes: Int) = add(received, type, bytes)

    fun sent(type: String, bytes: Int) = add(sent, type, bytes)

    private fun add(map: ConcurrentHashMap<String, Counter>, type: String, bytes: Int) {
        val c = map.computeIfAbsent(type) { Counter() }
        c.count.incrementAndGet()
        c.bytes.addAndGet(bytes.toLong())
    }

    fun seconds(): Double = (System.nanoTime() - startedNanos) / 1e9

    /** A JSON-friendly summary: totals, per-second rates and the [top] busiest command types of each direction. */
    fun summary(top: Int = 8): Map<String, Any?> {
        val secs = seconds().coerceAtLeast(0.001)
        fun side(map: Map<String, Counter>): Map<String, Any?> {
            val real = map.filterKeys { !it.endsWith("(throttled)") }
            val total = real.values.sumOf { it.count.get() }
            val bytes = map.values.sumOf { it.bytes.get() }
            val byType = map.entries.sortedByDescending { it.value.count.get() }.take(top)
                .associate { (k, v) -> k to mapOf("count" to v.count.get(), "per_second" to round(v.count.get() / secs), "bytes" to v.bytes.get()) }
            return mapOf(
                "packets" to total, "packets_per_second" to round(total / secs),
                "bytes" to bytes, "bytes_per_second" to round(bytes / secs), "by_type" to byType,
            )
        }
        return mapOf("seconds" to round(secs), "received" to side(received), "sent" to side(sent))
    }

    /** One line for logs. */
    fun line(): String {
        val s = summary(5)
        fun side(name: String): String {
            @Suppress("UNCHECKED_CAST") val m = s[name] as Map<String, Any?>
            @Suppress("UNCHECKED_CAST") val types = m["by_type"] as Map<String, Map<String, Any?>>
            return "$name ${m["packets"]} pkts (${m["packets_per_second"]}/s, ${m["bytes_per_second"]} B/s): " +
                types.entries.joinToString(", ") { "${it.key}=${it.value["count"]}" }
        }
        return "traffic over ${s["seconds"]}s | ${side("sent")} | ${side("received")}"
    }

    private fun round(v: Double) = Math.round(v * 10.0) / 10.0
}
