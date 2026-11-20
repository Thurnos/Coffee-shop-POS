# Brew POS (backend)

Spring Boot 3 / Java 21 backend for a single-shop cafe and bakery POS. It is the server side of the
HTML prototype: menu with sizes and extras, orders with a live queue, tips, discounts, a loyalty
program, separate barista/kitchen tickets, and sales reports.

## Run

```bash
mvn spring-boot:run          # dev: file-based H2 database in ./data, seeded menu on first start
mvn test                     # unit tests + integration test (in-memory H2)
```

Production (PostgreSQL):

```bash
export DB_PASSWORD=...
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Dev tools: H2 console at http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/brewpos`, user `sa`, empty password).

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/menu` | All menu items |
| GET | `/api/menu/option-groups` | Extras per group (drink, special, food, bake) with ids and prices |
| POST / PUT / DELETE | `/api/menu`, `/api/menu/{id}` | Add, edit, remove an item |
| PATCH | `/api/menu/{id}/availability` | Mark sold out / back on sale |
| POST | `/api/orders` | Take payment and create an order |
| GET | `/api/orders/queue` | Open orders (new, preparing, ready), oldest first |
| POST | `/api/orders/{id}/advance` | NEW -> PREPARING -> READY -> DONE |
| POST | `/api/orders/{id}/void` | Void; removes from sales and reverses loyalty points |
| GET | `/api/orders/{id}/receipt` | Customer receipt as 42-column text |
| GET | `/api/orders/{id}/tickets` | One slip per station (BARISTA, KITCHEN), no prices |
| GET | `/api/events` | Live stream (Server-Sent Events); an `order` event on every change |
| GET / POST | `/api/customers`, `/api/customers/{phone}` | Loyalty members |
| GET | `/api/reports/summary?from=&to=` | Revenue, cash/card split, discounts, tips, hourly sales, best sellers |
| GET | `/api/reports/orders?from=&to=` | Orders in a date range |
| GET | `/api/reports/orders.csv?from=&to=` | Same as CSV for Excel or Sheets |

Example order:

```json
POST /api/orders
{
  "type": "DINE_IN", "tableOrName": "5", "note": "birthday",
  "lines": [
    { "menuItemId": 4, "size": "LARGE", "optionIds": [1], "specialRequest": "less sugar", "quantity": 1 },
    { "menuItemId": 24, "optionIds": [], "quantity": 2 }
  ],
  "discountPercent": 0, "tipPercent": 10,
  "customerPhone": "0888123456", "customerName": "Maria", "redeemCoupon": false,
  "paymentMethod": "CASH", "cashReceived": 30.00
}
```

## Rules the server enforces

- Prices come from the database, never from the request.
- `total = max(0, subtotal - discount% - coupon)`; tips are on top of the total and reported separately.
- Loyalty: 1 point per EUR 1; Silver (EUR 100 spent) 1.5x, Gold (EUR 300) 2x; 50 points = EUR 5 coupon.
  All numbers are placeholders (`LoyaltyTier`, `application.yml`).
- Cash payments must cover the amount due; change is calculated server-side.

## Not built yet

- **No login or roles.** Anyone who can reach the server can void orders or edit prices. Staff accounts
  (Spring Security) are the next step, before this goes anywhere but a closed test.
- **No printer service.** Receipts and tickets are produced as text; a small service that sends them as
  ESC/POS bytes to a network printer is still to do.
- **The web front end is not connected.** `cafe-pos.html` still stores data in the browser.
- Stock counts, shop settings (address, VAT) and fiscal-device integration.
