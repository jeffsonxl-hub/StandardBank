package com.example.banking.transfer.reservation;

import com.example.banking.transfer.account.AccountForTransfer;
import com.example.banking.transfer.account.AccountRepository;
import com.example.banking.transfer.transfer.TransferRepository;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class FundsReservationService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final FundsReservationRepository reservationRepository;

    public FundsReservationService(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            FundsReservationRepository reservationRepository
    ) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.reservationRepository = reservationRepository;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FundsReservation reserveFunds(
            UUID sagaId,
            UUID accountId,
            String initiatorSub,
            BigDecimal amount,
            String currency
    ) {
        if (sagaId == null || accountId == null) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(400), "Saga ID and account ID are required"
            );
        }

        if (amount == null || amount.signum() <= 0
                || amount.scale() > 2
                || amount.precision() - amount.scale() > 16) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(400), "Invalid amount");
        }

        var account = accountRepository.lockAccount(accountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatusCode.valueOf(404), "Account not found"
                ));

        if (!account.ownerSub().equals(initiatorSub)) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(403), "Account does not belong to the initiator"
            );
        }

        var existing = reservationRepository.findBySagaId(sagaId);

        if (existing.isPresent()) {
            return replay(
                    existing.get(), accountId, initiatorSub,
                    amount, currency
            );
        }

        if (!"ACTIVE".equals(account.status())) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(422), "Account is not active"
            );
        }

        if (!"CNY".equals(currency)
                || !account.currency().equals(currency)) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(422), "Currency mismatch");
        }

        BigDecimal reservedAmount =
                transferRepository.sumReservedAmount(accountId);

        BigDecimal availableBalance =
                account.balance().subtract(reservedAmount);

        if (availableBalance.compareTo(amount) < 0) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(422), "Insufficient available balance"
            );
        }

        var reservation = new FundsReservation(
                sagaId, accountId, initiatorSub,
                amount, currency, "RESERVED"
        );

        if (reservationRepository.insertIfAbsent(reservation)) {
            return reservation;
        }

        var stored = reservationRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new IllegalStateException(
                        "Conflicting reservation not found"
                ));

        return replay(
                stored, accountId, initiatorSub, amount, currency
        );
    }

    private FundsReservation replay(
            FundsReservation stored,
            UUID accountId,
            String initiatorSub,
            BigDecimal amount,
            String currency
    ) {
        boolean sameRequest =
                stored.accountId().equals(accountId)
                        && stored.initiatorSub().equals(initiatorSub)
                        && stored.amount().compareTo(amount) == 0
                        && stored.currency().equals(currency);

        if (!sameRequest) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(409), "Saga ID was already used for another request"
            );
        }

        return stored;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FundsReservation releaseFunds(
            UUID sagaId,
            UUID accountId,
            String initiatorSub
    ) {

        //lock the account
        var account = accountRepository.lockAccount(accountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatusCode.valueOf(404),
                        "Account not found"
                ));

        //find the reserved record
        var stored = reservationRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatusCode.valueOf(404),
                        "Reservation not found"
                ));
        //validate account
        if (!account.ownerSub().equals(initiatorSub)
                || !stored.accountId().equals(accountId)
                || !stored.initiatorSub().equals(initiatorSub)) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(403),
                    "Reservation does not belong to this account and user"
            );
        }
        //if already released, return current record
        if ("RELEASED".equals(stored.status())) {
            return stored;
        }

        //release the record
        boolean released = reservationRepository.releaseReserved(sagaId);
        if (!released) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(409),
                    "Reservation cannot be released in its current state"
            );
        }

        return new FundsReservation(
                stored.sagaId(),
                stored.accountId(),
                stored.initiatorSub(),
                stored.amount(),
                stored.currency(),
                "RELEASED"
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FundsReservation captureFunds(
            UUID sagaId,
            UUID accountId,
            String initiatorSub
    ) {
        var account = accountRepository.lockAccount(accountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatusCode.valueOf(404),
                        "Account not found"
                ));

        var stored = reservationRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatusCode.valueOf(404),
                        "Reservation not found"
                ));

        //validate account
        checkReservationOwner(account, stored, initiatorSub);

        if ("CAPTURED".equals(stored.status())) {
            return stored;
        }

        if (!reservationRepository.captureReserved(sagaId)) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(409),
                    "Reservation cannot be captured in its current state"
            );
        }

        accountRepository.updateBalance(
                accountId,
                account.balance().subtract(stored.amount())
        );

        return new FundsReservation(
                stored.sagaId(),
                stored.accountId(),
                stored.initiatorSub(),
                stored.amount(),
                stored.currency(),
                "CAPTURED"
        );
    }

    private void checkReservationOwner(
            AccountForTransfer account,
            FundsReservation reservation,
            String initiatorSub
    ) {
        if (!account.ownerSub().equals(initiatorSub)
                || !reservation.accountId().equals(account.id())
                || !reservation.initiatorSub().equals(initiatorSub)) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(403),
                    "Reservation does not belong to this account and user"
            );
        }
    }
}