package ch.zizka.luanti.avatar.protocol

/** The one server generation this client targets, see docs/adr/0003-pin-luanti-5-18-1.md. */
object Versions {
    const val LUANTI = "5.18.1"
    const val PROTOCOL = 54
    const val SERIALIZATION = 29

    /** Node units to wire units: positions and speeds travel multiplied by this (`BS` in the engine). */
    const val BS = 10.0f

    const val MAP_BLOCKSIZE = 16
}
