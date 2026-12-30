package ch.zizka.luanti.avatar.session

private const val DEFAULT_PLAYER_NAME = "OndraBot"
private const val DEFAULT_PORT = 30000
private const val MAX_NAME_LENGTH = 20
private val NAME_CHARS = Regex("[A-Za-z0-9_-]+")

/** Where and as whom to connect. The server rejects names that break these rules before auth even starts. */
data class ConnectionConfig(
    val host: String,
    val port: Int = DEFAULT_PORT,
    val playerName: String = DEFAULT_PLAYER_NAME,
    val password: String = "",
) {
    init {
        require(playerName.length in 1..MAX_NAME_LENGTH && NAME_CHARS.matches(playerName)) {
            "player name must be 1-$MAX_NAME_LENGTH characters of [A-Za-z0-9_-]: '$playerName'"
        }
        require(port in 1..65535) { "port out of range: $port" }
    }
}
