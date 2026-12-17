import demo.offline.orders.Delivery;
import static demo.offline.orders.Delivery.Mode.*;
import static demo.offline.orders.Delivery.Outcome.*;
import java.util.*;

public class DeliveryTest implements Delivery.Store {
    final Queue<String> pending = new ArrayDeque<>();
    final Set<String> server = new HashSet<>();
    public String oldestPending() { return pending.peek(); }
    public boolean acceptOnce(String id) { return server.add(id); }
    public void acknowledge(String id) {
        if (!pending.remove().equals(id)) throw new AssertionError("FIFO");
    }
    void check(Delivery.Mode mode, Delivery.Outcome expected, int queue, int unique) {
        if (Delivery.attempt(this, mode) != expected || pending.size() != queue || server.size() != unique)
            throw new AssertionError(expected);
    }
    public static void main(String[] args) {
        DeliveryTest t = new DeliveryTest();
        t.check(ONLINE, IDLE, 0, 0);
        t.pending.add("A");
        t.pending.add("B");
        t.check(OFFLINE, QUEUED, 2, 0);
        t.check(LOSE_REPLY, UNCERTAIN, 2, 1);
        t.check(LOSE_REPLY, UNCERTAIN, 2, 1);
        t.check(ONLINE, REPLAYED, 1, 1);
        t.check(ONLINE, CREATED, 0, 2);
        t.check(ONLINE, IDLE, 0, 2);
        System.out.println("7 delivery scenarios passed");
    }
}
