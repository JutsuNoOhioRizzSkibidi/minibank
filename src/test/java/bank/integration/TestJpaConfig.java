package bank.integration;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.HashMap;
import java.util.Map;

public class TestJpaConfig{
    public static EntityManagerFactory createEntityManagerFactory(){
        Map<String, Object> properties = new HashMap<>();
        properties.put(
                "jakarta.persistence.nonJtaDataSource",
                TestDatabaseConfig.createDataSource()
        );
        properties.put("hibernate.hbm2ddl.auto", "validate");
        properties.put("hibernate.show_sql", "false");
        return Persistence.createEntityManagerFactory(
                "bankPU", properties
        );
    }
}