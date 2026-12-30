package com.courier.logistics.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class SecurityLockRepository {

    private final JdbcTemplate jdbcTemplate;


    // Acquire Global Account Management Lock

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockAccountManagement() {

        jdbcTemplate.queryForObject(
                """
                SELECT lock_name
                FROM security_locks
                WHERE lock_name = ?
                FOR UPDATE
                """,
                String.class,
                "ACCOUNT_MANAGEMENT");
    }
}