package demo.offline.orders;

/** One immutable completion event per fictional work order. */
public final class Delivery {
    public enum Mode { OFFLINE, LOSE_REPLY, ONLINE }
    public enum Outcome { IDLE, QUEUED, UNCERTAIN, CREATED, REPLAYED }

    public interface Store {
        String oldestPending();
        boolean acceptOnce(String id);
        void acknowledge(String id);
    }

    public static Outcome attempt(Store store, Mode mode) {
        String id = store.oldestPending();
        if (id == null) return Outcome.IDLE;
        if (mode == Mode.OFFLINE) return Outcome.QUEUED;
        boolean first = store.acceptOnce(id);
        if (mode == Mode.LOSE_REPLY) return Outcome.UNCERTAIN;
        store.acknowledge(id);
        return first ? Outcome.CREATED : Outcome.REPLAYED;
    }
}
