# Student Expense Tracker

A JavaFX and SQLite desktop project with Expenses, Categories, and Monthly summary tabs. Manage
spending categories and optional monthly limits, record and edit expenses, and
filter the expense list by category. Review each month's spending against category limits.

## Run

Install a JDK version 17 or later and set `JAVA_HOME` to that JDK. The project
targets Java 17 and uses JavaFX 21. Run from the project folder so `expenses.db`
is created and reused there.

Windows:

```powershell
.\mvnw.cmd clean javafx:run
```

macOS/Linux:

```sh
./mvnw clean javafx:run
```

Maven downloads dependencies on the first run. In IntelliJ, select a JDK 17 or
later for both the project SDK and Maven runner, then reload the Maven project.

## Categories

- Enter a category name and, optionally, a monthly limit; choose **Add category**.
- Select a row to edit its name or limit, then choose **Save changes**.
- Leave the monthly limit blank to remove it. A supplied limit must be greater
  than zero; names must be nonblank and unique regardless of case.
- Use **Clear / new category** to start a new category.
- Choose **Delete category** to remove a selected category. Categories containing expenses
  cannot be deleted.

## Expenses

- Create at least one category in the Categories tab first.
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
  The Expenses tab's category filter does not restrict this monthly view.
- Expense changes, category renames, and limit changes refresh the summary while
  keeping the selected month. Use **Refresh** to reload it manually.

## Test

```powershell
.\mvnw.cmd test
```

The database tests use temporary SQLite files and never change `expenses.db`.
They cover category and expense persistence, filtering and ordering, totals,
validation, category deletion restrictions, and monthly boundaries and limits.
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
