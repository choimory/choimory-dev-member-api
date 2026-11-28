package dev.choimory.member.api.member.v1.query.handler;

import dev.choimory.member.api.member.v1.command.repository.MemberRepository;
import dev.choimory.member.domain.authority.command.dto.MemberAuthorityDto;
import dev.choimory.member.domain.member.command.dto.MemberDto;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 회원 조회의 세부 로직을 담당하는 핸들러입니다.
 */
@Component
@RequiredArgsConstructor
public class MemberQueryHandler {

    private final MemberRepository memberRepository; // 회원 데이터 접근 객체

    /**
     * ID로 회원을 권한과 함께 조회합니다. 이미지, 정지 이력, 약관은 조회하지 않아 null입니다.
     * 지연 로딩 컬렉션을 읽으므로 트랜잭션 안에서 호출해야 합니다.
     *
     * @param id 회원 ID
     * @return 권한을 포함한 회원 DTO, 없거나 삭제된 회원이면 비어 있음
     */
    public Optional<MemberDto> findWithAuthoritiesById(String id) {
        // 권한을 함께 조회하고 하위 컬렉션 중 권한만 DTO로 변환한다.
        return memberRepository
                .findWithAuthoritiesById(id)
                .map(member -> MemberDto.fromWithoutChildren(member).toBuilder()
                        .authorities(member.getAuthorities().stream()
                                .map(MemberAuthorityDto::from)
                                .toList())
                        .build());
    }
}
