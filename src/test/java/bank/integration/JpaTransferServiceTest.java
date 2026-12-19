package bank.integration;

import bank.adapters.jpa.JpaAccountRepository;
import bank.adapters.jpa.JpaTransferService;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import bank.domain.AccountNumber;
import bank.domain.DebitAccount;
import bank.domain.InsufficientFundsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

public class JpaTransferServiceTest {
    private DataSource dataSource;
    private JpaAccountRepository accounts;
    private JpaTransferService transferService;
    private static EntityManagerFactory factory;
    private final AccountNumber first = new AccountNumber("1234567890");
    private final AccountNumber second = new AccountNumber("1234567891");
    @BeforeAll
    static void createFactory(){
        factory = TestJpaConfig.createEntityManagerFactory();
    }
    @AfterAll
    static void closeFactory(){
        if (factory != null){
            factory.close();
        }
    }
    @BeforeEach
    void setUp() throws SQLException{
        dataSource = TestDatabaseConfig.createDataSource();
        accounts = new JpaAccountRepository(factory);
        transferService = new JpaTransferService(
                factory, accounts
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
    @Test
    void rollbackAfterArtificialError() throws SQLException{
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()){
            try (ResultSet result = statement.executeQuery(
                    "SELECT current_database()"
            )){
                if (!result.next() || !"bank_test".equals(result.getString(1))){
                    throw new IllegalStateException("подключена не тестовая база");
                }
            }
            statement.execute("""
                CREATE OR REPLACE FUNCTION test_transfer_error()
                RETURNS TRIGGER AS $$
                BEGIN
                    RAISE EXCEPTION 'искусственная ошибка'
                    USING ERRCODE = 'P5001';
                END;
                $$ LANGUAGE plpgsql
                """);
            try{
                statement.execute("""
                    CREATE CONSTRAINT TRIGGER test_rollback
                    AFTER INSERT ON public.transactions
                    DEFERRABLE INITIALLY DEFERRED
                    FOR EACH ROW
                    EXECUTE FUNCTION test_transfer_error()
                    """);
                RuntimeException exception = assertThrows(
                        RuntimeException.class,
                        () -> transferService.transfer(first, second, 100)
                );
                Throwable cause = exception;

                while (cause != null && !(cause instanceof SQLException)){
                    cause = cause.getCause();
                }
                assertNotNull(cause);
                assertEquals("P5001", ((SQLException) cause).getSQLState());
                assertEquals(1000, accounts.findById(first).getBalance(), 0.01);
                assertEquals(500, accounts.findById(second).getBalance(), 0.01);
                assertEquals(0, transactionCount());
            }
            finally{
                statement.execute("""
                    DROP TRIGGER IF EXISTS test_rollback
                    ON public.transactions
                    """);

                statement.execute("""
                    DROP FUNCTION IF EXISTS test_transfer_error()
                    """);
            }
        }
    }
}