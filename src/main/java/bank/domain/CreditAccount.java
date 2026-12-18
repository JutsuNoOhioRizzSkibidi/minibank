package bank.domain;

public class CreditAccount extends BankAccount {
    private final double creditLimit;
    public CreditAccount(
            AccountNumber number,
            String owner,
            double initialBalance,
            double creditLimit){
        super (number, owner, initialBalance);
        if (creditLimit < 0){
            throw new IllegalArgumentException("Кредитный лимит не может быть отриц");
        }
        this.creditLimit = creditLimit;
    }
    public double getCreditLimit(){
        return creditLimit;
    }
    @Override
    public void withdraw(double amount) {
        withdrawKeepMin(amount, -creditLimit);
    }
}
