ALTER TABLE users ALTER COLUMN chip_balance SET DEFAULT 1000;

UPDATE users SET chip_balance = 1000 WHERE chip_balance = 0;
