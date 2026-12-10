package com.brewpos.repo;

import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.PrintJob;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrintJobRepository extends JpaRepository<PrintJob, Long> {
    /** Pending jobs that are due, oldest first. */
    List<PrintJob> findTop30ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(PrintStatus status, Instant now);

    List<PrintJob> findTop100ByStatusOrderByIdDesc(PrintStatus status);

    long countByStatus(PrintStatus status);
}
