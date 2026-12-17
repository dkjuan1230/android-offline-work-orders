# Offline work orders · Android

A field technician completes a work order. The service records it, but the response never arrives. Can the phone retry without creating a second completion?

This Java sample uses two separate SQLite files on one device. The service is simulated, so you can reproduce a lost response without a network, login or backend. All orders are fictional.

## Try the failure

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

This model supports one immutable completion per order. Separate edits would need distinct operation IDs and conflict rules. A production system would also need a real authenticated API, transactional deduplication alongside business effects, a retry policy and background scheduling. This demo does not implement those services.

## Build and check

Use JDK 17, Gradle 8.11.1 and Android SDK 35. Run on Android 8.0 or newer.

```sh
gradle :app:assembleDebug
javac -d out app/src/main/java/demo/offline/orders/Delivery.java checks/DeliveryTest.java
java -cp out DeliveryTest
```

The seven JVM scenarios use an in-memory store. They check queue order, retry and deduplication logic. The Android UI and SQLite persistence require separate device testing.

## 日本語

作業完了の記録後に通信が切れた場合を再現する Android サンプルです。端末とサーバーの状態を別々の SQLite ファイルで管理し、同じ操作 ID で再送した際に完了記録が重複しないことを確認できます。実際のサーバーや業務データは使いません。
