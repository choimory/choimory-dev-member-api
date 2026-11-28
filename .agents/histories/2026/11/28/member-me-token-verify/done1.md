# 목차

- [작업 완료 요약](#작업-완료-요약)

---

# 작업 완료 요약

- `GET /v1/member/token/verify`: Access Token 유효 여부 확인. 서명, 만료, 종류, 블랙리스트 검증 후 `valid`, `memberId`, `expiresAt`, `expiresIn` 응답. 실패는 401 `UNAUTHORIZED`/`TOKEN_EXPIRED`/`INVALID_TOKEN`, Redis 장애는 500
- `GET /v1/member/me`: 내정보 조회. 비밀번호, 삭제 일시, 정지 이력, 약관은 제외. 회원이 없거나 로그인할 수 없는 상태면 `INVALID_TOKEN`
- JWT는 HS256 대칭키라 프론트는 공개키로 검증할 수 없고 verify API를 호출해야 함. Access Token 30분
- OpenAPI 문서와 README 반영, 테스트 전체 통과
