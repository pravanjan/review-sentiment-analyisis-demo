package com.anywhereworks.reviews.repo;

import com.anywhereworks.reviews.domain.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByLoginEmailIgnoreCase(String loginEmail);

    Optional<Account> findByPublicSlug(String publicSlug);
}
