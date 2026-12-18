package bank.adapters.jdbc;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public class JdbcTransferService{
    private final DataSource dataSource;
    private final JdbcAccountRepository accounts;
    private final JdbcTransactionRepository transactions;
    public JdbcTransferService(DataSource dataSource,
                               JdbcAccountRepository accounts,
                               JdbcTransactionRepository transactions){
        this.dataSource = dataSource;
        this.accounts = accounts;
        this.transactions = transactions;
    }
    public void transfer(AccountNumber from, AccountNumber to, double amount){
        if (!Double.isFinite(amount) || amount <= 0){
            throw new IllegalArgumentException("сумма должна быть положительной");
        }
        if (from.equals(to)){
            throw new IllegalArgumentException("нельзя переводить самому себе");
        }
        try (Connection connection = dataSource.getConnection()){
            connection.setAutoCommit(false);
            try{
                BankAccount sender;
                BankAccount receiver;

                if (from.value().compareTo(to.value()) < 0){
                    sender = accounts.findByIdForUpdate(connection, from);
                    receiver = accounts.findByIdForUpdate(connection, to);
                }
                else{
                    receiver = accounts.findByIdForUpdate(connection, to);
                    sender = accounts.findByIdForUpdate(connection, from);
                }

                if (sender == null){
                    throw new IllegalArgumentException("счет отправителя не найден");
                }

                if (receiver == null){
                    throw new IllegalArgumentException("счет получателя не найден");
                }
                sender.withdraw(amount);
                accounts.updateBalance(connection, sender);
                receiver.deposit(amount);
                accounts.updateBalance(connection, receiver);
                transactions.saveTransfer(connection, from, to, amount, 0);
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
            throw new IllegalStateException("ошибка перевода через JDBC", e);
        }
    }
}