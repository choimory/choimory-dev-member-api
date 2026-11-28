package dev.choimory.member.api.member.v1.query.controller;

import dev.choimory.member.api.jwt.v1.command.payload.dto.JwtClaims;
import dev.choimory.member.api.member.v1.query.payload.response.MemberMeResponse;
import dev.choimory.member.api.member.v1.query.payload.response.MemberTokenVerifyResponse;
import dev.choimory.member.api.member.v1.query.service.MemberQueryService;
import dev.choimory.member.api.security.filter.JwtAuthenticationFilter;
import dev.choimory.member.api.security.user.AuthenticatedMember;
import dev.choimory.member.domain.common.command.response.CommonResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 조회 API 요청을 받는 컨트롤러입니다.
 */
@RestController
@RequestMapping("/v1/member")
@RequiredArgsConstructor
public class MemberQueryController {

    private final MemberQueryService memberQueryService; // 회원 조회 서비스

    /**
     * Access Token이 유효한지 확인합니다. 인증 필터를 통과한 요청만 도달하므로 유효하지 않은 토큰은 401로 응답됩니다.
     *
     * @param request HTTP 요청 (JWT 인증 필터가 검증한 Access Token 클레임이 속성에 담겨 있음)
     * @return 토큰 검증 응답
     */
    @GetMapping("/token/verify")
    public CommonResponse<MemberTokenVerifyResponse> verifyToken(final HttpServletRequest request) {
        // 인증 필터가 검증해 담아 둔 클레임을 꺼낸다.
        JwtClaims claims = (JwtClaims) request.getAttribute(JwtAuthenticationFilter.ACCESS_CLAIMS_ATTRIBUTE);
        return new CommonResponse<>(
                HttpStatus.OK.value(),
                HttpStatus.OK.name(),
                HttpStatus.OK.getReasonPhrase(),
                memberQueryService.verifyToken(claims));
    }

    /**
     * 현재 로그인한 회원의 정보를 조회합니다.
     *
     * @param member 인증된 회원
     * @return 내정보 응답
     */
    @GetMapping("/me")
    public CommonResponse<MemberMeResponse> me(@AuthenticationPrincipal final AuthenticatedMember member) {
        return new CommonResponse<>(
                HttpStatus.OK.value(),
                HttpStatus.OK.name(),
                HttpStatus.OK.getReasonPhrase(),
                memberQueryService.findMe(member.getId()));
    }
}
