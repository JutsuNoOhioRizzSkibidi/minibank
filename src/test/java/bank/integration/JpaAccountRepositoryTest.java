package bank.integration;

import bank.adapters.jpa.JpaAccountRepository;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import bank.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

public class JpaAccountRepositoryTest {
    private DataSource dataSource;
    private JpaAccountRepository accounts;
    private static EntityManagerFactory factory;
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
    }
    @Test
    void accountCanBeCreatedAndFound(){
        AccountNumber number = new AccountNumber("1234567890");
        BankAccount account = new DebitAccount(
                number, "sanya", 1000
        );
        accounts.create(account);
        BankAccount found = accounts.findById(number);
        assertNotNull(found);
        assertEquals(number, found.getId());
        assertEquals("sanya", found.getOwner());
        assertEquals(1000, found.getBalance(), 0.01);
        assertTrue(found instanceof DebitAccount);
    }
    @Test
    void accountBalanceCanBeUpdated(){
        AccountNumber number = new AccountNumber("1234567890");
        BankAccount account = new DebitAccount(
                number, "sanya", 1000
        );
        accounts.create(account);
        account.deposit(500);
        accounts.save(account);
        BankAccount updated = accounts.findById(number);
        assertNotNull(updated);
        assertEquals(1500, updated.getBalance(), 0.01);
        assertEquals(1, accounts.size());
    }
    @Test
    void accountCanBeClosed(){
        AccountNumber number = new AccountNumber("1234567890");
        BankAccount account = new DebitAccount(
                number, "sanya", 0
        );
        accounts.create(account);
        assertTrue(accounts.deleteById(number));
        assertNull(accounts.findById(number));
        assertFalse(accounts.existsById(number));
        assertEquals(0, accounts.size());
    }
    @Test
    void duplicateAccountNumberIsRejected(){
        AccountNumber number = new AccountNumber("1234567890");
        accounts.create(new DebitAccount(number, "sanya", 1000));
        assertThrows(IllegalArgumentException.class, () ->
                accounts.create(new DebitAccount(number, "sanya1", 2000))
        );
        assertEquals(1, accounts.size());
        assertEquals(1000, accounts.findById(number).getBalance(), 0.01);
    }
    @Test
    void savingsAccountCanBeRestored(){
        AccountNumber number = new AccountNumber("1234567890");
        accounts.create(new SavingsAccount(number, "sanya", 2000, 500));
        BankAccount found = accounts.findById(number);
        assertNotNull(found);
        assertTrue(found instanceof SavingsAccount);
        SavingsAccount savings = (SavingsAccount) found;
        assertEquals(2000, savings.getBalance(), 0.01);
        assertEquals(500, savings.getMinimumBalance(), 0.01);
    }
    @Test
    void creditAccountCanBeRestored(){
        AccountNumber number = new AccountNumber("1234567890");
        accounts.create(new CreditAccount(number, "sanya", 1000, 5000));
        BankAccount found = accounts.findById(number);
        assertNotNull(found);
        assertTrue(found instanceof CreditAccount);
        CreditAccount credit = (CreditAccount) found;
        assertEquals(1000, credit.getBalance(), 0.01);
        assertEquals(5000, credit.getCreditLimit(), 0.01);
    }
    @Test
    void negativeCreditBalanceCanBeRestored(){
        AccountNumber number = new AccountNumber("1234567890");
        CreditAccount account = new CreditAccount(number, "sanya", 1000, 5000);
        account.withdraw(2000);
        accounts.create(account);
        BankAccount found = accounts.findById(number);
        assertNotNull(found);
        assertTrue(found instanceof CreditAccount);
        assertEquals(-1000, found.getBalance(), 0.01);
    }
    @Test
    void negativeDebitBalanceIsRejected() throws SQLException{
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()){
            SQLException exception = assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                        INSERT INTO accounts (
                            account_number, owner, account_type, balance
                        )
                        VALUES ('1234567890', 'sanya', 'DEBIT', -1000)
                        """));
            assertEquals("23514", exception.getSQLState());
            assertEquals(0, accounts.size());
        }
    }
}