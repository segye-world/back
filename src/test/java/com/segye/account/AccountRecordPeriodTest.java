package com.segye.account;

import com.segye.account.dto.AccountRecordDtos;
import com.segye.category.Category;
import com.segye.category.CategoryRepository;
import com.segye.category.CategoryType;
import com.segye.member.AuthProvider;
import com.segye.member.Member;
import com.segye.member.MemberRepository;
import com.segye.support.PostgresTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@DisplayName("수입·지출 조회 기간의 경계")
class AccountRecordPeriodTest extends PostgresTestSupport {

    private static final LocalDateTime NOVEMBER_LAST = LocalDateTime.of(2026, 11, 30, 23, 59, 59);
    private static final LocalDateTime DECEMBER_FIRST = LocalDateTime.of(2026, 12, 1, 0, 0);

    @Autowired
    AccountRecordService accountRecordService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    CategoryRepository categoryRepository;

    private Long memberId;
    private Long categoryId;

    @BeforeEach
    void setUp() {
        Member member = memberRepository.save(new Member(AuthProvider.DEV, "period-" + UUID.randomUUID(), "tester"));
        memberId = member.getId();
        categoryId = categoryRepository.save(new Category(member, "식비", CategoryType.EXPENSE)).getId();
        record(1000L, NOVEMBER_LAST);
        record(2000L, DECEMBER_FIRST);
    }

    private void record(long amount, LocalDateTime time) {
        accountRecordService.create(memberId, new AccountRecordDtos.CreateRequest(
                categoryId, amount, time, null, null, null, null));
    }

    private static List<LocalDateTime> times(List<AccountRecordDtos.AccountRecordResponse> records) {
        return records.stream().map(AccountRecordDtos.AccountRecordResponse::transactionTime).toList();
    }

    @Test
    @DisplayName("날짜 조회는 다음 날 00:00 내역을 포함하지 않는다")
    void rangeExcludesNextMidnight() {
        LocalDate lastDay = NOVEMBER_LAST.toLocalDate();
        LocalDate firstDay = DECEMBER_FIRST.toLocalDate();

        assertThat(times(accountRecordService.listRange(memberId, lastDay, lastDay)))
                .containsExactly(NOVEMBER_LAST);
        assertThat(times(accountRecordService.listRange(memberId, firstDay, firstDay)))
                .containsExactly(DECEMBER_FIRST);
    }

    @Test
    @DisplayName("월별 조회는 다음 달 1일 00:00 내역을 포함하지 않는다")
    void monthlyExcludesNextMonthMidnight() {
        assertThat(times(accountRecordService.listMonthly(memberId, 2026, 11))).containsExactly(NOVEMBER_LAST);
        assertThat(times(accountRecordService.listMonthly(memberId, 2026, 12))).containsExactly(DECEMBER_FIRST);
    }

    @Test
    @DisplayName("월 요약과 카테고리 요약은 1일 00:00 내역을 그 달에만 합산한다")
    void summariesCountMidnightRecordOnce() {
        assertThat(accountRecordService.summary(memberId, 2026, 11).totalExpense()).isEqualTo(1000L);
        assertThat(accountRecordService.summary(memberId, 2026, 12).totalExpense()).isEqualTo(2000L);

        assertThat(accountRecordService.categorySummary(memberId, 2026, 11, CategoryType.EXPENSE).totalAmount())
                .isEqualTo(1000L);
        assertThat(accountRecordService.categorySummary(memberId, 2026, 12, CategoryType.EXPENSE).totalAmount())
                .isEqualTo(2000L);
    }
}
