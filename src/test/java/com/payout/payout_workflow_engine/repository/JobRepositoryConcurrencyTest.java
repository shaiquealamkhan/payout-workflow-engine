package com.payout.payout_workflow_engine.repository;

import com.payout.payout_workflow_engine.domain.Job;
import com.payout.payout_workflow_engine.domain.JobStatus;
import com.payout.payout_workflow_engine.domain.PayoutPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
public class JobRepositoryConcurrencyTest {

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE job_attempts, jobs");
    }

    @Test
    void onlyOneWorkerClaimsSingleJobUnder10ConcurrentThreads() throws Exception {
        // 1. Seed 1 due PENDING job
        Job seededJob = createdPendingJob("concurrent-payout-001");
        jobRepository.saveIdempotent(seededJob);

        int workerCountt =10;
        ExecutorService executor = Executors.newFixedThreadPool(workerCountt);
        CountDownLatch readyLatch = new CountDownLatch(workerCountt);
        CountDownLatch startLatch = new CountDownLatch(1);

        List<Future<Optional<Job>>> futures = new ArrayList<>();
        for(int i =1; i <= workerCountt; i++) {
            String workerId = "worker-" + i;
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                return jobRepository.claimNextJob(workerId, Duration.ofSeconds(30));
            }));
        }

        // Wait until all 10 threads are ready, then fire them at the exact millisecond
        readyLatch.await();;
        startLatch.countDown();;

        List<Job> claimedJobs = new ArrayList<>();
        for(Future<Optional<Job>> future : futures) {
            future.get().ifPresent(claimedJobs::add);
        }
        executor.shutdown();

        // 2. Assert exactly 1 worker won and the other 9 got Optional.empty()
        assertThat(claimedJobs).hasSize(1);

        Job winner = claimedJobs.getFirst();
        assertThat(winner.id()).isEqualTo(seededJob.id());
        assertThat(winner.status()).isEqualTo(JobStatus.CLAIMED);
        assertThat(winner.attemptCount()).isEqualTo(1);
        assertThat(winner.fencingToken()).isEqualTo(1L);
        assertThat(winner.lockedBy()).startsWith("worker-");
        assertThat(winner.leaseUntil()).isNotNull();

        //3 Asserrt exactly 1 STARTED audit record was created in job_attemmpts
        Integer attemptRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_attempts WHERE job_id = ? AND status = 'STARTED'",
                Integer.class,
                seededJob.id()
        );
        assertThat(attemptRows).isEqualTo(1);
    }

    private Job createdPendingJob(String idempotencyKey) {
        Instant fiveSecondsAgo = Instant.now().minusSeconds(5);
        return new Job(
                UUID.randomUUID(),
                idempotencyKey,
                "swiggy-blr",
                new PayoutPayload("merchant-104", new BigDecimal("25000.50"), "INR", "HDFC0001234"),
                JobStatus.PENDING,
                0,
                5,
                fiveSecondsAgo,
                null,
                null,
                0L,
                null,
                fiveSecondsAgo,
                fiveSecondsAgo
        );
    }
}
