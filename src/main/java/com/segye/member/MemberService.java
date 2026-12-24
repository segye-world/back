package com.segye.member;

import com.segye.account.AccountRecordRepository;
import com.segye.auth.kakao.KakaoClient;
import com.segye.budget.BudgetRepository;
import com.segye.category.CategoryRepository;
import com.segye.category.CategoryService;
import com.segye.member.dto.MemberDtos;
import com.segye.schedule.ScheduleRepository;
import com.segye.todo.TodoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class MemberService {

    private final MemberRepository memberRepository;
    private final AccountRecordRepository accountRecordRepository;
    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final CategoryService categoryService;
    private final TodoRepository todoRepository;
    private final ScheduleRepository scheduleRepository;
    private final KakaoClient kakaoClient;

    public MemberService(MemberRepository memberRepository,
                         AccountRecordRepository accountRecordRepository,
                         BudgetRepository budgetRepository,
                         CategoryRepository categoryRepository,
                         CategoryService categoryService,
                         TodoRepository todoRepository,
                         ScheduleRepository scheduleRepository,
                         KakaoClient kakaoClient) {
        this.memberRepository = memberRepository;
        this.accountRecordRepository = accountRecordRepository;
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.categoryService = categoryService;
        this.todoRepository = todoRepository;
        this.scheduleRepository = scheduleRepository;
        this.kakaoClient = kakaoClient;
    }

    /** 회원을 만들고 기본 카테고리를 넣는다. 같은 (provider, providerId) 가 이미 있으면 유니크 제약 위반이 난다. */
    @Transactional
    public Member registerMember(AuthProvider provider, String providerId, String nickname) {
        Member member = memberRepository.saveAndFlush(new Member(provider, providerId, nickname));
        categoryService.createDefaultCategories(member);
        return member;
    }

    /** 로그인한 회원의 정보를 돌려준다. */
    @Transactional(readOnly = true)
    public MemberDtos.MeResponse getMe(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new SecurityException("회원이 없습니다."));
        return new MemberDtos.MeResponse(member.getId(), member.getNickname(), member.getProvider());
    }

    /** 회원과 회원의 데이터를 지우고, 지운 회원을 돌려준다. 카카오 연결 끊기는 커밋 뒤에 따로 한다. */
    @Transactional
    public Member deleteMemberData(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new SecurityException("회원이 없습니다."));
        accountRecordRepository.deleteByMember_Id(memberId);
        categoryRepository.deleteByMember_Id(memberId);
        budgetRepository.deleteByMember_Id(memberId);
        todoRepository.deleteByMember_Id(memberId);
        scheduleRepository.deleteByMember_Id(memberId);
        memberRepository.delete(member);
        return member;
    }

    /**
     * 탈퇴한 회원의 카카오 연결을 끊는다. 실패해도 탈퇴 자체는 이미 끝났으므로 로그만 남긴다.
     * 연결 끊기 실패로 탈퇴를 막으면 사용자가 데이터를 지울 방법이 없어진다.
     */
    public void unlinkKakaoQuietly(Member member) {
        if (member.getProvider() != AuthProvider.KAKAO) {
            return;
        }
        try {
            kakaoClient.unlink(Long.parseLong(member.getProviderId()));
        } catch (RuntimeException e) {
            log.warn("카카오 연결 끊기 실패(탈퇴는 완료됨): memberId={}, kakaoId={}",
                    member.getId(), member.getProviderId(), e);
        }
    }
}
