package com.example.adaptivesaga.orchestrator.persistence;

import com.example.adaptivesaga.orchestrator.application.SagaHistory;
import com.example.adaptivesaga.orchestrator.application.SagaView;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Read model for the Saga API, straight from the tables (no entities exposed). */
@Repository
class JdbcSagaHistory implements SagaHistory {

    private final JdbcClient jdbc;

    JdbcSagaHistory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SagaView> find(UUID sagaId) {
        return jdbc.sql("""
                        select saga_id, saga_type, business_key, status, recovery_mode, created_at, updated_at
                        from saga_instance where saga_id = :id""")
                .param("id", sagaId)
                .query((rs, n) -> new SagaView(
                        rs.getObject("saga_id", UUID.class),
                        rs.getString("saga_type"),
                        UUID.fromString(rs.getString("business_key")),
                        rs.getString("status"),
                        rs.getString("recovery_mode"),
                        instant(rs, "created_at"),
                        instant(rs, "updated_at"),
                        steps(sagaId),
                        compensations(sagaId),
                        transitions(sagaId)))
                .optional();
    }

    private List<SagaView.Step> steps(UUID sagaId) {
        return jdbc.sql("""
                        select step_name, status, attempt_count, last_error_class, last_error_code, started_at,
                            next_attempt_at, completed_at
                        from saga_step_execution where saga_id = :id order by step_order""")
                .param("id", sagaId)
                .query((rs, n) -> new SagaView.Step(
                        rs.getString("step_name"),
                        rs.getString("status"),
                        rs.getInt("attempt_count"),
                        rs.getString("last_error_class"),
                        rs.getString("last_error_code"),
                        instant(rs, "started_at"),
                        instant(rs, "next_attempt_at"),
                        instant(rs, "completed_at")))
                .list();
    }

    private List<SagaView.Compensation> compensations(UUID sagaId) {
        return jdbc.sql("""
                        select c.step_name, c.status, c.attempt_count, c.last_error, c.completed_at
                        from compensation_execution c
                        join saga_step_execution s on s.saga_id = c.saga_id and s.step_name = c.step_name
                        where c.saga_id = :id order by s.step_order desc""")
                .param("id", sagaId)
                .query((rs, n) -> new SagaView.Compensation(
                        rs.getString("step_name"),
                        rs.getString("status"),
                        rs.getInt("attempt_count"),
                        rs.getString("last_error"),
                        instant(rs, "completed_at")))
                .list();
    }

    private List<SagaView.Transition> transitions(UUID sagaId) {
        return jdbc.sql("""
                        select scope, step_name, from_status, to_status, reason, occurred_at
                        from saga_transition where saga_id = :id order by transition_id""")
                .param("id", sagaId)
                .query((rs, n) -> new SagaView.Transition(
                        rs.getString("scope"),
                        rs.getString("step_name"),
                        rs.getString("from_status"),
                        rs.getString("to_status"),
                        rs.getString("reason"),
                        instant(rs, "occurred_at")))
                .list();
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }
}
