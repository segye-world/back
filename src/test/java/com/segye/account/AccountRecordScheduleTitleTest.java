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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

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
                categoryId, -1000L, DATE.atTime(14, 0), scheduleId, null, null));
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
}
