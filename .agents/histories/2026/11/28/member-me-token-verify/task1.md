# 목차

- [개요](#개요)
- [구현 내용](#구현-내용)

---

# 개요

- plan1의 추천안대로 토큰 검증 API와 내정보 조회 API를 구현함

---

# 구현 내용

> plan1 빈문서에 지금내용 작성하고 추천대로 진행해줘

## 답변

### 코드

- `MemberTokenVerifyResponse`, `MemberMeResponse` 추가 (`member/v1/query/payload/response`)
- `MemberQueryController`: `GET /v1/member/token/verify`(JWT 필터가 요청 속성에 담은 클레임 사용), `GET /v1/member/me`
- `MemberQueryService`: 검증 응답 변환, 내정보 조회(`ACTIVATE`가 아니거나 없으면 `INVALID_TOKEN`), 읽기 전용 트랜잭션
- `MemberQueryHandler`: 기존 `MemberRepository.findWithAuthoritiesById` 재사용
- `SecurityConfig`, `CorsConfig`는 변경 없음 (`anyRequest().authenticated()`로 이미 보호)

### 문서

- `docs/api/v1/choimory-dev-member-api-member-v1.json`: 두 경로, 스키마, `bearerAuth` 보안 스킴 추가
- `README.md`: API 표, 구조, 테스트 목록 반영

### 테스트

- `MemberQueryTest`(통합), `MemberQueryResponsesTest`(단위) 추가, `./gradlew test` 전체 통과
- 컨트롤러에서 `@RequestAttribute`는 상수 표현식이 아니라 컴파일되지 않아 `HttpServletRequest`로 속성을 읽음
