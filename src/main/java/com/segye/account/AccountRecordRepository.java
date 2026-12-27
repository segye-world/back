package com.segye.account;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AccountRecordRepository extends JpaRepository<AccountRecord, Long> {

    // Between 은 끝 시각도 포함해 다음 날(달) 00:00 내역까지 가져오므로, 끝 시각은 LessThan 으로 제외한다.
    // 응답에 일정 제목이 들어가므로 일정을 함께 조회해 N+1 을 막는다.
    @EntityGraph(attributePaths = "schedule")
    List<AccountRecord> findByMember_IdAndTransactionTimeGreaterThanEqualAndTransactionTimeLessThanOrderByTransactionTimeAsc(
            Long memberId, LocalDateTime from, LocalDateTime toExclusive
    );

    List<AccountRecord> findByMember_IdAndTransactionTimeBetweenOrderByTransactionTimeDesc(
            Long memberId, LocalDateTime from, LocalDateTime to
    );

    List<AccountRecord> findByMember_Id(Long memberId);

    Optional<AccountRecord> findByIdAndMember_Id(Long id, Long memberId);

    boolean existsByCategory_Id(Long categoryId);

    void deleteByMember_Id(Long memberId);
}
