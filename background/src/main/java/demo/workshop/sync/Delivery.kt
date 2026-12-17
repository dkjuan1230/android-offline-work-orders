package demo.workshop.sync

enum class Outcome { DONE, RETRY }

interface DeliveryStore {
    // null means the order no longer needs work.
    fun shouldLoseReply(id: String): Boolean?
    fun recordOnce(id: String): Boolean
    fun acknowledge(id: String)
}

fun deliver(id: String, store: DeliveryStore): Outcome {
    val loseFirst = store.shouldLoseReply(id) ?: return Outcome.DONE
    // The receipt must survive even if the client never hears back.
    val inserted = store.recordOnce(id)
    if (inserted && loseFirst) return Outcome.RETRY
    store.acknowledge(id)
    return Outcome.DONE
}
