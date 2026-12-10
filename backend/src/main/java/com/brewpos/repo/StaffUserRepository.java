package com.brewpos.repo;

import com.brewpos.domain.Enums.Role;
import com.brewpos.domain.StaffUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffUserRepository extends JpaRepository<StaffUser, Long> {
    Optional<StaffUser> findByUsername(String username);

    List<StaffUser> findAllByOrderByUsernameAsc();

    long countByRoleAndActiveTrue(Role role);
}
