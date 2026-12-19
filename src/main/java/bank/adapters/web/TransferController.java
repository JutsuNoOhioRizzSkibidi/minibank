package bank.adapters.web;

import bank.adapters.jpa.SpringTransferService;
import bank.adapters.web.dto.TransferRequest;
import bank.domain.AccountNumber;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/transfers")
public class TransferController{
    private final SpringTransferService transferService;
    public TransferController(SpringTransferService transferService){
        this.transferService = transferService;
    }
    @PostMapping
    public ResponseEntity<Map<String, String>> transfer(
            @Valid @RequestBody TransferRequest request){
        transferService.transfer(
                new AccountNumber(request.fromId()),
                new AccountNumber(request.toId()),
                request.amount()
        );
        return ResponseEntity.ok(Map.of("status", "SUCCESS"));
    }
}