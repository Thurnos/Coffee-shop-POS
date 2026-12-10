package com.brewpos.repo;

import com.brewpos.domain.Customer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, String> {
    List<Customer> findAllByOrderByTotalSpentDesc();
}
