package ch.zizka.luanti.mavenizer

import java.io.File

/**
 * Usage: mavenizer [--local] <author>/<name>[/<releaseId>] ...   -> mavenize one or more packages
 *                                                               (given release, or latest if omitted)
 *        mavenizer [--local]                                   -> crawl and sync all packages from ContentDB
 *        mavenizer [--local] --game=<author>/<name>            -> sync all mods supporting that game, e.g. --game=ryvnf/mineclonia
 *
 *        mavenizer --upgrade-existing=localRepo|mavenCentral|modsForGame [--packages-file=<file>] [--dry-run]
 *                                                               -> mavenize new releases of packages already mavenized, as found in
 *                                                               ~/.m2, on Maven Central, or (modsForGame, with --game) the ~/.m2
 *                                                               packages supporting a game; --packages-file restricts the check;
 *                                                               --dry-run only lists them; localRepo upgrades install locally
 *
 * With --with-dependencies, the mod dependencies of the packages are mavenized first, recursively.
 * With --local, artifacts are only installed into the local ~/.m2 instead of being deployed; localRepo upgrades
 * always install locally.
 */
fun main(args: Array<String>) {
    // Configuration
    val targetDir = File("generated-mods-project")
    val gpgKeyName = System.getenv("GPG_KEYNAME") ?: "73BA361CA92D829800730DE207838E30786B5257"

    val game = args.firstOrNull { it.startsWith("--game=") }?.removePrefix("--game=")
    val packagesFile = args.firstOrNull { it.startsWith("--packages-file=") }
        ?.removePrefix("--packages-file=")?.let(::File)
    val packages = args.filter { !it.startsWith("--") }
    val upgrade = args.firstOrNull { it.startsWith("--upgrade-existing=") }?.removePrefix("--upgrade-existing=")
    val upgradeSource = upgrade?.let(UpgradeSource::fromArg)
    val local = "--local" in args || upgradeSource == UpgradeSource.LOCAL_REPO
    val manager = RepoManager(targetDir, gpgKeyName, local, "--with-dependencies" in args)

    if (upgradeSource != null) {
        manager.upgradeExisting(
            upgradeSource,
            game,
            dryRun = "--dry-run" in args,
            packagesFile = packagesFile,
        )
        return
    }

    require(packagesFile == null) { "--packages-file requires --upgrade-existing=<source>" }
    if (packages.isEmpty())
        manager.syncAll(game)
    else
        manager.syncAll(packages.map { arg ->
            val parts = arg.split("/")
            require(parts.size in 2..3) { "Expected <author>/<name>[/<releaseId>], got: $arg" }
            val releaseId = parts.getOrNull(2)?.toIntOrNull()
                ?: error("Expected a numeric release id in '<author>/<name>/<releaseId>', got: $arg")
            Triple(parts[0], parts[1], releaseId)
        })
}
