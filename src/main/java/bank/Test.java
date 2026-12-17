package bank;

import bank.adapters.jdbc.DatabaseConfig;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class Test {
    public static void main(String[] args){
        DataSource dataSource = DatabaseConfig.createDataSource();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("SELECT 1");
             ResultSet resultSet = statement.executeQuery()){

            if (resultSet.next()){
                System.out.println("подключение успешно");
                System.out.println("результат: " + resultSet.getInt(1));
            }
        }
        catch (SQLException e){
            System.err.println("ошибка подключения к PostgreSQL");
            System.err.println(e.getMessage());
        }
    }
}
