# MyFinance — Testing

## Automated

```bash
export JAVA_HOME=~/.local/share/jdks/jdk-21.0.13+9 ANDROID_HOME=~/Android/Sdk
./gradlew testDebugUnitTest      # unit + Robolectric (domain, database, platform, UI)
./gradlew recordRoborazziDebug   # screenshots in app/build/outputs/roborazzi/
./gradlew lintDebug
./gradlew assembleRelease        # R8 build (signed if MYFINANCE_* is configured)
```

GitHub Actions runs `testDebugUnitTest lintDebug assembleDebug` on every push and pull request.

| Layer | Tool | What it proves |
|---|---|---|
| Pure domain | JUnit | recurrence (monthly, weekly, biweekly, quarterly, annual, leap years, month ends, end dates, horizons), statuses and day boundaries, cash balances and projections without double counting, expected vs. actual, opening balance, portfolio contributions, withdrawals, disposals, valuations, gains, returns, allocation and series, conversion and rate lookup, PTAX parsing, Yahoo chart and search parsing against captured responses (splits, tiny crypto prices, exchange time zones), tickers, share counts across splits, tracked-asset values, net worth, money formatting and input, backup crypto, archive and retention |
| Data | Robolectric + in-memory Room | constraints (RESTRICT, CASCADE, unique), the v1 → v2 → v3 migrations (`MigrationTest`), transfers and their asset flows (`TransferTest`), idempotent occurrence generation, template edits, confirmations, adjustments, repositories, snapshot round trip, backup create/restore/wrong password/corrupted archive, rate and price refresh with fake clients (windows, throttle, splits, closed positions) |
| Platform | Robolectric + work-testing | backup worker (dirty/skip/failure mapping, debounce) |
| UI flows | Compose test + Robolectric | create income, create expense, confirm payment, confirm receipt, create asset, create and buy or sell a tracked asset, update valuation, navigate between tabs, change settings, backup and restore |
| Visual | Roborazzi | every screen in dark and light, 1.5× font and tablet; component and icon catalog |

Conventions:
- Domain tests use hand-computed expected values written in the test (no values copied from the implementation).
- Time is injected through `FakeTimeSource` with zone `America/Sao_Paulo`; day-boundary tests also run with UTC.
- UI tests run in English (`robolectric.properties`); one test per screen runs in `pt-rBR` to prove the translation exists.
- Screenshots use synthetic data only.

## Manual checklist on the phone

Development is done without a device. The items below validate what only the device can prove. Check each item; if something fails, note the step and the phone model.

### 0. Installation
- [ ] Install the APK (`adb install -r myfinance-<version>.apk`, see README).
- [ ] Splash shows the MyFinance symbol on black; the launcher icon matches, and the themed (monochrome) icon works on Android 13+.
- [ ] Opens in the dark theme with five tabs: Overview, Cash Flow, Portfolio, History, Settings.

### 1. Setup
- [ ] *Settings → Opening balances*: set R$ 10.000,00 for today; Overview shows available cash R$ 10.000,00.
- [ ] With the US$ field at 0,00, *Save* is disabled; *Remove* on a saved opening asks first and then shows "Not set"; with a balance adjustment in that currency it is refused with a message.
- [ ] Set a USD opening balance of US$ 500,00; Overview converts it at the PTAX shown in *Settings → Currency and exchange rate* (the screens no longer show the rate at the bottom).
- [ ] Overview flag → US$: numbers turn `1,234.56` and dates `MM/DD/YYYY` on every screen (Settings → Currency shows the example under *Show totals in*). Back to R$: `1.234,56` and `DD/MM/YYYY`.
- [ ] With the phone in Portuguese, the app is in Portuguese; *Settings → Language* opens the system per-app language screen (Android 13+).

### 2. Cash flow
- [ ] Add a monthly expense "Rent", R$ 2.500,00, first due on the 31st of a month: the following February occurrence falls on the 28th/29th.
- [ ] Add a one-time expense already paid today ("Groceries", R$ 312,40): cash goes down immediately.
- [ ] Confirm the rent payment with R$ 2.550,00: the occurrence shows Paid with the real amount; next month still expects R$ 2.500,00.
- [ ] Confirm a receipt for a monthly "Salary": Received; projected end-of-month balance updates.
- [ ] Edit the rent amount to R$ 2.600,00 with the next due date next month: past and paid occurrences keep their values.
- [ ] Cancel an occurrence and restore it; mark a paid one as unpaid.
- [ ] Add a USD subscription (US$ 20,00) and confirm it paid in BRL (R$ 115,00).
- [ ] Cash Flow → P&L shows received − paid so far (green or red) with "of … expected" underneath; Overview → This month shows only the expected income, expenses and P&L.
- [ ] Charts show income vs. expenses, balance evolution and expenses by category; 3M, 6M and 1Y change both; in the first month of use the balance line already shows (opening date → today).

### 3. History
- [ ] Opens on the current month and the arrows change it; search "rent" finds it within the month.
- [ ] *Open* lists what is overdue, pending or upcoming; *Done* what was paid, received or transferred, with balance adjustments; tapping the selected chip again shows the whole month. Opening balances are not listed, only balance adjustments.

### 3a. Owners
- [ ] *Settings → Owners* lists Personal (the default) and nothing else; *+* adds "My company", which shows "No entries yet".
- [ ] *New transaction* shows *Owner* under the category (not for transfers): pick "My company" and the hint about the same cash shows; *+ New* creates another owner and selects it.
- [ ] A monthly expense for "My company": every month carries the owner; editing it back to Personal moves the pending months only, paid ones keep "My company".
- [ ] Cash Flow shows *All · Personal · My company*: under All, *By owner* splits the month (tap a line to filter) and company lines show the owner under the amount; filtered, the balances give way to a note and the figures are only that owner's.
- [ ] Cash Flow → *Done this month* lists the month's paid and received entries, newest first; confirming a bill moves it there from *Bills to pay*; filtered, only that owner's are listed.
- [ ] Overview → *Upcoming* and *Recent* show the owner under a company's amount, none under a personal one.
- [ ] History and *Recurring* filter the same way; searching the owner's name finds its entries.
- [ ] Deleting an owner with entries is refused with a message; archiving hides it from the editor but keeps it in past months.
- [ ] A backup with owners restores them; the CSV's `transactions.csv` has the `owner` column.

### 4. Exchange rates
- [ ] With internet, *Settings → Currency and exchange rate → Update now* fetches today's PTAX (or the last business day before ~13:00) and shows its date.
- [ ] In airplane mode the app keeps working with the last rate; a manual rate can be entered and is used.
- [ ] Turning off *Fetch exchange rates* stops automatic requests.
- [ ] With the app closed for a day, opening it fetches the new rate (there is no background job).
- [ ] With US$ shown, a R$ transaction in Overview, Cash Flow and History shows the converted amount and "R$ …" underneath; a transaction before the first known rate keeps its own amount.

### 5. Portfolio
- [ ] Create "Tesouro Selic" (Fixed Income, BRL) with R$ 5.000,00 invested; then update its value to R$ 5.120,00: gain R$ 120,00, return 2,40%.
- [ ] Create "VOO" (ETFs, USD) with US$ 1.000,00 and a later valuation of US$ 1.100,00: detail shows the gain in US$ and in R$ (including the currency effect).
- [ ] With the R$ flag, VOO's line in the Portfolio shows its gain in R$ (exchange included), the asset lines add up to *Gain/loss* at the top, and the detail splits it into *From the price* and *From the exchange rate* (with the dollar of the contribution and today's below it). The Portfolio totals have no *From the exchange rate* line.
- [ ] Add a contribution and a partial disposal; valuation history keeps earlier rows unchanged. After the disposal the return is the gain ÷ what is still invested (the *Invested* line), and the Portfolio's *Simple return* is its *Gain/loss* ÷ *Invested*.
- [ ] Add a car (Vehicles, personal asset) with a logo (a PNG with a transparent background): it appears under Personal assets with the logo, whole on a white circle, in place of the category icon, also on the asset's screen and in the dark theme. Remove the logo: the category icon is back.
- [ ] The donut shows the total in the centre; tapping a category filters the list. Period chips change the charts; no line starts before the first record.

### 5b. Transfers (1.1.0)
- [ ] New transaction → Transfer → To investment → "Tesouro", R$ 1.000,00, already done: cash goes down R$ 1.000, the asset shows a contribution "From cash", and Cash Flow's income/expenses don't change.
- [ ] A monthly transfer to an asset appears in Cash Flow → Transfers and in the Overview's upcoming list; confirming it records the contribution; "Mark as not done" removes it.
- [ ] A transfer in R$ to a US$ asset asks for the amount the asset received (prefilled at the PTAX); the asset gets that amount in US$.
- [ ] On the asset: Withdraw with "Put it in cash": cash goes up; delete that withdrawal: the transfer disappears too (after a confirmation).
- [ ] New asset with "Take it from cash": cash goes down by the initial investment.
- [ ] Delete that asset: the dialog offers "Undo in cash too" (on) with the amount that goes back; deleting puts it back in cash and the transfer leaves History. With the switch off, the transfer stays in History and cash doesn't change. An asset without transfers shows no switch.
- [ ] Close a position that has a monthly transfer: the transfer stops; a new transfer to it is refused with a message.
- [ ] Cash Flow → Transfers shows the amount on its title line and "to investment" underneath; History lists the transfer in its month; the CSV export has it with the asset name.
- [ ] Portfolio → All shows "Cash" (slice and card); tapping the card opens Cash Flow; Value/Invested/Gain don't include it.

### 5c. Stock and crypto quotes
- [ ] Create "NVDA" (Stocks, ticker NVDA) with a purchase dated before June 2024: the form shows the split note and today's share count (10× the shares bought); after saving, the asset shows the quote with its date.
- [ ] Close the app and open it again more than 15 minutes later: today's quote refreshes (the fetch time in the caption changes). The date changes only once a new close exists: the next trading day for stocks. Crypto is dated today and keeps moving through the evening: after 21:00 in Brasília (UTC midnight) the new UTC day's candle is shown under today's date, and the next day gets its own date after local midnight.
- [ ] In airplane mode the app keeps the last quote with its date; *Settings → Currency and exchange rate → Stocks and crypto → Update now* shows an error and the last quote stays.
- [ ] With *Fetch stock and crypto quotes* off, reopening the app (more than 15 minutes later) leaves "Last update" in Settings → Currency and exchange rate → Stocks and crypto unchanged; *Update now* still changes it.
- [ ] Sell all on NVDA closes the position: value 0, listed under closed positions.
- [ ] Portfolio: *Hide N assets at zero* (at the end of the list) hides closed positions and assets worth 0 (a tracked asset with every share sold included); the totals don't change. *Show N assets at zero* brings them back; the choice survives a restart. The action is grey with an eye icon (crossed out to hide, open to show), not green.
- [ ] Buy on NVDA: the price field fills in from the cents (typing 12128 shows 121,28) and the total follows. On a coin quoted below US$ 1 (e.g. DOGE-USD) the field has more places (0,0000).
- [ ] Switch the Overview flag to R$: the asset's value matches its US$ value × the PTAX shown in Settings → Currency and exchange rate.
- [ ] Create "BTC-USD" with 0,05 and a price: the asset detail caption under the value shows "0,05 BTC × US$ … · today's quote" (the flow rows show the units and price of each purchase).

### 6. Overview
- [ ] Net worth = cash + investments + personal assets, with the composition shown; tapping the flag in the header (right of "+") switches Brazil ⇄ USA, converts everything and shows the rate date.
- [ ] *Settings → Currency → Currencies in use*: turn US$ off: the flag stays on Brazil and a tap does nothing; the last switch on can't be turned off. Turn US$ back on.
- [ ] Upcoming commitments (overdue and this month only) can be confirmed from the Overview with the grey ✓ beside the amount; those cards are about as tall as the Recent ones, with the amount centred.

### 7. Backup
- [ ] *Settings → Backup*: set the recovery password and store it in a password manager.
- [ ] Choose a folder synced by a sync app. "Back up now" creates `myfinance-backup-YYYYMMDD-HHmmss.myfinance`.
- [ ] Edit something and wait ~10 min (or until the next day): a new file appears; at most 7 are kept.
- [ ] *Restore on a clean install*: uninstall, reinstall, restore from the folder or a file, confirm the date, type the password: transactions, portfolio, images, rates and settings come back.
- [ ] A wrong password shows "Wrong password" and nothing changes.
- [ ] Delete the chosen folder and tap "Back up now": the status shows the error and a notification arrives.

### 8. Export
- [ ] *Export CSV* warns that the file is not encrypted and writes a zip that opens in a spreadsheet with correct dates, amounts and currencies.

### 9. Update
- [ ] Installing a newer version over the old one keeps all data.

## Known limitations
- Yahoo Finance is an unofficial source: if it blocks or changes its answer, the last quote and its date stay and the error is shown in *Settings → Currency and exchange rate*. The history is in the backup.
- Spin-offs appear as fractional splits, so the value stays continuous as if the spun-off shares were folded into the holding.
- Dividends are not tracked: the gain of a tracked asset understates the total return.
- Editing a done cash transfer created by a tracked asset's Buy or Sell with cash is refused; undo or delete it instead.
- The day's PTAX is published around 13:00 BRT on business days; before that the previous business day's rate is used.
- The folder picker may not list Google Drive directly; use a local folder kept in sync by a sync app.
