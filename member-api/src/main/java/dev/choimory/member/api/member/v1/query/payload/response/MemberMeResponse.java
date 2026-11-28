package dev.choimory.member.api.member.v1.query.payload.response;

import dev.choimory.member.domain.member.command.dto.MemberDto;
import dev.choimory.member.domain.member.command.type.MemberStatus;
import java.time.Instant;
import java.util.List;
import lombok.Builder;

/**
 * 내정보 조회 응답 객체입니다. 비밀번호, 삭제 일시, 정지 이력, 약관 동의 이력은 노출하지 않습니다.
 *
 * @param id 회원 ID
 * @param email 이메일
 * @param nickname 닉네임
 * @param introduce 자기소개
 * @param status 회원 상태
 * @param authorities 권한 코드 목록 (예: MEMBER)
 * @param createdAt 가입 일시
 */
@Builder(toBuilder = true)
public record MemberMeResponse(
        String id,
        String email,
        String nickname,
        String introduce,
        MemberStatus status,
        List<String> authorities,
        Instant createdAt) {

    /**
     * 권한을 포함한 회원 DTO를 응답으로 변환합니다.
     *
     * @param member 권한을 포함한 회원 DTO
     * @return 내정보 응답
     */
    public static MemberMeResponse from(MemberDto member) {
        return MemberMeResponse.builder()
                .id(member.id())
                .email(member.email())
                .nickname(member.nickname())
                .introduce(member.introduce())
                .status(member.status())
                .authorities(member.authorities().stream()
                        .map(memberAuthority ->
                                memberAuthority.authority().code().name())
                        .toList())
                .createdAt(member.createdAt())
                .build();
    }
}
