package demo.offline.orders;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.UUID;

final class OrderStore implements Delivery.Store, AutoCloseable {
    private final SQLiteDatabase device;
    private final SQLiteDatabase service;

    OrderStore(Context context) {
        device = context.openOrCreateDatabase("device.db", 0, null);
        service = context.openOrCreateDatabase("simulated_service.db", 0, null);
        device.execSQL("CREATE TABLE IF NOT EXISTS orders (" +
                "seq INTEGER PRIMARY KEY, id TEXT NOT NULL UNIQUE, synced INTEGER NOT NULL DEFAULT 0)");
        service.execSQL("CREATE TABLE IF NOT EXISTS completions (id TEXT PRIMARY KEY NOT NULL)");
    }

    void enqueue() {
        // The order row itself is the durable outbox, so no separate queue insert can fail.
        device.execSQL("INSERT INTO orders(id) VALUES(?)", new Object[]{UUID.randomUUID().toString()});
    }

    @Override public String oldestPending() {
        try (Cursor c = device.rawQuery("SELECT id FROM orders WHERE synced=0 ORDER BY seq LIMIT 1", null)) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    @Override public boolean acceptOnce(String id) {
        // Simulates a committed server-side insert before any response reaches the device.
        try (android.database.sqlite.SQLiteStatement s =
                     service.compileStatement("INSERT OR IGNORE INTO completions(id) VALUES(?)")) {
            s.bindString(1, id);
            return s.executeInsert() != -1;
        }
    }

    @Override public void acknowledge(String id) {
        device.execSQL("UPDATE orders SET synced=1 WHERE id=?", new Object[]{id});
    }

    String report() {
        StringBuilder rows = new StringBuilder();
        try (Cursor c = service.rawQuery("SELECT COUNT(*) FROM completions", null)) {
            c.moveToFirst();
            rows.append("Simulated server   ·   ").append(c.getInt(0)).append(" unique completions\n\n");
        }
        try (Cursor c = device.rawQuery("SELECT seq,id,synced FROM orders ORDER BY seq", null)) {
            while (c.moveToNext()) {
                rows.append("WO-").append(c.getLong(0)).append("   /   ")
                    .append(c.getString(1), 0, 8).append("   /   ")
                    .append(c.getInt(2) == 0 ? "Pending" : "Synced").append("\n");
            }
        }
        return rows.toString();
    }

    @Override public void close() {
        device.close();
        service.close();
    }
}
