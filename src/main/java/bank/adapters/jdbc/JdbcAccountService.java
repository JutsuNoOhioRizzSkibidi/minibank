package bank.adapters.jdbc;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public class JdbcAccountService{
    private final DataSource dataSource;
    private final JdbcAccountRepository accounts;
    private final JdbcTransactionRepository transactions;
    public JdbcAccountService(DataSource dataSource,
                              JdbcAccountRepository accounts,
                              JdbcTransactionRepository transactions){
        this.dataSource = dataSource;
        this.accounts = accounts;
        this.transactions = transactions;
    }
    private void changeBalance(AccountNumber number,
                               double amount,
                               boolean deposit){
        if (!Double.isFinite(amount) || amount <= 0){
            throw new IllegalArgumentException("сумма должна быть положительной");
        }
        try (Connection connection = dataSource.getConnection()){
            connection.setAutoCommit(false);
            try{
                BankAccount account =
                        accounts.findByIdForUpdate(connection, number);
                if (account == null){
                    throw new IllegalArgumentException("счет не найден");
                }
                if (deposit){
                    account.deposit(amount);
                    accounts.updateBalance(connection, account);
                    transactions.saveDeposit(connection, number, amount);
                }
                else{
                    account.withdraw(amount);
                    accounts.updateBalance(connection, account);
                    transactions.saveWithdrawal(connection, number, amount);
                }
                connection.commit();
            }
            catch (SQLException | RuntimeException e){
                try{
                    connection.rollback();
                }
                catch (SQLException rollbackError){
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        }
        catch (SQLException e){
            throw new IllegalStateException("ошибка изменения баланса", e);
        }
    }
    public void deposit(AccountNumber number, double amount){
        changeBalance(number, amount, true);
    }
    public void withdraw(AccountNumber number, double amount){
        changeBalance(number, amount, false);
    }
}