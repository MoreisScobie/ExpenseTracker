-- Submission sample data for a new, empty SQLite database.
-- Run once on an empty database, or use the app's --sample-data option.
-- The app checks for existing categories/expenses and leaves them unchanged.
-- 3 categories, 2 limits, and 12 expenses across November and December 2026.
-- November: Food 182.40, Gas 85.00, Books 32.60, overall 300.00.
-- December: Food 237.50 (37.50 over), Gas 100.00 (at limit), Books 42.50,
-- overall 380.00. All-time total: 680.00.
-- Keep this simple script free of semicolons inside SQL strings or triggers:
-- SampleData reads the statements between semicolon separators.

PRAGMA foreign_keys = ON;
BEGIN TRANSACTION;

CREATE TABLE IF NOT EXISTS categories (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE COLLATE NOCASE,
    monthly_limit REAL CHECK (monthly_limit IS NULL OR monthly_limit > 0)
);

CREATE TABLE IF NOT EXISTS expenses (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    amount REAL NOT NULL CHECK (amount > 0),
    date TEXT NOT NULL,
    description TEXT NOT NULL,
    category_id INTEGER NOT NULL,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT
);

INSERT INTO categories (name, monthly_limit) VALUES
    ('Food', 200.00),
    ('Gas', 100.00),
    ('Books', NULL);

INSERT INTO expenses (amount, date, description, category_id) VALUES
    (55.25, '2026-11-02', 'Weekly groceries', (SELECT id FROM categories WHERE name = 'Food')),
    (45.00, '2026-11-06', 'Fuel', (SELECT id FROM categories WHERE name = 'Gas')),
    (32.60, '2026-11-12', 'Course reader', (SELECT id FROM categories WHERE name = 'Books')),
    (68.75, '2026-11-18', 'Pantry groceries', (SELECT id FROM categories WHERE name = 'Food')),
    (40.00, '2026-11-21', 'Fuel', (SELECT id FROM categories WHERE name = 'Gas')),
    (58.40, '2026-11-28', 'Campus meals', (SELECT id FROM categories WHERE name = 'Food')),
    (82.40, '2026-12-01', 'Weekly groceries', (SELECT id FROM categories WHERE name = 'Food')),
    (50.00, '2026-12-02', 'Fuel', (SELECT id FROM categories WHERE name = 'Gas')),
    (42.50, '2026-12-03', 'Java workbook', (SELECT id FROM categories WHERE name = 'Books')),
    (95.10, '2026-12-04', 'Pantry restock', (SELECT id FROM categories WHERE name = 'Food')),
    (50.00, '2026-12-05', 'Fuel', (SELECT id FROM categories WHERE name = 'Gas')),
    (60.00, '2026-12-06', 'Group dinner', (SELECT id FROM categories WHERE name = 'Food'));

COMMIT;
