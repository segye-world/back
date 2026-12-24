package com.segye.account;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AccountRecordRepository extends JpaRepository<AccountRecord, Long> {

    // 응답에 일정 제목이 들어가므로 일정을 함께 조회해 N+1 을 막는다.
    @EntityGraph(attributePaths = "schedule")
    List<AccountRecord> findByMember_IdAndTransactionTimeBetweenOrderByTransactionTimeAsc(
            Long memberId, LocalDateTime from, LocalDateTime to
    );

    List<AccountRecord> findByMember_IdAndTransactionTimeBetweenOrderByTransactionTimeDesc(
            Long memberId, LocalDateTime from, LocalDateTime to
    );

    List<AccountRecord> findByMember_Id(Long memberId);

    Optional<AccountRecord> findByIdAndMember_Id(Long id, Long memberId);

    boolean existsByCategory_Id(Long categoryId);

    void deleteByMember_Id(Long memberId);
}
