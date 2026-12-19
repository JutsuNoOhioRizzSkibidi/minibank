package bank.adapters.jpa;

import bank.application.AccountNumberGenerator;
import bank.domain.AccountNumber;
import org.springframework.jdbc.core.JdbcTemplate;

public class PostgresAccountNumberGenerator extends AccountNumberGenerator{
    private final JdbcTemplate jdbcTemplate;
    public PostgresAccountNumberGenerator(JdbcTemplate jdbcTemplate){
        this.jdbcTemplate = jdbcTemplate;
    }
    @Override
    public AccountNumber generate(){
        Long number = jdbcTemplate.queryForObject(
                "SELECT nextval('account_number_seq')",
                Long.class
        );

        return new AccountNumber(String.format("%010d", number));
    }
}