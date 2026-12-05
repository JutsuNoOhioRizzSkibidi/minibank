package bank.application;

public record TransferResult(
        long requestId,
        TransferStatus status,
        String message,
        boolean overloaded
){
    public TransferResult(long requestId,
                          TransferStatus status,
                          String message){
        this(requestId, status, message, false);
    }
}