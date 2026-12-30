package ch.zizka.luanti.avatar.protocol.wire

/** Float vector as sent by `v3f`. Positions on the wire are in BS units (10 per node). */
data class V3f(val x: Float, val y: Float, val z: Float)

/** Integer vector, used for `v3s16` (node and block positions) and `v3s32` (scaled positions). */
data class V3i(val x: Int, val y: Int, val z: Int)
