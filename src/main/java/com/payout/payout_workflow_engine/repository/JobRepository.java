package com.payout.payout_workflow_engine.repository;

import com.payout.payout_workflow_engine.domain.Job;
import com.payout.payout_workflow_engine.domain.JobStatus;
import com.payout.payout_workflow_engine.domain.PayoutPayload;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;



@Repository
public class JobRepository {
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;

    public JobRepository(ObjectMapper objectMapper, JdbcTemplate jdbcTemplate) {
        this.objectMapper = objectMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    public Job saveIdempotent(Job job) {
        String sql = """
                        INSERT INTO jobs (
                        id, idempotency_key, tenant_id, payload, status,
                        attempt_count, max_attempts, next_run_at, fencing_token,
                        created_at, updated_at
                )
                VALUES(?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(idempotency_key) DO NOTHING
                """;

        String payloadJson = objectMapper.writeValueAsString(job.payload());

        int rowsInserted = jdbcTemplate.update(
                sql,
                job.id(),
                job.idempotencyKey(),
                job.tenantId(),
                payloadJson,
                job.status().name(),
                job.attemptCount(),
                job.maxAttempts(),
                Timestamp.from(job.nextRunAt()),
                job.fencingToken(),
                Timestamp.from(job.createdAt()),
                Timestamp.from(job.updatedAt())
        );

        if(rowsInserted ==1) return job;

        return findByIdempotencyKey(job.idempotencyKey())
                .orElseThrow(() -> new IllegalStateException(
                        "Job not found after idempotency conflict for key: " + job.idempotencyKey()
                ));
    }

    @Transactional
    public Optional<Job> claimNextJob(String workerId, Duration leaseDuration) {
        String selectSql = """
                SELECT * FROM jobs
                WHERE status IN ('PENDING', 'RETRYABLE_FAILURE')
                AND next_run_at <= NOW()
                ORDER BY next_run_at ASC
                LIMIT 1
                FOR UPDATE SKIP LOCKED
                """;

        List<Job> candidates = jdbcTemplate.query(selectSql, this::mapRow);
        if(candidates.isEmpty()) {
            return Optional.empty();
        }

        Job job = candidates.getFirst();
        Instant now = Instant.now();
        Instant leaseUntil = now.plus(leaseDuration);
        int nextAttemptCount = job.attemptCount() +1;
        long nextFencingToken = job.fencingToken() +1;

        String updateJobSql = """
                Update Jobs
                SET status = 'CLAIMED',
                locked_by = ?,
                lease_until = ?,
                attempt_count= ?,
                fencing_token = ?,
                updated_at = ?
                WHERE id = ?
                """;

        jdbcTemplate.update(
                updateJobSql,
                workerId,
                Timestamp.from(leaseUntil),
                nextAttemptCount,
                nextFencingToken,
                Timestamp.from(now),
                job.id()
        );

        String insertAttemptSql = """
                INSERT INTO job_attempts (
                     id, job_id, attempt_number, fencing_token, worker_id, status, started_at
                )
                VALUES(?,?,?,?,?,'STARTED', ?)
                """;

        jdbcTemplate.update(
                insertAttemptSql,
                UUID.randomUUID(),
                job.id(),
                nextAttemptCount,
                nextFencingToken,
                workerId,
                Timestamp.from(now)
        );

        Job claimedJob = new Job(
                job.id(),
                job.idempotencyKey(),
                job.tenantId(),
                job.payload(),
                JobStatus.CLAIMED,
                nextAttemptCount,
                job.maxAttempts(),
                job.nextRunAt(),
                leaseUntil,
                workerId,
                nextFencingToken,
                job.lastError(),
                job.createdAt(),
                now
        );

        return Optional.of(claimedJob);
    }

    public Optional<Job> findById(UUID id) {
        String sql = "SELECT * FROM jobs WHERE id = ?";
        return jdbcTemplate.query(sql, this::mapRow, id)
                .stream()
                .findFirst();
    }

    public Optional<Job> findByIdempotencyKey(String idempotencyKey) {
        String sql = "SELECT * FROM jobs WHERE idempotency_key =?";
        return jdbcTemplate.query(sql, this::mapRow, idempotencyKey)
                .stream()
                .findFirst();
    }

    private Job mapRow(ResultSet rs, int rowNum) throws SQLException {
        PayoutPayload payload = objectMapper.readValue(
                rs.getString("payload"),
                PayoutPayload.class
        );

        Timestamp leaseTs = rs.getTimestamp("lease_until");
        Instant leaseUntil = (leaseTs != null) ? leaseTs.toInstant() : null;

        return new Job(
                rs.getObject("id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getString("tenant_id"),
                payload,
                JobStatus.valueOf(rs.getString("status")),
                rs.getInt("attempt_count"),
                rs.getInt("max_attempts"),
                rs.getTimestamp("next_run_at").toInstant(),
                leaseUntil,
                rs.getString("locked_by"),
                rs.getLong("fencing_token"),
                rs.getString("last_error"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant()
        );
    }

}
