# Brew POS

Cafe / bakery point-of-sale for one shop: Spring Boot 3 (Java 21) backend plus a web front end served by the
same application. Menu with sizes and extras, orders with a live barista/kitchen queue, tips, discounts,
loyalty program, staff logins with roles, and a print service for receipt and ticket printers.

## Run

```bash
mvn test                      # unit + integration tests (in-memory H2)
mvn spring-boot:run           # dev: file database in ./data, starter menu on first start
```

Open http://localhost:8080 (or `http://<computer-ip>:8080` from a tablet on the same Wi-Fi).

**First login:** the first start creates the user `owner`. Its random password is printed once in the console
log (a boxed `First start: created login owner ...` message). To choose it yourself, set `BREW_OWNER_PASSWORD`
(8+ characters) before the first start. Either way you must pick your own password at first login.
Then add your staff on the **Staff** tab.

Production database (PostgreSQL): see **Database** below, then run with `-Dspring-boot.run.profiles=postgres`.

## Database

The schema lives in `src/main/resources/db/migration/` (Flyway): `V1__schema.sql` builds every table,
`V2__starter_menu.sql` loads the starter menu. The application applies pending migrations by itself at start-up,
for H2 and PostgreSQL alike, and refuses to start if the tables do not match the code (`ddl-auto: validate`; set
it to `none` in `application.yml` only if you must). Never edit a migration that has been applied: add a
`V3__...sql` file instead.

**Build a PostgreSQL database** (needs `psql`; run as a user who may create roles, e.g. `postgres`):

```bash
export DB_PASSWORD='choose-one'         # optional: a password is generated and printed if you omit it
./database/build-database.sh            # creates role "brewpos" + database "brewpos", applies migrations, checks the result
./database/build-database.sh --sql-only # same, but applies the SQL files with psql (no Java needed)
```

It is safe to run again: existing data is left alone and only missing migrations are applied. Override with
`DB_NAME`, `DB_USER`, `PGHOST`, `PGPORT`, `PGSUPERUSER` (and `PGPASSWORD` if that account has a password). Then start the app with the `postgres` profile (`DB_URL`, `DB_USER`,
`DB_PASSWORD` environment variables).

**Backups:** `./database/backup.sh` writes a dated `pg_dump` file to `./backups` and keeps the newest 30 (`KEEP=`).
Nightly at 03:00 via cron: `0 3 * * * cd /opt/brew-pos && DB_PASSWORD=... ./database/backup.sh`.
`./database/restore.sh backups/<file>` replaces the database contents after a confirmation (`--yes` skips it).
Copy backups off the computer too. The scripts are bash: on Windows use WSL or Git Bash.

## Roles

| | Owner | Cashier | Barista |
|---|:-:|:-:|:-:|
| Take orders, take payment | yes | yes | |
| Barista / kitchen screens, move orders along | yes | yes | yes |
| Customers and loyalty | yes | yes | |
| Mark items sold out, set stock counts | yes | yes | |
| Open / close the cash-drawer shift (cashier does not see the expected amount) | yes | yes | |
| Edit menu and prices, void orders | yes | | |
| Sales reports, CSV, shift history, staff, shop settings, printer status | yes | | |

Accounts are deactivated, never deleted, so old orders keep the name of who made them. Deactivating someone
or changing their role takes effect on their next click. Five wrong passwords lock an account for 5 minutes.

## Printing

Receipts and tickets are saved as **print jobs** in the database together with the sale, then a background
worker sends them to the printers and retries (5 s, 15 s, 45 s ...) if a printer is off. A printer problem can
never block or undo a sale, and nothing is lost if the server restarts. The **Printers** tab shows waiting and
failed jobs, with a Retry button and a test-page button.

Set printers in `src/main/resources/application.yml` (or environment variables):

```yaml
brew:
  printing:
    width: 42              # 42 characters for 80 mm paper, 32 for 58 mm
    open-drawer-on-cash: true
    printers:
      receipt: { type: NETWORK, host: 192.168.1.50, port: 9100 }   # Ethernet / Wi-Fi printer
      barista: { type: NETWORK, host: 192.168.1.51 }
      kitchen: { type: FILE, device: /dev/usb/lp0 }                 # USB on Linux
```

- A station with no printer of its own uses the `receipt` printer, so **one printer for everything works**.
- `FILE` also covers a printer shared on Windows (`\\\\PC-NAME\\ShareName`) and a Bluetooth printer paired as a serial port (`COM5`, `/dev/rfcomm0`).
- Leave `printers` as `LOG` while testing: slips appear in the server log.
- Letters outside the printer's character table print as `?`. `charset` (Java name) and `code-page` (printer number) must match the printer; see its manual. Bulgarian/Cyrillic needs a Cyrillic table such as `CP866` with the matching number.
- Station tickets print bold and double height with no prices; the receipt prints normal size.

## API (all under `/api`, session cookie, CSRF header `X-XSRF-TOKEN` on non-GET calls)

| Path | Who | Purpose |
|---|---|---|
| `POST /auth/login` (form `username`, `password`), `POST /auth/logout`, `GET /auth/me`, `POST /auth/change-password` | all | Session |
| `GET /auth/config` | all | Shop name, coupon rules, whether shifts are required |
| `GET /menu`, `/menu/option-groups`, `/menu/sizes` | all | Menu data |
| `PATCH /menu/{id}/availability`, `PATCH /menu/{id}/stock` (`quantity` or null, `lowStockThreshold`) | owner, cashier | Sold out switch, stock count |
| `GET /menu/low-stock` | all | Items at or below their warning level |
| `GET /shifts/current` (204 if none), `POST /shifts/open`, `POST /shifts/close` | owner, cashier | Cash drawer shift |
| `GET /shifts` | owner | Shift history with differences |
| `GET/PUT /settings` | owner | Shop name, address, phone, VAT number and rate, receipt footer |
| `POST/PUT/DELETE /menu` | owner | Edit menu |
| `POST /orders` | owner, cashier | Create order and payment; queues the slips |
| `GET /orders/queue`, `POST /orders/{id}/advance`, `GET /orders/{id}/tickets`, `GET /events` (live stream) | all | Barista / kitchen |
| `GET /orders/{id}/receipt`, `POST /orders/{id}/print?what=all|receipt|tickets` | owner, cashier | Show / reprint |
| `POST /orders/{id}/void` | owner | Void, reverses loyalty |
| `GET/POST /customers` | owner, cashier | Loyalty members |
| `GET /reports/summary`, `/reports/orders`, `/reports/orders.csv` | owner | Reports |
| `GET/POST/PUT /staff`, `POST /staff/{id}/reset-password` | owner | Staff |
| `GET /print/printers`, `/print/jobs?status=`, `POST /print/jobs/{id}/retry`, `POST /print/test` | owner | Printer tools |

## Rules the server enforces

- Prices always come from the database, never from the request.
- `total = max(0, subtotal - discount% - coupon)`; the tip is added on top and reported separately.
- Loyalty: 1 point per EUR 1; Silver (EUR 100 spent) 1.5x, Gold (EUR 300) 2x; 50 points = EUR 5 coupon. All placeholders (`LoyaltyTier`, `application.yml`).
- Cash must cover the amount due; change is calculated on the server.
- Stock: an item with a stock number counts down with each sale, cannot be oversold ("Only 1 left of ..."), switches itself off at zero, and is returned by a void. Leave the number empty for items you do not count.
- VAT: prices include VAT. The rate in Settings is stored on each sale when it is made, so changing it later never rewrites old sales; receipts and the Sales tab show the VAT included.
- Shifts: one open shift at a time; expected cash = opening float + cash payments of the shift (not cards, not voided orders). Set `brew.shifts.required: true` to refuse orders while no shift is open.
- A person who must change their password can call nothing but change-password, me, config and logout (403 `PASSWORD_CHANGE_REQUIRED`).

## Known gaps

- **Use HTTPS if the app is reachable beyond your own counter network** (put it behind a reverse proxy such as Caddy, then set `server.servlet.session.cookie.secure: true`). Over plain HTTP on a shop Wi-Fi, passwords cross the network unencrypted.
- Order status is shared by all stations: if the barista marks an order ready, the kitchen sees it ready too.
- No offline mode: if the Wi-Fi drops, the tablets cannot take orders until it returns.
- The server cannot detect a printer that is out of paper or jammed, only one it cannot reach.
- Receipts are ordinary receipts, not fiscal ones: no fiscal-device integration (check your local tax rules).
- Voiding an order after its shift was closed does not change that shift's stored figures.
- When stock reaches zero the item is switched off; voiding switches it on again, even if someone had switched it off by hand.
- The Java code has not been compiled or run by me (package downloads were blocked where I worked). The SQL migrations and the database scripts were tested on a real PostgreSQL 16; the pure calculations and the page's JavaScript were checked separately. Run `mvn test` first and report anything that fails. The `--sql-only` path of the build script is the better-tested one; the default path (starting the app in migrate-only mode) is not.
