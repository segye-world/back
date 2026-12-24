package com.segye.member.dto;

import com.segye.member.AuthProvider;

public class MemberDtos {

    // nickname 은 카카오에서 동의하지 않았거나 비어 있으면 null 이다.
    public record MeResponse(Long id, String nickname, AuthProvider provider) {
    }
}
