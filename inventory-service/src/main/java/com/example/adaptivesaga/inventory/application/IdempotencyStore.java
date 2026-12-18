package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.Payload;
import java.util.Optional;

/** {@code idempotency_record}: the recorded business result of each operation (invariant 4). */
public interface IdempotencyStore {

    Optional<Payload> recordedReply(IdempotencyKey key);

    /** Records a committed or rejected result; fails if the key was already recorded. */
    void record(MessageEnvelope command, CommandResult result);
}
