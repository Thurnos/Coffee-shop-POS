package com.brewpos.repo;

import com.brewpos.domain.Shift;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepository extends JpaRepository<Shift, Long> {
    Optional<Shift> findFirstByClosedAtIsNullOrderByIdDesc();

    List<Shift> findTop60ByOrderByIdDesc();
}
