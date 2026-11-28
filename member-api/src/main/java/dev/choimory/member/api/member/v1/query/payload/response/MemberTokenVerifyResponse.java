package dev.choimory.member.api.member.v1.query.payload.response;

import dev.choimory.member.api.jwt.v1.command.payload.dto.JwtClaims;
import java.time.Duration;
import java.time.Instant;
import lombok.Builder;

/**
 * Access Token 검증 응답 객체입니다. 검증에 실패하면 이 객체가 아닌 401 오류 응답이 내려갑니다.
 *
 * @param valid 토큰 유효 여부 (성공 응답에서는 항상 true)
 * @param memberId 토큰 소유 회원 ID
 * @param expiresAt 토큰 만료 일시
 * @param expiresIn 토큰 만료까지 남은 시간(초)
 */
@Builder(toBuilder = true)
public record MemberTokenVerifyResponse(boolean valid, String memberId, Instant expiresAt, long expiresIn) {

    /**
     * 검증을 마친 Access Token의 클레임을 응답으로 변환합니다.
     *
     * @param claims 검증된 Access Token 클레임
     * @return 토큰 검증 응답
     */
    public static MemberTokenVerifyResponse from(JwtClaims claims) {
        return MemberTokenVerifyResponse.builder()
                .valid(true)
                .memberId(claims.memberId())
                .expiresAt(claims.expiresAt())
                .expiresIn(Math.max(
                        0, Duration.between(Instant.now(), claims.expiresAt()).getSeconds()))
                .build();
    }
}
