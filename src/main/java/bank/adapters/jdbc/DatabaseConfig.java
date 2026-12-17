package bank.adapters.jdbc;

import org.postgresql.ds.PGSimpleDataSource;
import javax.sql.DataSource;

public class DatabaseConfig{
    public static DataSource createDataSource(){
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setURL("jdbc:postgresql://localhost:5432/bank");
        dataSource.setUser("bank");
        dataSource.setPassword(System.getenv("BANK_DB_PASSWORD"));

        return dataSource;
    }
}
