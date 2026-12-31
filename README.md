 # Personal Budget Manager (JavaFX + MySQL)

## Requirements
- JDK 17 or later
- Apache Maven
- MySQL 8, or MariaDB (included with XAMPP)
- VS Code (with Extension Pack for Java) or IntelliJ IDEA
- An internet connection for the first build

## How to Run
1. Start your MySQL or MariaDB server.
2. Run the whole `database/schema.sql` script using MySQL Workbench, or import it through phpMyAdmin.
3. Enter your database username and password in `src/main/resources/db.properties`.
4. Open the project folder in your IDE and wait for Maven to load.
5. Run `mvn javafx:run` in the terminal.
6. Register a new account, or use the demo account below.

## Demo Data
After setting up the schema and database configuration, run this command in PowerShell to add a sample account and data:

    mvn '-Dexec.mainClass=budget.DatabaseSeeder' org.codehaus.mojo:exec-maven-plugin:3.5.0:java

Demo login: `demo@budget.local` / `demo1234`

Running the seeder again does not duplicate the existing demo data.

## Testing
    mvn test

## Project Structure
- `model`: data classes
- `dao`: JDBC queries and transactions (commit/rollback)
- `db`: database connection
- `ui`: JavaFX screens
- `util`: budget rules and password hashing

## Additions to the Documented Design
- `transactions.is_opening`: keeps opening balances from being counted as income.
- `goal_contributions.transaction_id`: deleting a contribution also updates the savings goal.
- The app rejects any expense or deletion that would make a wallet balance negative.
