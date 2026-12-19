package bank;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.postgresql.ds.PGSimpleDataSource;
import java.util.HashMap;
import java.util.Map;

public class HibernateSchemaTest{
    public static void main(String[] args){
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setURL("jdbc:postgresql://localhost:5432/bank_hibernate");
        dataSource.setUser("bank");
        dataSource.setPassword(System.getenv("BANK_DB_PASSWORD"));
        Map<String, Object> properties = new HashMap<>();
        properties.put("jakarta.persistence.nonJtaDataSource", dataSource);
        properties.put("hibernate.hbm2ddl.auto", "create");
        properties.put("hibernate.show_sql", "true");
        properties.put("hibernate.format_sql", "true");
        try (EntityManagerFactory factory =
                     Persistence.createEntityManagerFactory(
                             "bankPU", properties
                     )){

            System.out.println("схема Hibernate успешно создана");
        }
    }
}