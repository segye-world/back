package com.segye.account;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.segye.auth.JwtTokenProvider;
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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@DisplayName("수입·지출 등록 요청 재전송")
class AccountRecordImportKeyTest extends PostgresTestSupport {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    JwtTokenProvider tokenProvider;

    @Autowired
    AccountRecordRepository accountRecordRepository;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    CategoryRepository categoryRepository;

    private Member member;
    private Long categoryId;

    @BeforeEach
    void setUp() {
        member = member();
        categoryId = expenseCategory(member);
    }

    private Member member() {
        return memberRepository.save(new Member(AuthProvider.DEV, "import-" + UUID.randomUUID(), "tester"));
    }

    private Long expenseCategory(Member owner) {
        return categoryRepository.save(new Category(owner, "식비", CategoryType.EXPENSE)).getId();
    }

    private ResultActions request(Member owner, Long categoryId, String importKey) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("categoryId", categoryId);
        body.put("amount", 60000);
        body.put("transactionTime", "2026-08-29T03:55:00");
        if (importKey != null) body.put("importKey", importKey);

        return mvc.perform(post("/api/v1/account-records")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.createAccessToken(owner.getId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private long create(Member owner, Long categoryId, String importKey) throws Exception {
        String response = request(owner, categoryId, importKey)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).at("/data/id").asLong();
    }

    @Test
    @DisplayName("같은 importKey 로 다시 요청하면 새로 저장하지 않고 기존 기록을 돌려준다")
    void resendReturnsExistingRecord() throws Exception {
        long first = create(member, categoryId, "key-1");
        long second = create(member, categoryId, "key-1");

        assertThat(accountRecordRepository.findByMember_Id(member.getId())).hasSize(1);
        assertThat(second).isEqualTo(first);
    }

    @Test
    @DisplayName("다른 회원이 같은 importKey 를 쓰면 각각 저장한다")
    void sameKeyIsSeparatePerMember() throws Exception {
        Member other = member();
        long mine = create(member, categoryId, "key-1");
        long others = create(other, expenseCategory(other), "key-1");

        assertThat(others).isNotEqualTo(mine);
        assertThat(accountRecordRepository.findByMember_Id(member.getId())).hasSize(1);
        assertThat(accountRecordRepository.findByMember_Id(other.getId())).hasSize(1);
    }

    @Test
    @DisplayName("내용이 같아도 importKey 가 없거나 다르면 매번 저장한다")
    void savesEveryTimeWithoutSameKey() throws Exception {
        create(member, categoryId, null);
        create(member, categoryId, null);
        create(member, categoryId, "key-1");
        create(member, categoryId, "key-2");

        assertThat(accountRecordRepository.findByMember_Id(member.getId())).hasSize(4);
    }

    @Test
    @DisplayName("importKey 는 64자까지 받고 65자부터 400 을 돌려준다")
    void rejectsTooLongKey() throws Exception {
        request(member, categoryId, "k".repeat(64)).andExpect(status().isOk());
        request(member, categoryId, "k".repeat(65)).andExpect(status().isBadRequest());

        assertThat(accountRecordRepository.findByMember_Id(member.getId())).hasSize(1);
    }

    @Test
    @DisplayName("빈 importKey 는 없는 값으로 보고 매번 저장한다")
    void blankKeyIsTreatedAsMissing() throws Exception {
        create(member, categoryId, "");
        create(member, categoryId, "");
        create(member, categoryId, " ");

        assertThat(accountRecordRepository.findByMember_Id(member.getId()))
                .hasSize(3)
                .allSatisfy(record -> assertThat(record.getImportKey()).isNull());
    }
}
