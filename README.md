# Student Expense Tracker

A JavaFX and SQLite desktop app with a Home screen linking to Expenses, Categories, and Monthly summary. Manage
spending categories and optional monthly limits, record and edit expenses, and
filter the expense list by category. Review each month's spending against category limits.

## Run

Install a JDK version 17 or later and set `JAVA_HOME` to that JDK. The project
targets Java 17 and uses JavaFX 21. Run from the project folder so `expenses.db`
is created and reused there.

Windows: double-click **Start Expense Tracker.cmd**, or run:

```powershell
& '.\Start Expense Tracker.cmd'
```

The launcher finds a configured JDK or one installed under your user `.jdks`
folder, sets the project as the working directory, and starts the app in its own
window. Its console shows build progress and closes when the app exits. The app
uses the standard Windows title bar and close button. You can also choose
**Home > Exit application**. Saved data remains in `expenses.db` after closing.

To run directly with Maven:

```powershell
.\mvnw.cmd clean javafx:run
```

macOS/Linux:

```sh
./mvnw clean javafx:run
```

Maven downloads dependencies on the first run. In IntelliJ, select a JDK 17 or
later for both the project SDK and Maven runner, then reload the Maven project.

Use the Home screen's three buttons or the navigation bar to switch screens.
Forms and the selected summary month stay in place when you navigate away.

## Submission sample data

`schema.sql` creates both tables and inserts 3 categories and 12 expenses across
November and December 2026. Food has a $200 limit, Gas has a $100 limit, and Books
has no limit. It contains examples below a limit, exactly at a limit, and over it.

| Month | Food | Gas | Books | Overall |
| --- | ---: | ---: | ---: | ---: |
| November 2026 | $182.40 | $85.00 | $32.60 | $300.00 |
| December 2026 | $237.50 | $100.00 | $42.50 | $380.00 |

The all-time total is **$680.00**. December Food is **$37.50 over its limit**.

To add these samples to an empty database:

```powershell
& '.\Start Expense Tracker.cmd' --sample-data
```

The equivalent Maven command is `./mvnw javafx:run -Djavafx.args=--sample-data`
(use `.\mvnw.cmd` on Windows). This option imports the samples in one transaction
and does nothing if any category or expense already exists, preserving saved
data and avoiding duplicates. Normal startup never inserts sample data.

You can also run `schema.sql` once against a new, empty SQLite database. It
includes the table definitions, foreign key, uniqueness and positive-value
constraints, and sample inserts; it does not drop any tables. The prepared
submission ZIP includes a fresh `expenses.db` containing only these samples.
Extract the whole ZIP before launching. It includes the source, Maven wrapper,
tests, schema, launcher, and this README; JDK 17+ and first-run internet access
are still required. CSV export (optional extra credit) is not implemented.

## Categories

- Enter a category name and, optionally, a monthly limit; choose **Add category**.
- Select a row to edit its name or limit, then choose **Save changes**.
- Leave the monthly limit blank to remove it. A supplied limit must be greater
  than zero; names must be nonblank and unique regardless of case.
- Use **Clear / new category** to start a new category.
- Choose **Delete category** to remove a selected category. Categories containing expenses
  cannot be deleted.

## Expenses

- Create at least one category in the Categories screen first.
- Enter a positive amount, a description, a date, and an existing category, then
  choose **Add expense**. The date starts as today; leaving it blank uses today.
- Select an expense to change any field, then choose **Save changes**. Use
  **Clear / new expense** to leave editing and start a new entry.
- **Delete expense** asks for confirmation. Cancel keeps the expense.
- The list starts newest first and shows dates, descriptions, category names, and
  amounts in dollars. Use the category filter to narrow the list or select
  **All categories** to show everything.
- The all-time total always covers every expense, regardless of the filter.
- Category changes refresh expense category choices and names. Successful expense
  changes refresh the list and totals. Invalid input shows a message without saving.

## Monthly summary

- Open **Monthly summary** and choose a month and year. It starts with the current month.
- Review the selected month's overall total and spending in every category,
  including categories with no spending that month.
- Categories with a limit show the amount spent, the limit, and whether spending
  is within, at, or over the limit. Over-limit rows show the dollar amount exceeded;
  the app still allows expenses beyond a limit.
- The expense table lists every expense for the selected month, newest first.
  The Expenses screen's category filter does not restrict this monthly view.
- Expense changes, category renames, and limit changes refresh the summary while
  keeping the selected month. Use **Refresh** to reload it manually.

## Test

```powershell
.\mvnw.cmd test
```

The database tests use temporary SQLite files and never change `expenses.db`.
They cover category and expense persistence, filtering and ordering, totals,
validation, category deletion restrictions, monthly boundaries and limits,
the standalone submission schema, and safe sample import/rollback.
Input parsing tests cover blank,
invalid, nonpositive, and nonfinite amounts as well as invalid calendar dates.

For a UI check, create two categories and several expenses on different dates;
edit every expense field, switch category filters, and cancel then confirm a
deletion. Rename a category and verify its new name appears in Expenses. Try a
blank description, letters/zero/negative values in the amount field, and an
invalid typed date. Close and reopen the app to confirm saved data persists.
In Monthly summary, switch across December/January and a month with no expenses;
verify the category totals, overall total, and over-limit amounts. Edit an expense
date or a category limit and confirm the selected month's summary updates.

## Workflow verification

Use a copy of the submission folder for checks that change data.

1. Launch the app. Confirm Home is shown and the native title bar and Close
   button are visible. Open each of the three screens and return Home.
2. In Categories, add an empty test category, rename it, set/change/remove its
   limit, and delete it. Try a blank name, a duplicate with different letter
   case, and a nonnumeric or nonpositive limit. Food cannot be deleted while it
   has expenses.
3. In Expenses, verify 12 newest-first sample rows and a $680.00 all-time total.
   Filter by Food and verify the total still covers all categories. Add a valid
   expense, edit its amount/date/description/category, then cancel a deletion
   and confirm another. Reject blank descriptions, invalid amounts/dates, and
   missing categories without changing saved rows. A blank date uses today.
4. In Monthly summary, compare November and December with the table above.
   December Food must say **Over by $37.50**, Gas **At limit**, and Books
   **No limit set**. Check January 2027 for zero spending and no expenses.
   Change an expense or category limit, then confirm the summary refreshes and
   keeps its selected month.
5. Save a change, close with the native Close button, relaunch, and verify the
   saved category, limit, and expense. Close again with **Home > Exit application**
   and confirm the launcher exits too.
