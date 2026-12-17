package demo.workshop.sync

import org.junit.Assert.*
import org.junit.Test

class DeliveryTest {
    private class Fake : DeliveryStore {
        val pending = mutableMapOf("a" to true, "b" to false)
        val receipts = mutableSetOf<String>()
        var calls = 0
        override fun shouldLoseReply(id: String) = pending[id]
        override fun recordOnce(id: String): Boolean {
            calls++
            return receipts.add(id)
        }
        override fun acknowledge(id: String) { pending.remove(id) }
    }

    private val store = Fake()

    @Test fun normalDelivery() {
        assertEquals(Outcome.DONE, deliver("b", store))
        assertFalse("b" in store.pending)
        assertEquals(setOf("b"), store.receipts)
    }

    @Test fun retryAfterLostReply() {
        assertEquals(Outcome.RETRY, deliver("a", store))
        assertTrue("a" in store.pending)
        assertEquals(setOf("a"), store.receipts)
        assertEquals(Outcome.DONE, deliver("a", store))
        assertFalse("a" in store.pending)
        assertEquals(2, store.calls)
        assertEquals(setOf("a"), store.receipts)
    }

    @Test fun staleWorkerDoesNothing() {
        deliver("b", store)
        assertEquals(Outcome.DONE, deliver("b", store))
        assertEquals(1, store.calls)
    }

    @Test fun independentOrders() {
        deliver("a", store)
        deliver("b", store)
        assertEquals(setOf("a"), store.pending.keys)
        assertEquals(setOf("a", "b"), store.receipts)
    }
}
