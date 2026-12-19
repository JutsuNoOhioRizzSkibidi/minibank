package bank.adapters.web;

import bank.application.BankService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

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
}