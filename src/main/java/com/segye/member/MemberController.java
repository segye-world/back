package com.segye.member;

import com.segye.common.ApiResponse;
import com.segye.member.dto.MemberDtos;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    private Long currentMemberId(Authentication auth) {
        if (auth == null || auth.getPrincipal() == null) {
            throw new SecurityException("인증이 필요합니다.");
        }
        return (Long) auth.getPrincipal();
    }

    @GetMapping("/me")
    public ApiResponse<MemberDtos.MeResponse> getMe(Authentication auth) {
        return ApiResponse.ok(memberService.getMe(currentMemberId(auth)));
    }

    @DeleteMapping("/me")
    public ApiResponse<Void> deleteMe(Authentication auth) {
        Long memberId = currentMemberId(auth);
        // 데이터 삭제가 커밋된 뒤에 연결을 끊는다. 순서가 반대면 삭제가 롤백돼도 연결은 이미 끊겨 있다.
        Member deleted = memberService.deleteMemberData(memberId);
        memberService.unlinkKakaoQuietly(deleted);
        return ApiResponse.ok();
    }
}
