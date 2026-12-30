package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicLong

/** Optional progress notification target, normally backed by an MCP request's progress token. */
internal fun interface JobProgressSink {
    suspend fun notify(elapsedSeconds: Double, message: String?)
}

internal data class JobCompletion(val outcome: Outcome)

/** A coroutine-backed action that can outlive the tool call that started it. */
internal class ManagedJob internal constructor(
    val id: String,
    val tool: String,
    val startedAt: Instant,
    internal val completion: CompletableDeferred<JobCompletion>,
    internal val latestProgress: AtomicReference<String?>,
) {
    @Volatile
    internal var completedAt: Instant? = null

    @Volatile
    internal var outcome: Outcome? = null

    @Volatile
    internal var coroutine: Job? = null
}

/**
 * Keeps running and recent jobs available to MCP calls. Inject a [Clock] and [CoroutineScope] to use virtual time
 * in tests; the default scope is owned by this manager and runs on the default dispatcher.
 */
internal class JobManager(
    private val clock: Clock = Clock.systemUTC(),
    scope: CoroutineScope? = null,
) {
    private val logger = LoggerFactory.getLogger(JobManager::class.java)
    private val ownedScope = scope == null
    private val jobScope = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val jobs = linkedMapOf<String, ManagedJob>()
    private val nextId = AtomicLong(1L)

    fun start(
        tool: String,
        progressSink: JobProgressSink? = null,
        action: suspend (Progress) -> Outcome,
    ): ManagedJob {
        pruneExpired()
        val now = clock.instant()
        val record = ManagedJob("j${nextId.getAndIncrement()}", tool, now, CompletableDeferred(), AtomicReference(null))
        synchronized(lock) { jobs[record.id] = record }
        record.coroutine = jobScope.launch {
            val ticker = if (progressSink == null) null else launch {
                while (isActive) {
                    delay(PROGRESS_INTERVAL_MILLIS)
                    val elapsed = elapsedSeconds(record)
                    runCatching { progressSink.notify(elapsed, record.latestProgress.get()) }
                        .onFailure { logger.debug("Could not send job progress notification", it) }
                }
            }
            val result = try {
                action(Progress { record.latestProgress.set(it) })
            } catch (cancelled: CancellationException) {
                Outcome.fail(FailureReason.CANCELLED, "The job was cancelled.")
            } catch (error: Throwable) {
                logger.error("Unhandled exception in MCP job {} ({})", record.id, record.tool, error)
                Outcome.fail(FailureReason.INTERNAL, "${error::class.simpleName ?: "Exception"}: ${error.message ?: "no message"}")
            } finally {
                ticker?.cancel()
            }
            record.outcome = result
            record.completedAt = clock.instant()
            record.completion.complete(JobCompletion(result))
        }
        record.coroutine?.invokeOnCompletion { cause ->
            if (!record.completion.isCompleted) {
                val result = if (cause is CancellationException) {
                    Outcome.fail(FailureReason.CANCELLED, "The job was cancelled.")
                } else {
                    Outcome.fail(FailureReason.INTERNAL, "Job exited without recording a result.")
                }
                record.outcome = result
                record.completedAt = clock.instant()
                record.completion.complete(JobCompletion(result))
            }
        }
        return record
    }

    suspend fun await(record: ManagedJob, waitSeconds: Double): JobCompletion? {
        if (record.completion.isCompleted) return record.outcome?.let(::JobCompletion) ?: record.completion.await()
        if (waitSeconds <= 0.0) return null
        return withTimeoutOrNull((waitSeconds * 1_000).toLong().coerceAtLeast(1)) {
            record.completion.await()
        }
    }

    fun find(id: String): ManagedJob? {
        pruneExpired()
        return synchronized(lock) { jobs[id] }
    }

    fun recent(): List<ManagedJob> {
        pruneExpired()
        return synchronized(lock) { jobs.values.toList().asReversed() }
    }

    fun activeJobState(): Map<String, Any?>? {
        val active = synchronized(lock) { jobs.values.lastOrNull { !it.completion.isCompleted } } ?: return null
        return mapOf("id" to active.id, "tool" to active.tool)
    }

    fun snapshot(record: ManagedJob): Map<String, Any?> = mapOf(
        "id" to record.id,
        "running" to !record.completion.isCompleted,
        "elapsed" to elapsedSeconds(record),
        "progress" to record.latestProgress.get(),
    )

    suspend fun cancel(record: ManagedJob): JobCompletion {
        if (!record.completion.isCompleted) {
            record.coroutine?.cancelAndJoin()
        }
        return record.completion.await()
    }

    suspend fun cancelAll() {
        val running = synchronized(lock) { jobs.values.filterNot { it.completion.isCompleted } }
        running.forEach { cancel(it) }
    }

    suspend fun preemptMovement() {
        val movement = synchronized(lock) {
            jobs.values.filter { !it.completion.isCompleted && it.tool in MOVEMENT_TOOLS }
        }
        movement.forEach { cancel(it) }
    }

    fun elapsedSeconds(record: ManagedJob): Double =
        Duration.between(record.startedAt, clock.instant()).toMillis().coerceAtLeast(0) / 1_000.0

    fun close() {
        if (ownedScope) jobScope.coroutineContext[Job]?.cancel()
    }

    private fun pruneExpired() {
        val threshold = clock.instant().minus(RESULT_RETENTION)
        synchronized(lock) {
            jobs.entries.removeIf { (_, record) ->
                record.completedAt?.let { !it.isAfter(threshold) } == true
            }
        }
    }

    private companion object {
        const val PROGRESS_INTERVAL_MILLIS = 2_000L
        val RESULT_RETENTION: Duration = Duration.ofMinutes(10)
        val MOVEMENT_TOOLS = setOf(
            "goto", "dig_batch", "place_batch", "fill_region", "dig_region", "mine_to_depth", "defend", "attack",
            "recover_items", "batch", "craft", "give", "hold_keys",
        )
    }
}
