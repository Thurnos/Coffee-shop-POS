package com.brewpos.repo;

import com.brewpos.domain.OptionGroup;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OptionGroupRepository extends JpaRepository<OptionGroup, Long> {
    Optional<OptionGroup> findByCode(String code);
}
