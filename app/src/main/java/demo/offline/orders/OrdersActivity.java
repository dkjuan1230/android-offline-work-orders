package demo.offline.orders;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import java.util.concurrent.*;

public final class OrdersActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private TextView status, report;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(22 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad, pad, pad, pad);
        panel.setBackgroundColor(0xfff4f7fa);
        scroll.addView(panel);
        label(panel, "FIELD SERVICE   /   LOCAL SIMULATION", 13, 0xff00695c);
        label(panel, "Work order sync", 28, 0xff142d48);
        label(panel, "Queue a completion, lose the reply, then retry. Each attempt processes the oldest pending order.", 16, 0xff44566a);
        action(panel, "1   Create completed order", () -> run(true, null));
        action(panel, "2   Try while offline", () -> run(false, Delivery.Mode.OFFLINE));
        action(panel, "3   Commit and lose reply", () -> run(false, Delivery.Mode.LOSE_REPLY));
        action(panel, "4   Sync or retry online", () -> run(false, Delivery.Mode.ONLINE));
        status = label(panel, "Reading local state…", 18, 0xff00695c);
        report = label(panel, "", 16, 0xff142d48);
        setContentView(scroll);
        run(false, null);
    }

    private TextView label(LinearLayout parent, String s, int size, int color) {
        TextView view = new TextView(this);
        view.setText(s);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, 12, 0, 20);
        parent.addView(view);
        return view;
    }

    private void action(LinearLayout panel, String text, Runnable handler) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> handler.run());
        panel.addView(b, -1, -2);
    }

    private void run(boolean add, Delivery.Mode mode) {
        IO.execute(() -> {
            try (OrderStore db = new OrderStore(getApplicationContext())) {
                if (add) db.enqueue();
                String message = add ? "Queued on device" : "Local records loaded";
                if (mode != null) {
                    switch (Delivery.attempt(db, mode)) {
                        case IDLE: message = "Nothing pending"; break;
                        case QUEUED: message = "Offline · kept in queue"; break;
                        case UNCERTAIN: message = "Reply lost · still pending"; break;
                        case CREATED: message = "Server saved once · synced"; break;
                        case REPLAYED: message = "Already saved · synced without a duplicate"; break;
                    }
                }
                show(message, db.report());
            } catch (android.database.SQLException e) {
                show("Database error · reopen to check pending orders", "");
            }
        });
    }

    private void show(String text, String rows) {
        runOnUiThread(() -> {
            if (isDestroyed() || isFinishing()) return;
            status.setText(text);
            report.setText(rows);
        });
    }
}
