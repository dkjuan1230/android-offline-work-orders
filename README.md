# Offline work orders · Android

[English](#english) · [日本語](#日本語) · [中文说明 · 离线工单与重复提交](#中文说明)

## English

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

---

## 日本語

作業完了の記録後に応答が届かなかった場合の再送処理を、2つのアプリで比較できます。Kotlin 版（background）は Room と WorkManager で自動再送し、Java 版（app）は SQLite を使って障害を手動で再現します。再送時も同じ操作 ID を使い、完了記録の重複を防ぎます。サーバーの処理は端末内で再現しており、実際の業務データは使いません。

### 再送を確認するには

1. Kotlin 版で **Complete and lose first reply** を押します。初回の応答が失われ、端末では確認待ちになります。WorkManager の再試行まで最低10秒かかります。
2. **Synced** に変わったら、試行回数が2回でも、受領記録の増加が1件だけであることを確認します。
3. Java 版では通信断と応答の消失を手動で再現し、アプリを開き直してから再送します。

JDK 17、Gradle 8.11.1、Android SDK 35、Android 8.0 以上を使用します。各作業の完了は1回と想定しています。複数回の編集を許す場合は、操作ごとの ID と競合時の処理が必要です。

---

## 中文说明

维修人员点了“完成”，服务端已经登记，手机却没收到回执。这个项目用两款 Android 应用复现这种情况，观察重试时是否会多记一笔。两款应用都在本机模拟服务端，使用虚构数据，无需登录或联网。

### 两种试法

1. **自动重试**：运行 [background](background/src/main/java/demo/workshop/sync)，点击 **Complete and lose first reply**。首次尝试后回执增加一条，工单仍待确认。WorkManager 至少等待 10 秒后重试，实际时间取决于系统调度。最终应看到 **Synced**、两次尝试、仅一条新增回执。
2. **手动重试**：运行 [app](app/src/main/java/demo/offline/orders)，创建工单，依次模拟断网和提交后丢失回执。关闭再打开应用，检查待确认记录能否保留，然后在线重试。

两个版本都在第一次提交前保存 UUID，重试沿用原 ID。Kotlin 版使用 Room 和 WorkManager，Java 版使用 SQLite。模拟服务按 ID 去重。这里假设每张工单只完成一次，若允许多次编辑，需要为每次操作单独编号并定义冲突处理规则。

使用 JDK 17、Gradle 8.11.1、Android SDK 35 和 Android 8.0 及以上设备。上方测试命令覆盖内存中的逻辑，数据库持久化、界面和后台调度还需要在设备上验证。
