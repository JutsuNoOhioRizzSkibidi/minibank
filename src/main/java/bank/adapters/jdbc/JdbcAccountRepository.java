package bank.adapters.jdbc;

import bank.domain.*;
import bank.ports.Repository;
import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class JdbcAccountRepository implements Repository<AccountNumber, BankAccount>{
    private final DataSource dataSource;
    public JdbcAccountRepository(DataSource dataSource){
        this.dataSource = dataSource;
    }
    @Override
    public BankAccount findById(AccountNumber number){
        String sql = """
            SELECT * FROM accounts
            WHERE account_number = ? AND closed = FALSE
            """;

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)){

            statement.setString(1, number.value());

            try (ResultSet result = statement.executeQuery()){
                if (result.next()){
                    return mapAccount(result);
                }
                return null;
            }
        }
        catch (SQLException e){
            throw new IllegalStateException("ошибка поиска счета", e);
        }
    }
    private BankAccount mapAccount(ResultSet result) throws SQLException{
        AccountNumber number = new AccountNumber(
                result.getString("account_number")
        );
        String owner = result.getString("owner");
        double balance = result.getBigDecimal("balance").doubleValue();

        AccountType type = AccountType.valueOf(
                result.getString("account_type")
        );

        return switch (type){
            case DEBIT -> new DebitAccount(number, owner, balance);

            case SAVINGS -> new SavingsAccount(
                    number, owner, balance,
                    result.getBigDecimal("minimum_balance").doubleValue()
            );

            case CREDIT -> {
                CreditAccount account = new CreditAccount(
                        number, owner, Math.max(balance, 0),
                        result.getBigDecimal("credit_limit").doubleValue()
                );
                if (balance < 0){
                    account.withdraw(-balance);
                }
                yield account;
            }
        };
    }
    @Override
    public List<BankAccount> findAll(){
        String sql = """
            SELECT * FROM accounts
            WHERE closed = FALSE
            ORDER BY account_number
            """;
        List<BankAccount> accounts = new ArrayList<>();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()){

            while (result.next()){
                accounts.add(mapAccount(result));
            }
            return accounts;
        }
        catch (SQLException e){
            throw new IllegalStateException("ошибка получения счетов", e);
        }
    }
    @Override
    public boolean existsById(AccountNumber number){
        return findById(number) != null;
    }
    @Override
    public int size(){
        return findAll().size();
    }
    @Override
    public void create(BankAccount account){
        String sql = """
            INSERT INTO accounts (
                account_number, owner, account_type,
                balance, minimum_balance, credit_limit
            )
            VALUES (?, ?, ?, ?, ?, ?)
            """;
        writeAccount(account, sql);
    }
    @Override
    public void save(BankAccount account){
        String sql = """
            INSERT INTO accounts (
                account_number, owner, account_type,
                balance, minimum_balance, credit_limit
            )
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (account_number)
            DO UPDATE SET
                owner = EXCLUDED.owner,
                account_type = EXCLUDED.account_type,
                balance = EXCLUDED.balance,
                minimum_balance = EXCLUDED.minimum_balance,
                credit_limit = EXCLUDED.credit_limit
            WHERE accounts.closed = FALSE
            """;
        writeAccount(account, sql);
    }
    private void writeAccount(BankAccount account, String sql){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)){

            statement.setString(1, account.getId().value());
            statement.setString(2, account.getOwner());
            statement.setBigDecimal(4, toMoney(account.getBalance()));

            statement.setNull(5, Types.NUMERIC);
            statement.setNull(6, Types.NUMERIC);

            if (account instanceof DebitAccount){
                statement.setString(3, "DEBIT");
            }
            else if (account instanceof SavingsAccount savings){
                statement.setString(3, "SAVINGS");
                statement.setBigDecimal(5, toMoney(savings.getMinimumBalance()));
            }
            else if (account instanceof CreditAccount credit){
                statement.setString(3, "CREDIT");
                statement.setBigDecimal(6, toMoney(credit.getCreditLimit()));
            }
            else{
                throw new IllegalArgumentException("неизвестный тип счета");
            }

            if (statement.executeUpdate() == 0){
                throw new IllegalStateException("счет закрыт");
            }
        }
        catch (SQLException e){
            if ("23505".equals(e.getSQLState())){
                throw new IllegalArgumentException("счет уже существует", e);
            }
            throw new IllegalStateException("ошибка сохранения счета", e);
        }
    }
    private BigDecimal toMoney(double amount){
        return BigDecimal.valueOf(amount)
                .setScale(2, RoundingMode.UNNECESSARY);
    }
    @Override
    public boolean deleteById(AccountNumber number){
        String sql = """
            UPDATE accounts
            SET closed = TRUE
            WHERE account_number = ? AND closed = FALSE
            """;

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)){

            statement.setString(1, number.value());

            return statement.executeUpdate() > 0;
        }
        catch (SQLException e){
            throw new IllegalStateException("ошибка закрытия счета", e);
        }
    }
    public BankAccount findByIdForUpdate(
            Connection connection, AccountNumber number
    ) throws SQLException{
        String sql = """
            SELECT * FROM accounts
            WHERE account_number = ? AND closed = FALSE
            FOR UPDATE
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, number.value());

            try (ResultSet result = statement.executeQuery()){
                if (result.next()){
                    return mapAccount(result);
                }
                return null;
            }
        }
    }
    public void updateBalance(
            Connection connection, BankAccount account
    ) throws SQLException{
        String sql = """
            UPDATE accounts
            SET balance = ?
            WHERE account_number = ? AND closed = FALSE
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setBigDecimal(1, toMoney(account.getBalance()));
            statement.setString(2, account.getId().value());
            if (statement.executeUpdate() != 1){
                throw new IllegalStateException("не удалось обновить баланс");
            }
        }
    }
}