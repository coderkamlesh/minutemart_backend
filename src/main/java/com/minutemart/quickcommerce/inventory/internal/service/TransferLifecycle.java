package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferStatusHistory;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferStatusHistoryRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TransferLifecycle {
    private final StockTransferRepository transfers;
    private final StockTransferStatusHistoryRepository history;
    private final TransferLedger ledger;

    StockTransfer lock(UUID id) {
        return transfers.lock(id).orElseThrow(TransferLifecycle::missing);
    }

    static TransferException missing() {
        return new TransferException(TransferError.TRANSFER_NOT_FOUND);
    }

    void record(StockTransfer transfer, TransferAction action, UUID reference, UUID actor) {
        var previous = transfer.getStatus();
        transfer.record(ledger.currentStatus(transfer.getId()), action);
        transfers.flush();
        history.save(new StockTransferStatusHistory(transfer, previous, action, reference, actor));
    }
}
