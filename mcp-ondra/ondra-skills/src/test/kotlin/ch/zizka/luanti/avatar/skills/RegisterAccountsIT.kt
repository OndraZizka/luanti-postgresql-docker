package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.Test

/**
 * Registers player accounts: the first login with a new name creates the account with the given password
 * (the server offers FIRST_SRP). Env: ONDRA_IT_HOST, ONDRA_IT_PORT, ONDRA_IT_PASSWORD, ONDRA_IT_USERS (comma separated).
 */
class RegisterAccountsIT {
    @Test
    fun `register every listed account`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        val users = System.getenv("ONDRA_IT_USERS")
        assumeTrue(host != null && users != null, "ONDRA_IT_HOST / ONDRA_IT_USERS not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            for (name in users!!.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                val defaults = ConnectionDefaults(
                    host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000, name,
                    System.getenv("ONDRA_IT_PASSWORD") ?: "McpTest", greeting = "", reflexes = false,
                )
                val avatar = AvatarController(defaults, { MinecloniaProfile(KnowledgePack.EMPTY) }, scope)
                val r = avatar.connect()
                System.err.println("REGISTER $name ok=${r.ok} registered=${r.data["registered_new_account"]} ${if (r.ok) "" else r.detail}")
                avatar.disconnect()
                delay(3000)
            }
        } finally {
            scope.cancel()
        }
    }
}
