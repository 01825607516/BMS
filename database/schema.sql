CREATE DATABASE IF NOT EXISTS budget_manager CHARACTER SET utf8mb4;
USE budget_manager;

CREATE TABLE IF NOT EXISTS users (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(200) NOT NULL);

CREATE TABLE IF NOT EXISTS wallets (
  wallet_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  name VARCHAR(100) NOT NULL,
  type ENUM('Cash','Bank','Mobile Banking') NOT NULL,
  balance DECIMAL(14,2) NOT NULL DEFAULT 0,
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE);

CREATE TABLE IF NOT EXISTS categories (
  category_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NULL,
  name VARCHAR(100) NOT NULL,
  type ENUM('income','expense') NOT NULL,
  budget_group ENUM('Needs','Wants','Savings') NULL,
  icon VARCHAR(16),
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE);

CREATE TABLE IF NOT EXISTS budgets (
  budget_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  timeframe VARCHAR(10) NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  income DECIMAL(14,2) NOT NULL,
  needs_pct INT NOT NULL, wants_pct INT NOT NULL, savings_pct INT NOT NULL,
  status ENUM('active','archived') NOT NULL DEFAULT 'active',
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE);

CREATE TABLE IF NOT EXISTS transactions (
  transaction_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  wallet_id INT NOT NULL,
  category_id INT NULL,
  budget_id INT NULL,
  type ENUM('income','expense') NOT NULL,
  amount DECIMAL(14,2) NOT NULL,
  date DATE NOT NULL,
  note VARCHAR(255),
  is_opening BOOLEAN NOT NULL DEFAULT FALSE,
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
  FOREIGN KEY (wallet_id) REFERENCES wallets(wallet_id) ON DELETE CASCADE,
  FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE SET NULL,
  FOREIGN KEY (budget_id) REFERENCES budgets(budget_id) ON DELETE SET NULL);

CREATE TABLE IF NOT EXISTS wallet_transfers (
  transfer_id INT AUTO_INCREMENT PRIMARY KEY,
  from_wallet_id INT NULL,
  to_wallet_id INT NULL,
  amount DECIMAL(14,2) NOT NULL,
  fee DECIMAL(14,2) NOT NULL DEFAULT 0,
  date DATE NOT NULL,
  note VARCHAR(255),
  FOREIGN KEY (from_wallet_id) REFERENCES wallets(wallet_id) ON DELETE SET NULL,
  FOREIGN KEY (to_wallet_id) REFERENCES wallets(wallet_id) ON DELETE SET NULL);

CREATE TABLE IF NOT EXISTS savings_goals (
  goal_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  name VARCHAR(100) NOT NULL,
  target_amount DECIMAL(14,2) NOT NULL,
  current_amount DECIMAL(14,2) NOT NULL DEFAULT 0,
  deadline DATE NULL,
  status ENUM('active','completed') NOT NULL DEFAULT 'active',
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE);

CREATE TABLE IF NOT EXISTS goal_contributions (
  contribution_id INT AUTO_INCREMENT PRIMARY KEY,
  goal_id INT NOT NULL,
  wallet_id INT NULL,
  transaction_id INT NULL,
  amount DECIMAL(14,2) NOT NULL,
  date DATE NOT NULL,
  FOREIGN KEY (goal_id) REFERENCES savings_goals(goal_id) ON DELETE CASCADE,
  FOREIGN KEY (wallet_id) REFERENCES wallets(wallet_id) ON DELETE SET NULL,
  FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE SET NULL);

CREATE TABLE IF NOT EXISTS recurring_expenses (
  recurring_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  wallet_id INT NOT NULL,
  category_id INT NULL,
  title VARCHAR(100) NOT NULL,
  amount DECIMAL(14,2) NOT NULL,
  frequency ENUM('weekly','monthly') NOT NULL,
  next_due_date DATE NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
  FOREIGN KEY (wallet_id) REFERENCES wallets(wallet_id) ON DELETE CASCADE,
  FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE SET NULL);

INSERT INTO categories (user_id,name,type,budget_group,icon)
SELECT NULL, d.n, d.t, d.g, d.i FROM (
  SELECT 'Rent / Housing' n,'expense' t,'Needs' g,'🏠' i UNION ALL
  SELECT 'Groceries','expense','Needs','🛒' UNION ALL
  SELECT 'Utility Bills','expense','Needs','💡' UNION ALL
  SELECT 'Transport','expense','Needs','🚌' UNION ALL
  SELECT 'Dining Out','expense','Wants','🍽' UNION ALL
  SELECT 'Entertainment','expense','Wants','🎬' UNION ALL
  SELECT 'Shopping','expense','Wants','🛍' UNION ALL
  SELECT 'Savings Transfer','expense','Savings','🐷' UNION ALL
  SELECT 'Emergency Fund','expense','Savings','🚨' UNION ALL
  SELECT 'Salary','income',NULL,'💵' UNION ALL
  SELECT 'Freelance Income','income',NULL,'💻') d
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE user_id IS NULL);
