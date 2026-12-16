package com.example.banking.transfer.transfer;

import com.example.banking.transfer.account.AccountForTransfer;
import com.example.banking.transfer.account.AccountRepository;
import com.example.banking.transfer.outbox.OutboxRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import com.example.banking.transfer.risk.RiskClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class TransferService {
    private static final BigDecimal MAX_BALANCE =
            new BigDecimal("9999999999999999.99");

    private final TransferRepository transferRepository;
    private final AccountRepository accountRepository;
    private final OutboxRepository outboxRepository;

    private final RiskClient riskClient;
    private final TransactionTemplate transactionTemplate;

    public TransferService(TransferRepository transferRepository,
                           AccountRepository accountRepository,
                           RiskClient riskClient,
                           PlatformTransactionManager transactionManager,
                           OutboxRepository outboxRepository) {
        this.transferRepository = transferRepository;
        this.accountRepository = accountRepository;
        this.riskClient = riskClient;
        this.outboxRepository = outboxRepository;

        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    public TransferResult transfer(
            String initiatorSub,
            String idempotencyKey,
            TransferRequest request
    ){
        var existing = transferRepository.findByIdempotencyKey(
                initiatorSub, idempotencyKey
        );

        if (existing.isPresent()) {
            return new TransferResult(
                    replay(existing.get(), request), false
            );
        }
        validateBeforeTransfer(request);

        //call 风控微服务
        riskClient.checkAllowed(request.toAccountId(),request.amount(), request.currency());

        //事务边界从这里开始
        return transactionTemplate.execute(
                status -> executeTransfer(
                        initiatorSub, idempotencyKey, request
                )
        );
    }

    //@Transactional(isolation = Isolation.READ_COMMITTED,rollbackFor = Exception.class)
    private TransferResult executeTransfer(
            String initiatorSub,
            String idempotencyKey,
            TransferRequest request
    ){
        var existing = transferRepository.findByIdempotencyKey(initiatorSub,idempotencyKey);
        if(existing.isPresent())
            return new TransferResult(replay(existing.get(),request),false);

        validateBeforeTransfer(request);

        // Lock accounts before checking balances and updating them.
        var accounts = accountRepository.lockAccounts(request.fromAccountId(), request.toAccountId());

        //get from account
        AccountForTransfer from = accounts.stream()
                .filter(
                account -> account.id().equals(request.fromAccountId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,"Source account not found"
                ));
        //get to account
        AccountForTransfer to = accounts.stream()
                .filter(account -> account.id().equals(request.toAccountId()))
                .findFirst()
                .orElseThrow(()-> new ResponseStatusException(HttpStatus.NOT_FOUND,"Destination account not found"));

        validateSourceAccountOwner(from, initiatorSub);

        var inserted = transferRepository.insertIfAbsent(UUID.randomUUID(),initiatorSub,idempotencyKey,request);

        if (inserted.isEmpty()){
            StoredTransfer stored = transferRepository
                    .findByIdempotencyKey(initiatorSub,idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("Conflicting transfer record not found"));
            return new TransferResult(replay(stored, request),false);
        }

        BigDecimal destinationBalance = validateBeforeBalanceUpdate(from, to, request);

        accountRepository.updateBalance(
                from.id(), from.balance().subtract(request.amount())
        );
        accountRepository.updateBalance(to.id(), destinationBalance);

        //outbox
        StoredTransfer storedTransfer = inserted.get();
        outboxRepository.insertTransferCompleted(storedTransfer,to.ownerSub());

        return new TransferResult(toResponse(inserted.get()),true);

    }

    private void validateBeforeTransfer(TransferRequest request) {
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Source and destination accounts must differ"
            );
        }
    }

    private void validateSourceAccountOwner(AccountForTransfer from, String initiatorSub) {
        if (!from.ownerSub().equals(initiatorSub)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Source account does not belong to the initiator"
            );
        }
    }

    private BigDecimal validateBeforeBalanceUpdate(
            AccountForTransfer from,
            AccountForTransfer to,
            TransferRequest request
    ) {
        if (!"ACTIVE".equals(from.status()) || !"ACTIVE".equals(to.status())) {
            throw new ResponseStatusException(422, "Account is not active", null);
        }

        if (!request.currency().equals(from.currency())
                || !request.currency().equals(to.currency())) {
            throw new ResponseStatusException(422, "Currency mismatch", null);
        }

        //get reserved amount
        BigDecimal reservedAmount =
                transferRepository.sumReservedAmount(from.id());
        //get the available balance
        BigDecimal availableBalance =
                from.balance().subtract(reservedAmount);

        if (availableBalance.compareTo(request.amount()) < 0) {
            throw new ResponseStatusException(422, "Insufficient balance", null);
        }

        BigDecimal destinationBalance = to.balance().add(request.amount());
        if (destinationBalance.compareTo(MAX_BALANCE) > 0) {
            throw new ResponseStatusException(
                    422, "Destination balance limit exceeded", null
            );
        }
        return destinationBalance;
    }

    private TransferResponse toResponse(StoredTransfer stored) {
        return new TransferResponse(
                stored.id(),
                "SUCCESS",
                stored.amount().toPlainString(),
                stored.currency(),
                stored.createdAt()
        );
    }

    private TransferResponse replay(
            StoredTransfer stored,
            TransferRequest request
    ) {
        boolean sameRequest =
                stored.fromAccountId().equals(request.fromAccountId())
                        && stored.toAccountId().equals(request.toAccountId())
                        && stored.amount().compareTo(request.amount()) == 0
                        && stored.currency().equals(request.currency());

        if (!sameRequest) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key was already used for another request"
            );
        }

        return toResponse(stored);
    }
}
