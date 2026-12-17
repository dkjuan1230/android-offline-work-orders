# Offline work orders · Android

A field technician completes a work order. The service records it, but the response never arrives. Can the phone retry without creating a second completion?

Two installable apps reproduce the same failure. Both simulate the service locally with fictional data. No login or network is required.

| Android Studio module | What to try | Implementation |
| --- | --- | --- |
| [background](background/src/main/java/demo/workshop/sync) | Watch a retry happen automatically | Kotlin, Room (Java DAO), WorkManager |
| [app](app/src/main/java/demo/offline/orders) | Step through each failure manually | Java, two SQLite files |

## Automatic retry · Workshop Queue

1. Run **background** and tap **Complete and lose first reply** once.
2. The receipt count increases by one. The order waits for confirmation after the first attempt.
3. Leave the app open. WorkManager retries after a minimum of 10 seconds. Android may defer execution. Expect **Synced**, two attempts and no additional receipt.
4. Tap **Complete order** to compare a normal single attempt.

[QueueActivity](background/src/main/java/demo/workshop/sync/QueueActivity.kt) saves the UUID before scheduling work. On launch it reschedules pending rows to cover an interruption between saving and scheduling. [SyncWorker](background/src/main/java/demo/workshop/sync/SyncWorker.kt) uses unique work per UUID with KEEP and exponential backoff.

[WorkshopDb](background/src/main/java/demo/workshop/sync/WorkshopDb.java) stores orders and simulated receipts in separate tables in one Room database. Recording a receipt and acknowledging it are separate commits. The receipt primary key prevents duplicates even if a worker runs again. [Delivery](background/src/main/java/demo/workshop/sync/Delivery.kt) treats a previously recorded ID as success. Only the first successful insert can trigger the simulated failure.

## Manual retry · Java

Start with a fresh install. Each tap processes at most one order.

| Action | Device | Unique service records |
| --- | --- | ---: |
| Create completed order | Pending | 0 |
| Try while offline | Pending | 0 |
| Commit and lose reply | Pending | 1 |
| Repeat the lost reply | Pending | 1 |
| Sync or retry online | Synced | 1 |
| Retry with an empty queue | Synced | 1 |

For a persistence check, close and reopen the app after the third step and wait for the local records to load. The same order should still be pending. Then retry online.

## Design choices

- [OrderStore](app/src/main/java/demo/offline/orders/OrderStore.java) stores a UUID when an order is created. The pending order is also its own queue entry. The simulated service enforces uniqueness on that ID.
- [Delivery](app/src/main/java/demo/offline/orders/Delivery.java) separates a successful commit from its acknowledgement. A lost reply leaves the original ID in the queue.
- [OrdersActivity](app/src/main/java/demo/offline/orders/OrdersActivity.java) serializes database work on a background executor. Buttons control each failure mode.

Both apps support one immutable completion per order. Separate edits would need distinct operation IDs and conflict rules. A production service would need an authenticated API and transactional deduplication alongside business effects. Neither app tests real network failures.

## Build and check

Use JDK 17, Gradle 8.11.1 and Android SDK 35. Run on Android 8.0 or newer.

```sh
./gradlew :app:assembleDebug :background:assembleDebug :background:testDebugUnitTest
javac -d out app/src/main/java/demo/offline/orders/Delivery.java checks/DeliveryTest.java
java -cp out DeliveryTest
```

On Windows use `gradlew.bat`. Four Kotlin tests and seven Java scenarios use in-memory stores. The Android UI, persistence and WorkManager scheduling require separate device testing.

## 日本語

作業完了の記録後に応答が届かなかった場合の再送処理を、2つのアプリで比較できます。Kotlin 版（background）は Room と WorkManager で自動再送し、Java 版（app）は SQLite を使って障害を手動で再現します。再送時も同じ操作 ID を使い、完了記録の重複を防ぎます。サーバーの処理は端末内で再現しており、実際の業務データは使いません。
