package com.segye.account;

import com.segye.account.dto.AccountRecordDtos;
import com.segye.category.Category;
import com.segye.category.CategoryRepository;
import com.segye.category.CategoryType;
import com.segye.member.AuthProvider;
import com.segye.member.Member;
import com.segye.member.MemberRepository;
import com.segye.support.PostgresTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// 요청마다 트랜잭션이 따로 커밋되어야 하므로 @Transactional 을 붙이지 않고 만든 데이터를 직접 지운다.
@DisplayName("수입·지출 동시 등록")
class AccountRecordConcurrentCreateTest extends PostgresTestSupport {

    private static final int REQUESTS = 8;

    @Autowired
    AccountRecordService accountRecordService;

    @Autowired
    AccountRecordRepository accountRecordRepository;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    CategoryRepository categoryRepository;

    private Member member;
    private Category category;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(new Member(AuthProvider.DEV, "concurrent-" + UUID.randomUUID(), "tester"));
        category = categoryRepository.save(new Category(member, "식비", CategoryType.EXPENSE));
    }

    @AfterEach
    void tearDown() {
        accountRecordRepository.deleteAll(accountRecordRepository.findByMember_Id(member.getId()));
        categoryRepository.delete(category);
        memberRepository.delete(member);
    }

    @Test
    @DisplayName("같은 importKey 요청이 동시에 와도 한 건만 저장하고 모두 같은 기록을 돌려준다")
    void concurrentRequestsSaveOnce() throws Exception {
        AccountRecordDtos.CreateRequest request = new AccountRecordDtos.CreateRequest(
                category.getId(), 60000L, LocalDateTime.of(2026, 8, 29, 3, 55), null, null, null, "key-1");

        CountDownLatch start = new CountDownLatch(1);
        Set<Long> ids = new HashSet<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(REQUESTS)) {
            List<Future<Long>> results = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return accountRecordService.create(member.getId(), request).id();
                }));
            }
            start.countDown();
            for (Future<Long> result : results) ids.add(result.get(30, TimeUnit.SECONDS));
        }

        assertThat(ids).hasSize(1);
        assertThat(accountRecordRepository.findByMember_Id(member.getId())).hasSize(1);
    }
}
