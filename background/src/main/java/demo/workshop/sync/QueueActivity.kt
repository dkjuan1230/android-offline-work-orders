package demo.workshop.sync

import android.graphics.Color
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import java.util.concurrent.Executors

class QueueActivity : ComponentActivity() {
    private val queue by lazy { WorkshopDb.open(applicationContext) }
    private val margin get() = (20 * resources.displayMetrics.density).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val page = ScrollView(this).apply {
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(insets, view)
                    .getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                        androidx.core.view.WindowInsetsCompat.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
            addView(panel)
        }
        panel.setPadding(margin, margin, margin, margin)
        fun label(value: String, size: Float) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.rgb(22, 54, 68))
            setPadding(0, margin / 2, 0, margin / 2)
            panel.addView(this)
        }
        label("Workshop queue", 28f)
        label("Each tap creates a completed work order. Lose a reply to see an automatic retry after at least 10 seconds.", 16f)
        fun action(title: String, lose: Boolean) {
            panel.addView(Button(this).apply {
                text = title
                isAllCaps = false
                setOnClickListener {
                    io.execute {
                        val order = WorkshopDb.Order().apply { dropFirst = lose }
                        queue.add(order)
                        SyncWorker.schedule(applicationContext, order.id)
                    }
                }
            })
        }
        action("Complete order", false)
        action("Complete and lose first reply", true)
        val receipts = label("Loading receipts…", 19f)
        val rows = label("", 16f)
        setContentView(page)
        queue.receiptCount().observe(this) { receipts.text = "Unique receipts · $it" }
        queue.latest().observe(this) { orders ->
            rows.text = orders.joinToString("\n\n", prefix = "Latest orders (up to 30)\n\n") {
                val status = when {
                    it.synced -> "Synced"
                    it.attempts > 0 -> "Awaiting confirmation"
                    else -> "Queued"
                }
                "#${it.id.take(8)}   $status\nAttempts · ${it.attempts}"
            }
        }
        // Recover a process interruption between the Room insert and WorkManager enqueue.
        io.execute { queue.pendingIds().forEach { SyncWorker.schedule(applicationContext, it) } }
    }

    companion object {
        private val io = Executors.newSingleThreadExecutor()
    }
}
