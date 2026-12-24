package com.segye.member;

import com.segye.auth.JwtTokenProvider;
import com.segye.support.KakaoMockTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@DisplayName("내 정보 조회")
class MemberMeTest extends KakaoMockTestSupport {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    MemberRepository memberRepository;

    private ResultActions getMe(Member member) throws Exception {
        return mvc.perform(get("/api/v1/members/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.createAccessToken(member.getId())));
    }

    private Member member(String nickname) {
        return memberRepository.save(new Member(AuthProvider.DEV, "dev-" + UUID.randomUUID(), nickname));
    }

    @Test
    @DisplayName("로그인한 회원의 id, 닉네임, 로그인 수단을 돌려준다")
    void returnsMyInfo() throws Exception {
        member("다른 회원");
        Member me = member("하루");

        getMe(me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(me.getId()))
                .andExpect(jsonPath("$.data.nickname").value("하루"))
                .andExpect(jsonPath("$.data.provider").value("DEV"));
    }

    @Test
    @DisplayName("닉네임이 없는 회원은 nickname 을 null 로 돌려준다")
    void returnsNullNickname() throws Exception {
        Member me = member(null);

        getMe(me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(me.getId()))
                .andExpect(jsonPath("$.data.nickname").value(nullValue()));
    }

    @Test
    @DisplayName("토큰이 없으면 401 을 돌려준다")
    void rejectsWithoutToken() throws Exception {
        mvc.perform(get("/api/v1/members/me")).andExpect(status().isUnauthorized());
    }
}
