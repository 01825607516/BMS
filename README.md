# Personal Budget Manager (JavaFX + MySQL)

## Lagbe
JDK 17+, MySQL 8, IntelliJ IDEA (Maven shoho). Prothom build e internet lagbe.

## Chalano
1. MySQL Workbench e `database/schema.sql` pura run koro.
2. `src/main/resources/db.properties` e nijer MySQL user/password dao.
3. IntelliJ diye folder ta Open koro, Maven load howa porjonto wait koro.
4. Maven panel theke `javafx:run` (ba terminal e `mvn javafx:run`).
5. App e Register kore shuru koro.

## Demo data
Schema setup and database configuration er por sample account/data seed korte PowerShell e run koro:

```powershell
mvn '-Dexec.mainClass=budget.DatabaseSeeder' org.codehaus.mojo:exec-maven-plugin:3.5.0:java
```

Demo login: `demo@budget.local` / `demo1234`. Seeder abar chalale existing demo data duplicate korbe na.

Test: `mvn test`

## Structure
- `model`: data
- `dao`: JDBC query ar transaction (commit/rollback)
- `ui`: JavaFX screen
- `util`: budget rule ar password hashing

## Documentation er sathe parthokko
- `transactions.is_opening`: opening balance jeno income e na gone.
- `goal_contributions.transaction_id`: contribution delete korle goal o thik hoy.
- Wallet balance minus hoye jabe emon expense/delete app reject kore.
