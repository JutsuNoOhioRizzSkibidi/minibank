package bank.adapters.jpa;

import bank.adapters.jdbc.DatabaseConfig;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.HashMap;
import java.util.Map;

public class JpaConfig{
    public static EntityManagerFactory createEntityManagerFactory(){
        Map<String, Object> properties = new HashMap<>();
        properties.put(
                "jakarta.persistence.nonJtaDataSource",
                DatabaseConfig.createDataSource()
        );
        return Persistence.createEntityManagerFactory(
                "bankPU", properties
        );
    }
}