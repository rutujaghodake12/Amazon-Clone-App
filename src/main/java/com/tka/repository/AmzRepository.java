package com.tka.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tka.entity.AmzUser;

public interface AmzRepository extends JpaRepository<AmzUser, Long> {

    Optional<AmzUser> findByEmail(String email);

    boolean existsByEmail(String email);
}