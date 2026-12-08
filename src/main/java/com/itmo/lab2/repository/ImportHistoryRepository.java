package com.itmo.lab2.repository;

import com.itmo.lab2.entity.ImportHistory;
import com.itmo.lab2.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ImportHistoryRepository extends JpaRepository<ImportHistory, Long> {

    List<ImportHistory> findByUserOrderByCreatedAtDesc(User user);

    List<ImportHistory> findAllByOrderByCreatedAtDesc();
}
