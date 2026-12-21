package com.example.adaptivesaga.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.ReleaseInventoryCommand;
import com.example.adaptivesaga.contracts.command.ReserveInventoryCommand;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.InventoryRejected;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** inventory-service command handling over the real broker and database (T04 rejection, ADR-0007 §7). */
class InventoryCommandHandlingIT extends ParticipantIntegrationTest {

    @Test
    void reserveHoldsStockAndReleaseReturnsIt() {
        String sku = stock(10);
        UUID sagaId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        MessageEnvelope reserve = command(
                sagaId,
                StepName.RESERVE_INVENTORY,
                StepAction.EXECUTE,
                new ReserveInventoryCommand(orderId, List.of(new OrderLine(sku, 4))));

        send(reserve);
        assertThat(awaitReplyTo(reserve).type()).isEqualTo(MessageType.INVENTORY_RESERVED);
        assertThat(level(sku)).containsExactly(6, 4);

        MessageEnvelope release = command(
                sagaId, StepName.RESERVE_INVENTORY, StepAction.COMPENSATE, new ReleaseInventoryCommand(orderId));
        send(release);
        assertThat(awaitReplyTo(release).type()).isEqualTo(MessageType.INVENTORY_RELEASED);
        assertThat(level(sku)).containsExactly(10, 0);
        assertThat(jdbc.queryForObject(
                        "select status from stock_reservation where order_id = ?", String.class, orderId))
                .isEqualTo("RELEASED");
    }

    @Test
    void insufficientStockIsRejectedWithoutChangingAnyLine() {
        String plenty = stock(10);
        String scarce = stock(1);
        MessageEnvelope reserve = command(
                UUID.randomUUID(),
                StepName.RESERVE_INVENTORY,
                StepAction.EXECUTE,
                new ReserveInventoryCommand(
                        UUID.randomUUID(), List.of(new OrderLine(plenty, 3), new OrderLine(scarce, 2))));

        send(reserve);

        assertThat(awaitReplyTo(reserve).payload())
                .isInstanceOfSatisfying(
                        InventoryRejected.class, r -> assertThat(r.reasonCode()).isEqualTo("INSUFFICIENT_STOCK"));
        assertThat(level(plenty)).containsExactly(10, 0);
        assertThat(level(scarce)).containsExactly(1, 0);
        MessageEnvelope retry = retryOf(reserve);
        send(retry);
        assertThat(awaitReplyTo(retry).type()).isEqualTo(MessageType.INVENTORY_REJECTED);
    }

    @Test
    void unknownSkuIsRejected() {
        MessageEnvelope reserve = command(
                UUID.randomUUID(),
                StepName.RESERVE_INVENTORY,
                StepAction.EXECUTE,
                new ReserveInventoryCommand(UUID.randomUUID(), List.of(new OrderLine("NO-SUCH-SKU", 1))));

        send(reserve);

        assertThat(awaitReplyTo(reserve).payload())
                .isInstanceOfSatisfying(
                        InventoryRejected.class, r -> assertThat(r.reasonCode()).isEqualTo("UNKNOWN_SKU"));
    }

    @Test
    void releaseWithoutReservationFailsNonRetryably() {
        MessageEnvelope release = command(
                UUID.randomUUID(),
                StepName.RESERVE_INVENTORY,
                StepAction.COMPENSATE,
                new ReleaseInventoryCommand(UUID.randomUUID()));

        send(release);

        assertThat(awaitReplyTo(release).payload()).isInstanceOfSatisfying(OperationFailed.class, f -> {
            assertThat(f.errorCode()).isEqualTo("RESERVATION_NOT_FOUND");
            assertThat(f.retryable()).isFalse();
        });
    }

    private String stock(int available) {
        String sku = "SKU-" + UUID.randomUUID();
        jdbc.update("insert into product_stock (sku, available, reserved) values (?, ?, 0)", sku, available);
        return sku;
    }

    private List<Integer> level(String sku) {
        return jdbc.queryForObject(
                "select available, reserved from product_stock where sku = ?",
                (rs, n) -> List.of(rs.getInt(1), rs.getInt(2)),
                sku);
    }
}
