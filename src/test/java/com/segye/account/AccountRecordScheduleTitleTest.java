package com.segye.account;

import com.segye.account.dto.AccountRecordDtos;
import com.segye.category.Category;
import com.segye.category.CategoryRepository;
import com.segye.category.CategoryType;
import com.segye.member.AuthProvider;
import com.segye.member.Member;
import com.segye.member.MemberRepository;
import com.segye.schedule.Schedule;
import com.segye.schedule.ScheduleRepository;
import com.segye.support.PostgresTestSupport;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@DisplayName("수입·지출 응답의 일정 제목")
class AccountRecordScheduleTitleTest extends PostgresTestSupport {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 8);

    @Autowired
    AccountRecordService accountRecordService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ScheduleRepository scheduleRepository;

    @Autowired
    EntityManager entityManager;

    private Member member;
    private Long categoryId;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(new Member(AuthProvider.DEV, "title-" + UUID.randomUUID(), "tester"));
        categoryId = categoryRepository.save(new Category(member, "식비", CategoryType.EXPENSE)).getId();
    }

    private Long schedule(String title) {
        return scheduleRepository.save(new Schedule(member, title, DATE, 14 * 60, 16 * 60, "#FFFFFF")).getId();
    }

    private AccountRecordDtos.AccountRecordResponse record(Long scheduleId) {
        return accountRecordService.create(member.getId(), new AccountRecordDtos.CreateRequest(
                categoryId, -1000L, DATE.atTime(14, 0), scheduleId, null, null, null));
    }

    private AccountRecordDtos.AccountRecordResponse changeSchedule(Long recordId, Long scheduleId) {
        return accountRecordService.update(member.getId(), recordId, new AccountRecordDtos.UpdateRequest(
                categoryId, -1000L, DATE.atTime(14, 0), scheduleId, null, null));
    }

    @Test
    @DisplayName("일정을 연결해 추가하면 응답에 일정 제목이 담긴다")
    void createReturnsScheduleTitle() {
        Long scheduleId = schedule("스터디");

        AccountRecordDtos.AccountRecordResponse created = record(scheduleId);

        assertThat(created.scheduleId()).isEqualTo(scheduleId);
        assertThat(created.scheduleTitle()).isEqualTo("스터디");
    }

    @Test
    @DisplayName("연결된 일정이 없으면 일정 제목은 null 이다")
    void scheduleTitleIsNullWithoutSchedule() {
        AccountRecordDtos.AccountRecordResponse created = record(null);

        assertThat(created.scheduleId()).isNull();
        assertThat(created.scheduleTitle()).isNull();
    }

    @Test
    @DisplayName("연결된 일정을 바꾸거나 해제하면 일정 제목도 바뀐다")
    void updateChangesScheduleTitle() {
        Long recordId = record(schedule("스터디")).id();

        assertThat(changeSchedule(recordId, schedule("회식")).scheduleTitle()).isEqualTo("회식");
        assertThat(changeSchedule(recordId, null).scheduleTitle()).isNull();
    }

    @Test
    @DisplayName("목록과 요약은 일정마다 추가 조회를 하지 않고, 일정 없는 기록도 빠뜨리지 않는다")
    void listsLoadScheduleTitlesWithoutExtraQueries() {
        record(schedule("스터디"));
        record(schedule("회식"));
        record(null);

        assertTitlesLoadedTogether(() -> accountRecordService.listRange(member.getId(), DATE, DATE));
        assertTitlesLoadedTogether(() -> accountRecordService.listMonthly(member.getId(), 2026, 9));
        assertTitlesLoadedTogether(() -> accountRecordService.summary(member.getId(), 2026, 9).recentTransactions());
    }

    private void assertTitlesLoadedTogether(Supplier<List<AccountRecordDtos.AccountRecordResponse>> query) {
        // 1차 캐시에 남은 일정이 추가 조회를 가리지 않도록 비운다.
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        boolean enabledBefore = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            assertThat(query.get())
                    .extracting(AccountRecordDtos.AccountRecordResponse::scheduleTitle)
                    .containsExactlyInAnyOrder("스터디", "회식", null);
            assertThat(statistics.getEntityStatistics(Schedule.class.getName()).getFetchCount()).isZero();
        } finally {
            statistics.setStatisticsEnabled(enabledBefore);
        }
    }
}
