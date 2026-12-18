package com.example.adaptivesaga.inventory.idempotency;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.inventory.application.InboxStore;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class JdbcInboxStore implements InboxStore {

    private final JdbcClient jdbc;

    JdbcInboxStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean firstDelivery(MessageEnvelope message) {
        return jdbc.sql("insert into inbox_message (message_id, message_type, saga_id) values (:id, :type, :sagaId)"
                                + " on conflict (message_id) do nothing")
                        .param("id", message.messageId())
                        .param("type", message.type().name())
                        .param("sagaId", message.sagaId())
                        .update()
                == 1;
    }
}
