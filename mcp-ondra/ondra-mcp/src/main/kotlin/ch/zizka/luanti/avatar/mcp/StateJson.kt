package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.world.state.AvatarState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

internal fun AvatarState.toJson(): JsonObject = buildJsonObject {
    put("link", link.name)
    put("name", name)
    putJsonObject("position") {
        put("x", position.x)
        put("y", position.y)
        put("z", position.z)
    }
    put("yawDegrees", yawDegrees)
    put("pitchDegrees", pitchDegrees)
    put("hp", hp)
    put("breath", breath)
    put("selectedSlot", selectedSlot)
    put("timeOfDay", timeOfDay)
}
