# 목차

- [개요](#개요)
- [토큰 검증 API와 내정보 조회 API 추가 계획](#토큰-검증-api와-내정보-조회-api-추가-계획)

---

# 개요

- 프론트(`choimory-dev-front`, Next.js 16)의 서버(`proxy.ts`)가 보호 페이지 요청마다 Access Token 유효 여부를 서버에서 판단(200/401)하고, 로그인한 회원 정보를 보여주기 위해 member-api에 API 2개가 필요함
- 토큰 검증 API(GET)와 내정보 조회 API(GET)를 추가
- 기존 인증 코드(JwtProvider, JwtAuthenticationFilter, SecurityConfig, JwtRepository), 공통 응답, OpenAPI 문서(`docs/api/v1`), 백엔드 규칙을 참고해 진행

---

# 토큰 검증 API와 내정보 조회 API 추가 계획

> 이 저장소(member-api)에 API 2개를 추가해야 해. 1. 토큰 검증 API: Access Token(`Authorization: Bearer ...`)이 유효한지 판단하는 가벼운 API. 프론트의 Next.js 서버(`proxy.ts`)가 보호 페이지 요청마다 서버에서 호출해 200/401로 로그인 여부를 판단할 용도라서 응답이 빠르고 부수효과가 없어야 해. 서명/만료 검증은 물론 로그아웃으로 블랙리스트에 오른 Access Token도 거부해야 해. 2. 내정보 조회 API: 현재 로그인한 회원의 정보를 돌려주는 인증 필요 API(GET). 비밀번호/해시 등 민감정보는 절대 포함하지 말고 DTO로 필요한 필드만 노출해. (엔드포인트, DTO, 상태/errorName, Security/CORS/서버-서버 호출, OpenAPI 갱신, 테스트 계획, histories 계획, JWT 알고리즘/키/만료/블랙리스트 조사를 요청함)

## 답변

조사 후 아래 계획을 제안했고, "추천대로 진행"하라는 지시에 따라 추천안으로 확정한다.

## 조사 결과

- 서명: HS256(대칭키). 키는 환경변수 `jwt-secret`(32바이트 이상). 대칭키이므로 프론트가 공개키로 검증할 수 없고 서버 호출로 검증해야 함
- 만료: Access Token 30분(`jwt.access-expiration`), Refresh Token 14일. 응답 `accessExpiresIn`이 약 1799초로 보이는 것은 발급~응답 사이 경과 시간
- 블랙리스트: Redis `blacklist:{jti}`, TTL은 토큰 잔여 만료 시간. Refresh Token은 `refresh:{memberId}:{jti}`
- 보호 경로: `SecurityConfig`가 POST `/v1/member/join`, `/v1/login`, `/v1/logout`, `/v1/member/reissue`와 health만 허용하고 `anyRequest().authenticated()`. 운영 인증 필요 API는 아직 없고 테스트용 `/test/whoami`만 있음
- `JwtAuthenticationFilter`가 서명, 만료, 종류, 블랙리스트를 모두 검증하고 SecurityContext와 요청 속성(`ACCESS_CLAIMS_ATTRIBUTE`)을 채움. 실패 시 401 `TOKEN_EXPIRED`/`INVALID_TOKEN`/`UNAUTHORIZED`, Redis 장애 시 500(fail-closed)
- CORS는 브라우저 전용 검사라 Next.js 서버 호출(Origin 없음)에는 영향 없음. GET과 Authorization 헤더는 이미 허용됨

## 확정한 결정 (추천안)

1. 검증 API 응답: `valid`, `memberId`, `expiresAt`, `expiresIn`
2. 내정보 응답에 프로필 이미지는 제외 (이미지 경로 정책 미정)
3. 유효 토큰이지만 회원이 없음/삭제/로그인 불가 상태면 `401 INVALID_TOKEN` (reissue와 일관)
4. OpenAPI는 기존 `choimory-dev-member-api-member-v1.json`에 추가하고 `bearerAuth` 보안 스킴 추가
5. 경로: `GET /v1/member/token/verify`, `GET /v1/member/me`

## API 설계

### GET /v1/member/token/verify

- Bearer Access Token 필수. 필터가 이미 검증하므로 컨트롤러는 인증 정보와 클레임만 읽어 응답 (DB 조회 없음, Redis 블랙리스트 확인 1회)
- 200: `{valid, memberId, expiresAt, expiresIn}`
- 401: `UNAUTHORIZED`(토큰 없음), `TOKEN_EXPIRED`, `INVALID_TOKEN`(위조, Refresh Token 사용, 블랙리스트), 500: Redis 장애

### GET /v1/member/me

- Bearer Access Token 필수. 토큰의 회원 ID로 조회
- 200: `{id, email, nickname, introduce, status, authorities, createdAt}` (password, deletedAt, 정지 이력, 약관 제외)
- 401: 토큰 오류 동일, 회원 없음/삭제/로그인 불가 상태는 `INVALID_TOKEN`

## 변경 파일

- 추가: `member/v1/query/payload/response/MemberTokenVerifyResponse.java`, `MemberMeResponse.java`
- 수정: `MemberQueryController`, `MemberQueryService`, `MemberQueryHandler`
- `SecurityConfig`, `CorsConfig`는 변경 없음 예상 (테스트로 확정)
- 문서: `docs/api/v1/choimory-dev-member-api-member-v1.json`, `README.md`

## 테스트 계획

- 통합: 정상, 토큰 없음, 만료, 위조, Refresh Token 사용, 로그아웃 후 블랙리스트, password 미노출, 삭제/비활성 회원
- 단위: 응답 객체 `from`, 핸들러, 서비스

## histories

- `.agents/histories/2026/11/28/member-me-token-verify/` 에 plan1, task1, done1 작성하고 calendar는 PLAN → TASK → DONE으로 갱신
