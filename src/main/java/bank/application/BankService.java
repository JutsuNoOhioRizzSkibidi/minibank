package bank.application;

import bank.CollectionFunctions;
import bank.ports.Repository;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CreditAccount;
import bank.domain.DebitAccount;
import bank.domain.AccountFactory;
import bank.domain.AccountType;
import bank.domain.DefaultAccountFactory;
import java.util.List;
import java.util.function.Predicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalDouble;
import java.math.BigDecimal;

public class BankService {
    private final Repository<AccountNumber, BankAccount> accounts;
    private final TransferService transferService;
    private final BlockedAccountRegistry blockedAccounts;
    private final AccountFactory accountFactory;
    private final AccountNumberGenerator numberGenerator;
    public BankService(Repository<AccountNumber, BankAccount> accounts,
                       TransferService transferService,
                       BlockedAccountRegistry blockedAccounts){
        this(accounts, transferService, blockedAccounts,
                new DefaultAccountFactory(),
                new AccountNumberGenerator());
    }
    public BankService(Repository<AccountNumber, BankAccount> accounts,
                       TransferService transferService,
                       BlockedAccountRegistry blockedAccounts,
                       AccountFactory accountFactory,
                       AccountNumberGenerator numberGenerator){
        this.accounts = accounts;
        this.transferService = transferService;
        this.blockedAccounts = blockedAccounts;
        this.accountFactory = accountFactory;
        this.numberGenerator = numberGenerator;
    }
    public void openAccount(BankAccount account){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть нулл");
        }
        accounts.save(account);
    }
    public BankAccount createAccount(
            String owner,
            AccountType accountType,
            BigDecimal initialBalance){
        if (owner == null || owner.isBlank()){
            throw new IllegalArgumentException("имя владельца не может быть пустым");
        }
        if (accountType == null){
            throw new IllegalArgumentException("тип счета обязателен");
        }
        if (initialBalance == null || initialBalance.signum() < 0){
            throw new IllegalArgumentException("некорректный начальный баланс");
        }
        AccountNumber number = numberGenerator.generate();
        while (accounts.existsById(number)){
            number = numberGenerator.generate();
        }
        BankAccount account = accountFactory.create(
                accountType,
                number,
                owner.trim(),
                initialBalance.doubleValue()
        );
        accounts.create(account);
        return account;
    }
    public BankAccount findAccount(AccountNumber number){
        return accounts.findById(number);
    }
    public boolean closeAccount(AccountNumber number){
        return accounts.deleteById(number);
    }
    public int accountCount(){
        return accounts.size();
    }
    public void transfer(
            AccountNumber fromNumber, AccountNumber toNumber, double amount
    ){
        BankAccount from = accounts.findById(fromNumber);
        BankAccount to = accounts.findById(toNumber);
        if(from == null){
            throw new IllegalArgumentException("счет отправителя не найден");
        }
        if (to == null){
            throw new IllegalArgumentException("счет получателя не найден");
        }
        transferService.transfer(from, to, amount);
    }
    public List<BankAccount> findAccounts(Predicate<? super BankAccount> condition){
        return CollectionFunctions.filter(
                accounts.findAll(),
                condition
        );
    }
    public List<BankAccount> sortedAccounts(
            Comparator<? super BankAccount> comparator){
        List<BankAccount> result =
                new ArrayList<>(accounts.findAll());
        result.sort(comparator);
        return result;
    }
    public List<BankAccount> findRichAccounts(double minBalance){
        return accounts.findAll().stream().filter(account -> account.getBalance() >= minBalance).toList();
    }
    public List<BankAccount> findDebitAccounts(){
        return accounts.findAll().stream().filter(DebitAccount.class::isInstance).toList();
    }
    public List<BankAccount> findAccountsByOwner(String owner) {
        return accounts.findAll().stream().filter(account ->
                java.util.Objects.equals(account.getOwner(), owner)).toList();
    }
    private AccountSummary toSummary(BankAccount account){
        return new AccountSummary(
                account.getId(),
                account.getClass().getSimpleName(),
                account.getBalance()
        );
    }
    public List<AccountSummary> getAccountSummaries(){
        return accounts.findAll().stream().map(this::toSummary).toList();
    }
    public List<BankAccount> richestFirst(){
        return accounts.findAll().stream().sorted(Comparator
                .comparingDouble(BankAccount::getBalance).reversed()).toList();
    }
    public List<BankAccount> sortedByNumber(){
        return accounts.findAll().stream()
                .sorted(Comparator.comparing(
                        account -> account.getId().value())
                ).toList();
    }
    public List<BankAccount> sortedByTypeThenBalance(){
        return accounts.findAll().stream()
                .sorted(Comparator.comparing((BankAccount account) ->
                        account.getClass().getSimpleName())
                        .thenComparingDouble(BankAccount::getBalance)).toList();
    }
    public List<BankAccount> sortedByOwnerThenNumber(){
        return accounts.findAll().stream().sorted(Comparator.comparing(BankAccount::getOwner)
                .thenComparing(account -> account.getId().value())).toList();
    }
    public boolean hasBlockedAccounts(){
        return accounts.findAll().stream().anyMatch(account ->
                blockedAccounts.isBlocked(account.getId()));
    }
    public boolean allAccountsPositive(){
        return accounts.findAll().stream().allMatch(account -> account.getBalance() > 0);
    }
    public boolean noCreditAccounts(){
        return accounts.findAll().stream().noneMatch(CreditAccount.class::isInstance);
    }
    public Optional<BankAccount> findFirstRichAccount(double minBalance){
        return accounts.findAll().stream().filter(account -> account.getBalance() >= minBalance).findFirst();
    }
    public double totalBalance(){
        return accounts.findAll().stream()
                .mapToDouble(BankAccount::getBalance).sum();
    }
    public OptionalDouble avgBalance(){
        return accounts.findAll().stream()
                .mapToDouble(BankAccount::getBalance).average();
    }
    public Optional<BankAccount> richestAccount(){
        return accounts.findAll().stream()
                .max(Comparator.comparingDouble(BankAccount::getBalance));
    }
}
