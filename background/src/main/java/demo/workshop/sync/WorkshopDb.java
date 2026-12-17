package demo.workshop.sync;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.room.*;
import java.util.List;
import java.util.UUID;

@Database(entities = {WorkshopDb.Order.class, WorkshopDb.Receipt.class},
        version = 1, exportSchema = false)
public abstract class WorkshopDb extends RoomDatabase {
    @Entity(tableName = "orders")
    public static class Order {
        @PrimaryKey @NonNull public String id = UUID.randomUUID().toString();
        public long created = System.currentTimeMillis();
        public boolean dropFirst;
        public boolean synced;
        public int attempts;
    }

    @Entity(tableName = "receipts")
    public static class Receipt {
        @PrimaryKey @NonNull public String id;
        public Receipt(@NonNull String id) { this.id = id; }
    }

    @Dao
    public interface Queue {
        @Insert void add(Order order);
        @Query("SELECT * FROM orders ORDER BY created DESC LIMIT 30")
        LiveData<List<Order>> latest();
        @Query("SELECT COUNT(*) FROM receipts")
        LiveData<Integer> receiptCount();
        @Query("SELECT id FROM orders WHERE synced = 0")
        List<String> pendingIds();
        @Query("SELECT * FROM orders WHERE id = :id AND synced = 0")
        Order pending(String id);
        @Query("UPDATE orders SET attempts = attempts + 1 WHERE id = :id")
        void countAttempt(String id);
        @Insert(onConflict = OnConflictStrategy.IGNORE)
        long record(Receipt receipt);
        @Query("UPDATE orders SET synced = 1 WHERE id = :id")
        void acknowledge(String id);
    }

    public abstract Queue queue();
    private static WorkshopDb instance;

    public static synchronized Queue open(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(),
                    WorkshopDb.class, "workshop.db").build();
        }
        return instance.queue();
    }
}
