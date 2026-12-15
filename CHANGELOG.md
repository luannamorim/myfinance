# Changelog

All notable changes to this project are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [1.12.2] - 2026-12-15

### Changed
- Overview: in *Upcoming*, *Confirm* is now a grey round ✓ beside the amount instead of a button under it, so the amount sits centred and the card keeps about the height of the *Recent* ones. Tapping it opens the confirmation as before.

## [1.12.1] - 2026-12-15

### Changed
- Cash Flow lists the whole month: under what is still open (to receive, overdue, to pay, transfers), *Done this month* lists everything paid, received or transferred in the month, newest first, so a confirmed bill moves down instead of leaving the screen. Filtered to an owner, it lists only that owner's; under *All*, company and project lines carry their owner.

### Fixed
- Overview: *Upcoming* and *Recent* lines of a company or project now show the owner under the amount, as in Cash Flow and History.

## [1.12.0] - 2026-12-15

### Added
- Owners (*Titulares* in Portuguese): each income or expense can belong to you (*Personal*, the default) or to one of your companies or projects. Create them in *Settings → Owners* or with *+ New* in the transaction editor, where *Owner* sits under the category. A recurring transaction passes its owner to every month; changing it later moves only the pending months. Transfers have none. Cash, balances and net worth stay one: the owner only narrows and splits the figures.
- Cash Flow, History and *Recurring*: a filter row (*All · Personal* and each owner). Company and project lines show the owner under the amount. Under *All*, Cash Flow adds *By owner*, the month's received − paid for each one, and tapping a line filters to it; filtered, the balances give way to a short note. History's search also finds the owner's name.
- Backups (format 3) and the CSV export (an `owner` column in `transactions.csv`) include owners. A backup with owners is refused by 1.11.x and earlier instead of losing them.

## [1.11.1] - 2026-12-14

### Changed
- Portfolio: the day's move is now just its percentage, in a small green or red pill right after the asset's name (*Apple* `+2,11%`), following the name when it wraps. The asset card is otherwise back to how it was in 1.10.1: one gain line, without *Total* or the *Today* line, and the totals card no longer has *Change today*.

## [1.11.0] - 2026-12-14

### Added
- Portfolio: each stock, ETF or crypto shows how much it moved on its last trading day, in value and percent, on a line under the gain (*Today +US$ 17,98 · +2,11%*); the gain line above it now starts with *Total*. On a weekend or holiday the line carries the last close's date instead of *Today*. The totals card adds *Change today*, the sum of those moves in the display currency. Assets without a ticker stay as they were.

## [1.10.1] - 2026-12-03

### Changed
- Numbers and dates now follow the display currency, the flag on the Overview: R$ writes them as in Brazil (`1.234,56` and `31/12/2026`), US$ as in the United States (`1,234.56` and `12/31/2026`). *Regional format* leaves Settings; Settings → Currency shows the example under *Show totals in*.
- Portfolio: *Hide/Show N assets at zero* is grey with an eye icon instead of green, so it no longer reads like a gain.

## [1.10.0] - 2026-12-03

### Added
- Portfolio: *Hide N assets at zero*, at the end of the list, leaves closed positions and assets worth nothing (a stock sold out included) out of the list; *Show N assets at zero* brings them back. The choice is remembered. Only the list changes: the totals, the donut and the charts stay the same.

### Changed
- Settings: *Number format* and *Date format* give way to one *Regional format*, Brazil (`1.234,56` and `31/12/2026`) or United States (`1,234.56` and `12/31/2026`), with an example under it. A mix chosen before (e.g. `1,234.56` with `DD/MM/YYYY`) now follows the number format.
- Price per share or coin (new stock, ETF or crypto, Buy and Sell) is now a masked field like the other amounts: the digits fill in from the cents (12128 → 121,28), with the thousands grouped and no separator to type. A coin quoted below US$ 1 gets more places (0,1534 or 0,00001234). The quantity stays free, as it can be fractional.

## [1.9.0] - 2026-11-27

### Added
- Portfolio: a refresh button at the top fetches exchange rates and stock quotes right away, like *Update* in Settings. The icon turns while it runs (taps are ignored until it ends) and a short message says whether anything changed or what failed.

## [1.8.0] - 2026-11-27

### Changed
- Simple return is now the gain ÷ what is still invested (contributed − withdrawn), so on the Portfolio it is *Gain/loss* ÷ *Invested*, the two lines above it. Before, it divided by everything ever contributed, a number the Portfolio didn't show: after a withdrawal or a partial sale the percentage didn't match. The same goes for each asset's line, its screen and its valuation history. Once withdrawals reach what was contributed there is no return; a closed position keeps its return over everything contributed.
- An inherited or granted asset (nothing contributed) now counts in the Portfolio's return, as it already did in *Gain/loss* and *Invested*.

### Removed
- Portfolio: the *From the exchange rate* line under *Gain/loss*. The split between price and exchange rate stays on each asset's screen.

## [1.7.0] - 2026-11-26

### Added
- Portfolio: under Gain/loss, *From the exchange rate* shows how much of the result came from the dollar moving since you invested.
- Asset screen: the "In R$" card splits the gain into *From the price* (*From the investment* for assets without a quote) and *From the exchange rate*, with the average dollar of your contributions and today's.

### Changed
- Portfolio: an asset in the other currency (a US stock with the display in reais) shows its gain and return in the display currency, exchange rate included, so the lines add up to the gain at the top. Before, the line showed the gain in the asset's own currency and the exchange rate appeared only in the total.

## [1.6.0] - 2026-11-25

### Added
- Assets can have a logo: pick an image in the asset's editor and it replaces the category icon in the Portfolio and on the asset's screen, whole on a white circle. Logos with a transparent background keep it. An asset without a logo keeps the category icon.

### Changed
- The asset photo is now its logo: the large photo at the top of the asset's screen is gone, and a photo added before shows as the logo.

### Fixed
- Deleting an asset that had transfers with cash (such as one created with "Take it from cash") left them in the cash history, so the money never came back. The delete dialog now offers *Undo in cash too*, on by default, with the amount that goes back to cash; turned off, the transfers stay in the history as before.

## [1.5.0] - 2026-11-23

### Added
- Portfolio: add a US stock, ETF or crypto by its ticker (e.g. NVDA, VOO, BTC-USD), with the quantity and the price per unit. Its value follows the latest quote from Yahoo Finance (with a daily history), converted at the PTAX like any US$ asset, and the detail shows the quote with its date. Buy and Sell record the shares (with or without cash) and Sell all closes the position.
- Quantities follow the splits: a purchase made before a split shows today's number of shares, and the form tells you so before you save.
- Settings → Currency and exchange rate → Stocks and crypto: *Fetch stock and crypto quotes* turns automatic fetching off, *Update now* fetches on demand, and the last fetch and any error are shown. Quotes are fetched when you open the app, at most every 15 minutes; there is no background job.
- Backups and the CSV export include the quotes and splits (`asset_prices.csv`, `asset_splits.csv`).

### Changed
- Backups that hold tracked assets or quotes use backup format 2 and are refused by older versions of the app; backups without them stay readable by those versions.
- The privacy text and the security notes name the second destination, Yahoo Finance, and what is sent to it: the tickers you hold, or the text you type in the ticker search, and a date range.

## [1.4.1] - 2026-11-18

### Added
- Settings → Opening balances: *Remove* deletes a saved opening balance (after a confirmation), for one saved by mistake. Refused while that currency has balance adjustments, which were made from it.

### Fixed
- History listed opening balances as "Balance adjustment"; a US$ or R$ opening saved with an empty field showed as "Balance adjustment · R$ 0,00" on the day it was saved. History now lists only real balance adjustments.
- Settings → Opening balances: *Save* is disabled while the amount is 0,00, so an untouched field no longer creates a zero opening balance dated today (which also hid that currency's earlier confirmed transactions).

## [1.4.0] - 2026-11-18

### Changed
- Overview: "This month" shows only what the month expects (income, expenses and P&L); what is done so far stays in Cash Flow. The P&L is green when positive and red when negative.
- Cash Flow: "Month result" is now "P&L" and shows what is left so far (received − paid), with "of … expected" underneath instead of the two captions.
- Cash Flow: "Transfers this month" is now "Transfers", with the amount on the title line and where it went ("to investment") underneath.
- History: opens on the current month with arrows to change it, like Cash Flow. The type, currency, status, category and date filters give way to two chips, Open (overdue, pending, upcoming) and Done (paid, received, transferred, and balance adjustments). Search stays and looks within the month.

### Removed
- The exchange-rate line (US$ 1 = R$ … · PTAX) at the bottom of Overview, Cash Flow, Portfolio and the asset detail; the rate and its date are in Settings → Currency and exchange rate.
- Overview: the "Moving money between cash and an investment?" hint.

## [1.3.0] - 2026-11-18

### Added
- Overview and Cash Flow: icons next to income (↑), expenses (↓), available cash, projected, transfers and month result (=).
- Overview: the month result in "This month" (so far of expected).
- Overview: a round flag in the header switches the currency amounts are shown in (R$ ⇄ US$), replacing the R$ / US$ chips.
- Settings → Currency: "Currencies in use" picks the currencies the flag switches between; at least one stays on.

### Changed
- Cash Flow: the next month's projection reads "Projected · 31/12" instead of "Projected at the end of December 2026".
- Overview, Cash Flow and History: transactions are shown in the display currency too, with the amount as entered underneath. Paid and received ones convert at the PTAX of their date, pending ones at the latest rate, as the totals do.
- Overview: "This month" marks its amounts with "≈" when one had no rate and was left out, like the other totals.
- Settings: About is now a card in Settings (version, author and font license), like MyFit; the separate About screen and the source code link are gone.

## [1.2.3] - 2026-11-16

### Changed
- Tab headers: less space between the header and the content (8 dp instead of 16 dp).
- Overview: net worth sits closer to the title, without the extra 8 dp above it.

## [1.2.2] - 2026-11-16

### Changed
- Overview: today's date moved above the title.

## [1.2.1] - 2026-11-16

### Changed
- Overview: today's date below the title (12 de novembro de 2026 / November 12, 2026).
- Tab headers: the title is centered on the header's buttons instead of sitting slightly below them.

## [1.2.0] - 2026-11-16

### Added
- Overview: a "+" in the header adds a transaction (Cash Flow) or an asset (Portfolio).
- History: a Month filter. It starts at the current month and the arrows move it; it combines with the other filters.

### Changed
- Cash Flow: the month result's caption no longer says that transfers don't count (they still don't).

## [1.1.2] - 2026-11-13

### Added
- Cash Flow shows the month's result below income and expenses: expected income − expected expenses (green or red), and what it is so far (received − paid). Transfers don't count.

### Changed
- Cash Flow lists income to receive first, before overdue and pending bills.

## [1.1.1] - 2026-11-13

### Fixed
- Deleting an asset could close the app: the portfolio is now read as one consistent snapshot.

## [1.1.0] - 2026-11-13

### Added
- Transfers between cash and the portfolio: to an investment (a contribution) or from it (a withdrawal), one-time or recurring, confirmed like a bill and recorded on both sides at once. They are neither income nor expense; a transfer between currencies records the amount on each side (prefilled at the PTAX). Contribute, withdraw and close on an asset, and a new asset's initial investment, can come from or go to cash.
- Cash Flow shows the month's transfers and a Transfers list; History has a Transfer filter; the CSV export carries the asset of each transfer and links flows to it.
- Portfolio shows the available cash in "All", for reference (a donut slice and a card that opens Cash Flow), never in its value, gain or return.
- Cash Flow charts: 3, 6 or 12 months.
- Predefined categories: Credit Card and Loans (expenses), Loans Receivable (personal assets).

### Changed
- New symbol: the allocation ring completed by the green dot replaces the rising "F" in the app icon, themed icon, notification icon, splash screen and in-app mark.
- The Overview's upcoming list shows only overdue commitments and those due this month.
- The balance chart starts at the first record, so it shows from the first month of use.
- Exchange rates are fetched when the app comes to the foreground (at most every 6 hours) or with *Update*; the daily background job is gone.
- Bottom bar label "Fluxo" in Portuguese, so it fits.
- Database schema 2, migrated automatically from 1.0.0; backups from 1.0.0 restore as is.

### Removed
- The Language row in Settings: the app follows the phone's language (Android's per-app language setting still works).

## [1.0.0] - 2026-11-13

First release.

### Added
- Cash flow: one-time and recurring income and expenses with daily, weekly, every-two-weeks, monthly, every-two-months, quarterly, semiannual, annual and custom recurrence; month-end and leap-year handling; no duplicate occurrences; edits that only replace pending occurrences from today on.
- Payment and receipt confirmation with actual amount, currency, date and note, kept apart from the expected amount; cancel, restore and undo.
- Opening balances and balance adjustments per currency.
- Cash Flow dashboard (expected vs. received/paid, available cash, projected end-of-month balance, overdue, pending, upcoming income, next month) and charts (income vs. expenses, balance evolution, by category).
- History with accent-insensitive search, filters by type, status, category, currency and date, grouped by month.
- Portfolio: investments and personal assets with categories, contributions, withdrawals, partial sales and closed positions, dated valuations with full history, simple return with its method stated, allocation donut, charts by period (1M, 3M, 6M, 1Y, All).
- Overview: net worth with its composition (cash, investments, personal assets), available and projected cash, this month, upcoming commitments with quick confirmation, recent transactions.
- BRL and USD everywhere, converted with the Banco Central do Brasil PTAX (automatic or on demand, manual fallback), always showing the rate and its date; incomplete totals are flagged.
- Encrypted backups (AES-256-GCM streaming, PBKDF2-SHA256 600k, Android Keystore) to a user-chosen folder, daily and after changes, keeping 7, fully verified before older ones are deleted; restore from the folder or a file.
- CSV export of transactions, cash adjustments, assets, flows, valuations and exchange rates.
- Categories management, number and date formats, dark/light/system theme, English and Brazilian Portuguese.
- Accessibility: amounts spoken with "minus" instead of the symbol, chart summaries for TalkBack, and layouts that reflow instead of clipping at 1.5× font size and on tablets.
- MyFinance identity: rising-"F" mark, wordmark, adaptive and themed launcher icons, splash screen.
