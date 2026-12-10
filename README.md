# Brew POS Tablet 3.0 — Operations — native Java Android

Landscape counter POS inspired by the supplied dark desktop menu. Native Android views and AndroidX fragments, not a WebView. The original Spring Boot backend is included unchanged under `backend/`. Demo mode requires no account or MySQL.

## Windows launch
1. Extract the ZIP into a new directory. Keep the existing Android Studio, Java 21, SDK and emulator.
2. Start the existing emulator (or create a Medium Tablet / Pixel Tablet AVD in Device Manager for a larger preview).
3. Double-click `RUN-APP.cmd` in the folder containing `settings.gradle`. SDK discovery checks user environment, the running adb/emulator executable, older BrewPOS folders in Downloads, and prompts for the SDK Manager path if necessary. The launcher writes local project settings, builds, installs and requests launch.
4. If you know the SDK path, you can run ` .\RUN-APP.cmd -SdkPath "D:\Android\Sdk"` (replace with actual SDK root). `BUILD-APK.cmd` builds only; `PREPARE-WINDOWS.cmd` prepares for Android Studio.
5. The APK is `app/build/outputs/apk/debug/app-debug.apk` after building. You can drag it onto a running emulator. Debug signing only; not a Play Store release.

Versions retained from the successful prior build: Java 17 sources, Java 21 Gradle runtime, Gradle 8.13, AGP 8.13.2, AndroidX Fragment 1.8.9, Kotlin BOM 1.8.22, compileSdk 36, targetSdk 35, minSdk 26. API 37 emulator is suitable; API 36 SDK platform is required. Initial downloads may require internet.

## Features
- Adaptive 2–5 column product grid, categories, search, independently scrollable current order panel, persistent total and payment controls.
- 35 original products in screenshot order, 45 original priced/free modifier definitions across four groups. Sizes 250/350/450 ml (-0.40/0/+0.60 EUR). Available extras depend on the product. Sugar, temperature and additional milk preferences are transmitted as free preparation requests (not guaranteed ingredients or separately priced options). Free text is limited to 80 characters combined, matching the API.
- Dine-in/takeaway, table or name, order note, quantities, distinct customized lines, customer phone/name and lookup, discount 0/10/20%, tip 0/5/10/15% or custom amount, cash/change and recorded card payments. Demo lookup uses local history; connected lookup returns server points/tier. Demo print selections produce on-screen receipt and station ticket previews; connected selections request the existing backend print queue. No physical printer or payment terminal integration in Android.
- Separate CheckoutActivity receives order details and cart via Intent, returns a result. Orders, Rates and Setup remain available. Orders can progress through NEW, PREPARING, READY, DONE. Frankfurter rates via SyncService, cached in SQLite, independent of backend.
- SQLite v2 adds draft table, clears only the cached demo catalogue to import new modifiers; keeps existing sales and rate cache. Sales and draft clearing run in one local transaction. Cart/details saved on worker after edits. Connected menu fetches live option IDs; server remains authoritative for stock, prices and payment validation. Demo sales never upload. Session credentials are not persisted. Switching demo/connected modes clears the active basket; parked table orders remain in their local account scope.

## Acceptance checks on your emulator
1. Launch, check horizontal layout, scroll categories/grid/sidebar. On a landscape phone the grid has fewer columns than on a tablet.
2. Add large Latte, Oat milk and Extra shot: 3.80 + 0.60 + 0.50 + 0.80 = 5.70. Add two units: 11.40. Select 10% discount and 5% tip: total 10.77. Pay 20 EUR cash: change 9.23.
3. Add two differently customized drinks: distinct cart lines. Change quantity, test clear confirmation, cancel checkout, verify draft remains. Restart before checkout and verify draft; finish sale and verify empty cart and history.
4. Select kitchen and receipt flags; demo previews should include correct station items. Open Orders, advance status, restart and verify persistence. Look up a customer phone used on a prior demo sale.
5. Open Rates, fetch, check date and cached rates; offline reload should show last downloaded values.
6. Optional: connect to Spring Boot, verify option groups, customer lookup, receipt and kitchen queue. Use test data and a simulated printer, not a real payment system.

## Local unit test
With JDK 21: `javac -d test-out app/src/main/java/com/brewpos/mobile/SaleMath.java tests/SaleMathTest.java` then `java -cp test-out com.brewpos.mobile.SaleMathTest`.

## Connect to your existing backend (optional)

In another PowerShell terminal, with Java 21 and Maven installed (or use IntelliJ Maven tool window):

```powershell
cd backend
$env:BREW_OWNER_PASSWORD = 'ChooseATemporaryPassword123!'
mvn spring-boot:run
```

The provided backend uses embedded file H2 by default; PostgreSQL is optional. The environment password applies only on first creation of the owner account. If the owner already exists, use its existing password. Open http://localhost:8080 on the PC to check the server. In mobile Setup enter `http://10.0.2.2:8080` (emulator) or `http://YOUR-PC-LAN-IP:8080` (physical phone), username `owner`, and password. On first login fill the new password field (8+ characters, different from current), or complete the password change using the web UI before signing in. Press Connect. The existing Spring Security cookie/CSRF flow is preserved. Debug HTTP is permitted for development only; release manifest requires HTTPS.

The mobile client implements a focused subset of the full POS. Owner reports and opening/closing cash-drawer shifts are available in the Dashboard. Advanced loyalty administration, printer management, shift history, staff administration and fiscal integration remain in the original web client. If the server requires an open shift, an owner can open it in the tablet Dashboard or the web client. Connected sales transmit the selected receipt and ticket flags to the existing server print queue. No automatic retry of order POST: if the connection fails ambiguously, inspect the server queue before creating another order. There is no offline-to-server sale reconciliation or guarantee against duplicate sales across a crash; this is a coursework app, not production-ready POS software.

See VALIDATION.txt for the verification boundary.

## New in 3.0: Operations

### Kitchen display
- Three preparation lanes: NEW, PREPARING and READY. DONE and VOIDED are not active tickets.
- Oldest first, elapsed time, orange warning after ten minutes (configurable in `KitchenFragment.java`), order number, table/takeaway name, notes, station and customized line details.
- ALL / BARISTA / KITCHEN filters; updates every five seconds while the screen is visible. The same order-level status is shared with Orders. An action changes the **whole order**, not only the filtered station; confirmation makes this explicit. Handover removes the order from the active board.
- Demo: reads and updates SQLite. Connected: reads `/api/orders/queue` and calls the existing `/api/orders/{id}/advance` endpoint. A status read before advance detects many stale taps but cannot guarantee atomic compare-and-set across multiple clients; the original server has no expected-status parameter.

### Table management
- Fixed demonstration floor plan: 12 tables (four 2-seat, six 4-seat, two 6-seat). Seating is manual; active paid preparation is also indicated. Release after the guests leave, with no pending basket or active paid order.
- Start at a table, add items, select Hold / manage tables in the POS sidebar, then Manage > Hold current basket at this table. Parked baskets are **unpaid**: no sale, no production ticket and no revenue until checkout. Resume from the table card with an empty counter basket.
- Transfer an unpaid basket to a free table; preserves product options, notes and adjustments. Transfers are unavailable if that table still has an active paid order or counter basket.
- Split bill: with an empty counter basket, choose quantities from an unpaid table. Selected items go to the counter for normal cash/card checkout, the remainder stays parked. Percentage discount/tip applies to each separate bill (cent rounding may differ). A fixed cash tip must be removed before splitting. Split is item-based, not partial tender or equal-amount splitting.
- Table state is stored in SQLite v3 in `table_state`, scoped to the current account (or demo). Park/resume/split/transfer use transactions. Existing catalog, draft, sales and rates survive the migration. In connected mode the *paid* queue is shared via the backend; **unpaid tables and seating are local to the tablet/account, not synchronized across staff devices**. No reservation or editable floor-plan designer yet.

### Management dashboard
- Today / last 7 / last 30 days, Europe/Sofia shop calendar. Recorded revenue after discount, before tips; cash/card breakdown (also before tips), orders, voided count, average, tips and discounts. Hourly bar chart and five best sellers by quantity. Sales by operator show attributed revenue and order count, not performance or attendance.
- Demo: reads actual local paid orders from SQLite, excludes voided sales and parked unpaid baskets. No sample transactions, tax calculation or simulated physical drawer. Connected mode: owner-only `/api/reports/summary` and `/api/reports/orders`; includes server VAT. Dashboard's cash drawer uses `/api/shifts/current`, `/api/shifts/open`, `/api/shifts/close` and displays expected cash/closing variance. Drawer actions update the real connected server, not just the UI. No automatic retries of uncertain requests.
- Backend configuration uses Europe/Sofia by default; if changing `brew.timezone`, adjust `Operations.SHOP` to match. Reports and staff details are fetched separately and can differ slightly during concurrent sales. No physical cash drawer or card terminal control.

## 3.0 acceptance test — recommended order
1. Start Table 1, add two differently customized drinks and a food item, then hold the basket at Table 1. Start Table 2, add an item and hold it. Restart the app and confirm both unpaid orders remain; Dashboard must exclude them.
2. Transfer Table 2 to an available Table 5. Confirm the original table is free, the moved order and its modifiers are intact. Resume Table 5, pay and confirm the sale appears in Orders and Kitchen. Leave it seated until the guests leave; mark ready, hand over, then release the table.
3. Split Table 1 by selecting just one item or one of several units. Pay the selected bill; the other items remain at Table 1. Resume and pay the remainder. Check sale totals, split quantities and retained modifiers. A zero/all selection must be rejected. Check a fixed tip split is blocked.
4. Kitchen: verify BARISTA shows drinks, KITCHEN shows food, ALL shows both. Advance an order through NEW > PREPARING > READY > DONE; note age and preparation note. Order disappears only at DONE. Refresh Orders and confirm matching status. Return later and check persisted status.
5. Dashboard: check Today and both longer periods. Compare total, average, cash/card, discounts and tips to order history; unpaid orders must not appear. No orders shows zero values. Check hourly and best sellers and demo operator.
6. Optional connected mode: use a disposable test backend database and an owner account, check live queue changes from another client, reports and staff attribution. Open a test shift with starting float, record a cash sale, close with counted cash, check variance. Do not test closing a real live shop shift. Sign in as cashier/barista and verify owner dashboard is inaccessible. Actual server concurrency and permission tests remain to be run.
