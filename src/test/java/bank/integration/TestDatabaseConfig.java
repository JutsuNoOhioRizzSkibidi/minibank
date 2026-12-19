package bank.integration;

import org.postgresql.ds.PGSimpleDataSource;
import javax.sql.DataSource;

public class TestDatabaseConfig{
    public static DataSource createDataSource(){
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setURL("jdbc:postgresql://localhost:5432/bank_test");
        dataSource.setUser("bank");
        dataSource.setPassword(System.getenv("BANK_DB_PASSWORD"));

        return dataSource;
    }
}