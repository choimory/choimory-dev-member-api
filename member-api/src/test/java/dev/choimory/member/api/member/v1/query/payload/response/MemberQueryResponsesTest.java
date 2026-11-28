package dev.choimory.member.api.member.v1.query.payload.response;

import static org.assertj.core.api.Assertions.assertThat;

import dev.choimory.member.api.jwt.v1.command.payload.dto.JwtClaims;
import dev.choimory.member.api.jwt.v1.command.payload.type.TokenType;
import dev.choimory.member.domain.authority.command.dto.AuthorityDto;
import dev.choimory.member.domain.authority.command.dto.MemberAuthorityDto;
import dev.choimory.member.domain.authority.command.type.AuthorityCode;
import dev.choimory.member.domain.member.command.dto.MemberDto;
import dev.choimory.member.domain.member.command.type.MemberStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 회원 조회 응답 객체 변환 단위 테스트입니다. Docker 없이 실행됩니다.
 */
class MemberQueryResponsesTest {

    /**
     * 토큰 클레임이 검증 응답으로 변환되고 남은 시간이 0 미만이 되지 않습니다.
     */
    @Test
    void tokenVerifyResponseFromClaims() {
        Instant future = Instant.now().plusSeconds(600);
        JwtClaims claims = JwtClaims.builder()
                .memberId("member-1")
                .jti("jti-1")
                .type(TokenType.ACCESS)
                .authorities(List.of("MEMBER"))
                .expiresAt(future)
                .build();

        MemberTokenVerifyResponse response = MemberTokenVerifyResponse.from(claims);
        assertThat(response.valid()).isTrue();
        assertThat(response.memberId()).isEqualTo("member-1");
        assertThat(response.expiresAt()).isEqualTo(future);
        assertThat(response.expiresIn()).isBetween(595L, 600L);

        // 이미 지난 만료 시각이어도 음수가 되지 않는다.
        assertThat(MemberTokenVerifyResponse.from(claims.toBuilder()
                                .expiresAt(Instant.now().minusSeconds(5))
                                .build())
                        .expiresIn())
                .isZero();
    }

    /**
     * 회원 DTO가 내정보 응답으로 변환되며 비밀번호는 응답 타입에 존재하지 않습니다.
     */
    @Test
    void meResponseFromMemberDto() {
        MemberDto member = MemberDto.builder()
                .id("member-1")
                .email("a@a.com")
                .password("hashed-password")
                .nickname("nick")
                .introduce("hi")
                .status(MemberStatus.ACTIVATE)
                .authorities(List.of(MemberAuthorityDto.builder()
                        .authority(AuthorityDto.builder()
                                .code(AuthorityCode.MEMBER)
                                .build())
                        .build()))
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build();

        MemberMeResponse response = MemberMeResponse.from(member);
        assertThat(response.id()).isEqualTo("member-1");
        assertThat(response.email()).isEqualTo("a@a.com");
        assertThat(response.nickname()).isEqualTo("nick");
        assertThat(response.introduce()).isEqualTo("hi");
        assertThat(response.status()).isEqualTo(MemberStatus.ACTIVATE);
        assertThat(response.authorities()).containsExactly("MEMBER");
        assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(MemberMeResponse.class.getRecordComponents())
                .extracting(java.lang.reflect.RecordComponent::getName)
                .doesNotContain("password", "deletedAt");
    }
}
