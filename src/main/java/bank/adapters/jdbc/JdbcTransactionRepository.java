package bank.adapters.jdbc;

import bank.domain.AccountNumber;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class JdbcTransactionRepository{

    public void saveTransfer(
            Connection connection,
            AccountNumber from,
            AccountNumber to,
            double amount,
            double commission
    ) throws SQLException{
        String sql = """
                INSERT INTO transactions (
                    from_account, to_account, amount,
                    commission, transaction_type, status
                )
                VALUES (?, ?, ?, ?, 'TRANSFER', 'SUCCESS')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, from.value());
            statement.setString(2, to.value());
            statement.setBigDecimal(3, BigDecimal.valueOf(amount)
                    .setScale(2, RoundingMode.UNNECESSARY));
            statement.setBigDecimal(4, BigDecimal.valueOf(commission)
                    .setScale(2, RoundingMode.UNNECESSARY));
            statement.executeUpdate();
        }
    }
    public void saveDeposit(
            Connection connection,
            AccountNumber number,
            double amount
    ) throws SQLException{
        String sql = """
            INSERT INTO transactions (
                to_account, amount, commission,
                transaction_type, status
            )
            VALUES (?, ?, 0, 'DEPOSIT', 'SUCCESS')
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, number.value());
            statement.setBigDecimal(2, BigDecimal.valueOf(amount)
                    .setScale(2, RoundingMode.UNNECESSARY));
            statement.executeUpdate();
        }
    }
    public void saveWithdrawal(
            Connection connection,
            AccountNumber number,
            double amount
    ) throws SQLException{
        String sql = """
            INSERT INTO transactions (
                from_account, amount, commission,
                transaction_type, status
            )
            VALUES (?, ?, 0, 'WITHDRAWAL', 'SUCCESS')
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, number.value());
            statement.setBigDecimal(2, BigDecimal.valueOf(amount)
                    .setScale(2, RoundingMode.UNNECESSARY));

            statement.executeUpdate();
        }
    }
}