package com.example.banking.transfer.reservation;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class ReserveFundsCommandService {
    private final FundsReservationService reservationService;
    private final FundsCommandResultRepository resultRepository;
    private final ObjectMapper objectMapper;

    public ReserveFundsCommandService(
            FundsReservationService reservationService,
            FundsCommandResultRepository resultRepository,
            ObjectMapper objectMapper
    ){
        this.reservationService = reservationService;
        this.resultRepository = resultRepository;
        this.objectMapper = objectMapper;
    }


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FundsCommandResult handle(
            UUID commandId,
            UUID sagaId,
            UUID accountId,
            String initiatorSub,
            BigDecimal amount,
            String currency
    ) {
        //check if there is a record saved with same commandId
        var saved = resultRepository.findByCommandId(commandId);
        if (saved.isPresent()) {
            var result = saved.get();
            //check if the existing record is with same sagaId
            if (!result.sagaId().equals(sagaId)) {
                throw new IllegalStateException("Saga Id does not match");
            }
            //clear public data to mark it to be replayed
            resultRepository.markPendingForReplay(commandId);
            return result;
        }


        var payload = new HashMap<String, Object>();
        payload.put("commandId", commandId);
        payload.put("sagaId", sagaId);
        String eventType;
        try{
            //reserve fund
            var reservation = reservationService.reserveFunds(sagaId,accountId, initiatorSub, amount, currency);
            if (!"RESERVED".equals(reservation.status())) {
                throw new IllegalStateException("Reservation status is not RESERVED");
            }
            //even type is funds.reserved.v1 which means reserved fund
            eventType = "funds.reserved.v1";
        }catch(ReserveFundsException  ex){
            //set eventype to reject
            eventType = "funds.reserve.rejected.v1";
            payload.put("failureReason", ex.getReason());
        }
        payload.put("eventType", eventType);

        var result = new FundsCommandResult(
                commandId, sagaId, eventType, objectMapper.writeValueAsString(payload)
        );

        resultRepository.insert(result);
        return result;
    }

}
