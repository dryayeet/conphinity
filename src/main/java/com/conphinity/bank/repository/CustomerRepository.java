package com.conphinity.bank.repository;

import com.conphinity.bank.dto.admin.AdminCustomerSummary;
import com.conphinity.bank.model.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByUser_UserId(Long userId);

    boolean existsByEmail(String email);

    boolean existsByPanNumber(String panNumber);

    @Query("""
            select new com.conphinity.bank.dto.admin.AdminCustomerSummary(
                c.customerId, c.fullName, c.email, c.status, count(a.accountId))
            from Customer c left join Account a on a.customer = c
            group by c.customerId, c.fullName, c.email, c.status
            order by c.customerId
            """)
    List<AdminCustomerSummary> findAllSummaries();
}
