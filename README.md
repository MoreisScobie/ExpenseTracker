# Student Expense Tracker

A JavaFX and SQLite desktop project. The Categories screen supports creating,
renaming, and deleting spending categories and setting or removing monthly limits.
Expense entry and monthly summary screens are still to be implemented.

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

- Enter a category name and, optionally, a monthly limit; choose **Add Category**.
- Select a row to edit its name or limit, then choose **Save Changes**.
- Leave the monthly limit blank to remove it. A supplied limit must be greater
  than zero; names must be nonblank and unique regardless of case.
- Use **Clear** to start a new category.
- Choose **Delete** to remove a selected category. Categories containing expenses
  cannot be deleted.

## Test

```powershell
.\mvnw.cmd test
```

The database tests use temporary SQLite files and never change `expenses.db`.
For a UI check, create a category, rename it, set/change/clear its limit, and
restart the app to confirm the changes persist. Also try a duplicate name,
an empty name, a nonnumeric limit, zero, and a negative limit.
