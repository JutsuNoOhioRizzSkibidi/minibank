package bank.integration;

import bank.adapters.jdbc.*;
import bank.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

public class JdbcTransferServiceTest{
    private DataSource dataSource;
    private JdbcAccountRepository accounts;
    private JdbcTransactionRepository transactions;
    private JdbcTransferService transferService;
    private final AccountNumber first = new AccountNumber("1234567890");
    private final AccountNumber second = new AccountNumber("1234567891");
    @BeforeEach
    void setUp() throws SQLException{
        dataSource = TestDatabaseConfig.createDataSource();
        accounts = new JdbcAccountRepository(dataSource);
        transactions = new JdbcTransactionRepository();
        transferService = new JdbcTransferService(
                dataSource, accounts, transactions
        );
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()){
            try (ResultSet result = statement.executeQuery(
                    "SELECT current_database()"
            )){
                if (!result.next() || !"bank_test".equals(result.getString(1))){
                    throw new IllegalStateException("подключена не тестовая база");
                }
            }
            statement.executeUpdate(
                    "TRUNCATE TABLE public.transactions, public.accounts RESTART IDENTITY"
            );
        }
        accounts.create(new DebitAccount(first, "sanya", 1000));
        accounts.create(new DebitAccount(second, "sanya1", 500));
    }
    private int transactionCount() throws SQLException{
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT COUNT(*) FROM transactions"
             )){
            result.next();
            return result.getInt(1);
        }
    }
    @Test
    void successfulTransfer() throws SQLException{
        transferService.transfer(first, second, 100);
        assertEquals(900, accounts.findById(first).getBalance(), 0.01);
        assertEquals(600, accounts.findById(second).getBalance(), 0.01);
        assertEquals(1, transactionCount());
    }
    @Test
    void insufficientFundsTransfer() throws SQLException{
        assertThrows(InsufficientFundsException.class, () ->
                transferService.transfer(first, second, 1100));
        assertEquals(1000, accounts.findById(first).getBalance(), 0.01);
        assertEquals(500, accounts.findById(second).getBalance(), 0.01);
        assertEquals(0, transactionCount());
    }
    @Test
    void transferToMissingAccount() throws SQLException{
        AccountNumber missing = new AccountNumber("1234567899");
        assertThrows(IllegalArgumentException.class, () ->
                transferService.transfer(first, missing, 100)
        );
        assertEquals(1000, accounts.findById(first).getBalance(), 0.01);
        assertEquals(500, accounts.findById(second).getBalance(), 0.01);
        assertEquals(0, transactionCount());
    }
    @Test
    void transferToYourself() throws SQLException{
        assertThrows(IllegalArgumentException.class, () ->
                transferService.transfer(first, first, 100)
        );
        assertEquals(1000, accounts.findById(first).getBalance(), 0.01);
        assertEquals(500, accounts.findById(second).getBalance(), 0.01);
        assertEquals(0, transactionCount());
    }
    @Test
    void negativeTransferAmount() throws SQLException{
        assertThrows(IllegalArgumentException.class, () ->
                transferService.transfer(first, second, -100)
        );
        assertEquals(1000, accounts.findById(first).getBalance(), 0.01);
        assertEquals(500, accounts.findById(second).getBalance(), 0.01);
        assertEquals(0, transactionCount());
    }
    @Test
    void rollbackAfterArtificialError() throws SQLException{
        JdbcTransactionRepository brokenTransactions =
                new JdbcTransactionRepository(){
                    @Override
                    public void saveTransfer(
                            Connection connection,
                            AccountNumber from,
                            AccountNumber to,
                            double amount,
                            double commission
                    ) throws SQLException{

                        super.saveTransfer(
                                connection, from, to, amount, commission
                        );

                        throw new IllegalStateException("искусственная ошибка");
                    }
                };
        JdbcTransferService brokenTransferService =
                new JdbcTransferService(
                        dataSource, accounts, brokenTransactions
                );
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> brokenTransferService.transfer(first, second, 100)
        );
        assertEquals("искусственная ошибка", exception.getMessage());
        assertEquals(1000, accounts.findById(first).getBalance(), 0.01);
        assertEquals(500, accounts.findById(second).getBalance(), 0.01);
        assertEquals(0, transactionCount());
    }
    @Test
    void transferIsSavedInJournal() throws SQLException{
        transferService.transfer(first, second, 100);
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT * FROM transactions"
             )){
            assertTrue(result.next());
            assertEquals(first.value(), result.getString("from_account"));
            assertEquals(second.value(), result.getString("to_account"));
            assertEquals(100, result.getDouble("amount"), 0.01);
            assertEquals(0, result.getDouble("commission"), 0.01);
            assertEquals("TRANSFER", result.getString("transaction_type"));
            assertEquals("SUCCESS", result.getString("status"));
            assertNotNull(result.getObject("created_at"));
            assertFalse(result.next());
        }
    }
}