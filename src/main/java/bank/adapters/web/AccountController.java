package bank.adapters.web;

import bank.application.BankService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;
import bank.adapters.web.dto.AccountResponse;
import bank.adapters.web.dto.CreateAccountRequest;
import bank.domain.BankAccount;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.net.URI;
import java.util.List;
import bank.domain.AccountNumber;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
@RequestMapping("/api/accounts")
public class AccountController{
    private final BankService bankService;
    public AccountController(BankService bankService){
        this.bankService = bankService;
    }
    @GetMapping("/count")
    public Map<String, Integer> count(){
        return Map.of("count", bankService.accountCount());
    }
    @PostMapping
    public ResponseEntity<AccountResponse> create(
            @Valid @RequestBody CreateAccountRequest request){
        BankAccount account = bankService.createAccount(
                request.owner(),
                request.accountType(),
                request.initialBalance()
        );
        AccountResponse response = AccountResponse.fromDomain(account);
        URI location = URI.create(
                "/api/accounts/" + account.getId().value()
        );
        return ResponseEntity.created(location).body(response);
    }
    @GetMapping
    public List<AccountResponse> findAll(){
        return bankService.sortedByNumber()
                .stream()
                .map(AccountResponse::fromDomain)
                .toList();
    }
    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> findById(
            @PathVariable("id") String id){
        if (!id.matches("\\d{10}")){
            return ResponseEntity.badRequest().build();
        }
        BankAccount account = bankService.findAccount(
                new AccountNumber(id)
        );
        if (account == null){
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(
                AccountResponse.fromDomain(account)
        );
    }
}