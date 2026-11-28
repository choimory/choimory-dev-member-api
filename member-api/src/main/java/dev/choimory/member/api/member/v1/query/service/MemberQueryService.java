package dev.choimory.member.api.member.v1.query.service;

import dev.choimory.member.api.jwt.v1.command.payload.dto.JwtClaims;
import dev.choimory.member.api.jwt.v1.command.util.JwtProvider;
import dev.choimory.member.api.member.v1.query.handler.MemberQueryHandler;
import dev.choimory.member.api.member.v1.query.payload.response.MemberMeResponse;
import dev.choimory.member.api.member.v1.query.payload.response.MemberTokenVerifyResponse;
import dev.choimory.member.domain.member.command.dto.MemberDto;
import dev.choimory.member.domain.member.command.type.MemberStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 조회 API의 비즈니스 로직 흐름을 담당하는 서비스입니다.
 */
@Service
@RequiredArgsConstructor
public class MemberQueryService {

    private final MemberQueryHandler memberQueryHandler; // 회원 조회 핸들러

    /**
     * 검증을 마친 Access Token의 클레임으로 토큰 검증 응답을 만듭니다.
     * 서명, 만료, 블랙리스트 검증은 JWT 인증 필터가 이미 수행했으므로 DB를 조회하지 않습니다.
     *
     * @param claims 검증된 Access Token 클레임
     * @return 토큰 검증 응답
     */
    public MemberTokenVerifyResponse verifyToken(JwtClaims claims) {
        return MemberTokenVerifyResponse.from(claims);
    }

    /**
     * 현재 로그인한 회원의 정보를 조회합니다. 없거나 삭제되었거나 로그인할 수 없는 상태의 회원은 조회할 수 없습니다.
     *
     * @param memberId 토큰의 회원 ID
     * @return 내정보 응답
     * @throws dev.choimory.member.api.common.exception.CommonException 회원이 없거나 로그인할 수 없는 상태이면 INVALID_TOKEN (401)
     */
    @Transactional(readOnly = true)
    public MemberMeResponse findMe(String memberId) {
        // 1. 회원 조회. 없거나 삭제되었거나 로그인할 수 없는 상태(ACTIVATE가 아님)의 회원은 거부한다.
        MemberDto member = memberQueryHandler
                .findWithAuthoritiesById(memberId)
                .filter(found -> found.status() == MemberStatus.ACTIVATE)
                .orElseThrow(JwtProvider::invalidToken);

        // 2. 응답 객체 변환
        return MemberMeResponse.from(member);
    }
}
