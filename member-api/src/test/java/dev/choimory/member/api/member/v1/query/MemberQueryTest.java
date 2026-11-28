package dev.choimory.member.api.member.v1.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.choimory.member.api.TestcontainersConfiguration;
import dev.choimory.member.api.config.properties.JwtProperties;
import dev.choimory.member.api.jwt.v1.command.util.JwtProvider;
import dev.choimory.member.api.member.v1.command.payload.request.MemberJoinRequest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 토큰 검증 API(GET /v1/member/token/verify)와 내정보 조회 API(GET /v1/member/me) 통합 테스트입니다.
 * 실제 PostgreSQL과 Redis(Testcontainers)로 가입, 로그인, 로그아웃과 그 이후의 조회를 확인합니다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class MemberQueryTest {

    private static final String PASSWORD = "Password1!"; // 테스트 회원 비밀번호
    private static final String VERIFY_PATH = "/v1/member/token/verify"; // 토큰 검증 경로
    private static final String ME_PATH = "/v1/member/me"; // 내정보 조회 경로

    @Autowired
    private MockMvc mockMvc; // MockMvc

    @Autowired
    private ObjectMapper objectMapper; // JSON 변환

    @Autowired
    private JdbcTemplate jdbc; // JDBC 템플릿

    @Autowired
    private StringRedisTemplate redisTemplate; // Redis 접근

    @Autowired
    private JwtProvider jwtProvider; // JWT 생성

    @Autowired
    private JwtProperties jwtProperties; // JWT 설정

    /**
     * 테스트 데이터를 정리합니다. 권한 기본 데이터(V3)는 남겨 둡니다.
     */
    @BeforeEach
    @AfterEach
    void cleanUp() {
        jdbc.execute("truncate table member_authority, member cascade");
        redisTemplate.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    /**
     * 유효한 Access Token이면 200과 회원 ID, 만료 정보를 응답합니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void verifyReturnsValidForActiveToken() throws Exception {
        join("a@a.com", "nick1");
        String access = loginData("a@a.com").get("accessToken").asText();
        String memberId = memberId("a@a.com");

        mockMvc.perform(get(VERIFY_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.name").value("OK"))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.memberId").value(memberId))
                .andExpect(jsonPath("$.data.expiresAt").exists())
                .andExpect(jsonPath("$.data.expiresIn").isNumber());
    }

    /**
     * 토큰이 없거나 Bearer 방식이 아니면 401 UNAUTHORIZED입니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void verifyWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get(VERIFY_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.name").value("UNAUTHORIZED"));
        mockMvc.perform(get(VERIFY_PATH).header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.name").value("UNAUTHORIZED"));
    }

    /**
     * 만료된 토큰은 401 TOKEN_EXPIRED, 위조된 토큰과 Refresh Token은 401 INVALID_TOKEN입니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void verifyRejectsExpiredForgedAndRefreshTokens() throws Exception {
        JwtProvider expiring = new JwtProvider(new JwtProperties(
                jwtProperties.secret(),
                jwtProperties.issuer(),
                Duration.ofSeconds(-10),
                jwtProperties.refreshExpiration()));
        String expired =
                expiring.createAccessToken("member-1", List.of("MEMBER")).token();
        mockMvc.perform(get(VERIFY_PATH).header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.name").value("TOKEN_EXPIRED"));

        // 서명이 다른 토큰과 Access 자리의 Refresh Token은 INVALID_TOKEN이다.
        String forged = new JwtProvider(new JwtProperties(
                        "forged-secret-key-forged-secret-key-0123456789",
                        jwtProperties.issuer(),
                        jwtProperties.accessExpiration(),
                        jwtProperties.refreshExpiration()))
                .createAccessToken("member-1", List.of("MEMBER"))
                .token();
        for (String token : List.of(
                "not-a-jwt", forged, jwtProvider.createRefreshToken("member-1").token())) {
            mockMvc.perform(get(VERIFY_PATH).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.name").value("INVALID_TOKEN"));
        }
    }

    /**
     * 로그아웃해 블랙리스트에 오른 Access Token은 검증과 내정보 조회 모두 401 INVALID_TOKEN입니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void blacklistedTokenIsRejected() throws Exception {
        join("a@a.com", "nick1");
        JsonNode tokens = loginData("a@a.com");
        String access = tokens.get("accessToken").asText();

        // 로그아웃 전에는 통과한다.
        mockMvc.perform(get(VERIFY_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                .andExpect(status().isOk());

        // 로그아웃한 뒤에는 거부된다.
        mockMvc.perform(post("/v1/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer(access))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "refreshToken", tokens.get("refreshToken").asText()))))
                .andExpect(status().isOk());
        mockMvc.perform(get(VERIFY_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.name").value("INVALID_TOKEN"));
        mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.name").value("INVALID_TOKEN"));
    }

    /**
     * 브라우저의 preflight(OPTIONS)는 허용 Origin이면 통과하고, Origin 없는 서버 호출도 정상 처리됩니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void corsPreflightAndServerToServerCall() throws Exception {
        join("a@a.com", "nick1");
        String access = loginData("a@a.com").get("accessToken").asText();

        // 허용 Origin의 preflight는 인증 없이 통과한다.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options(VERIFY_PATH)
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk());

        // Origin 헤더가 없는 서버-서버 호출은 정상 처리된다.
        mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                .andExpect(status().isOk());
    }

    /**
     * 내정보는 필요한 필드만 응답하고 비밀번호 등 민감정보는 포함하지 않습니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void meReturnsOwnInfoWithoutSensitiveFields() throws Exception {
        join("a@a.com", "nick1");
        String access = loginData("a@a.com").get("accessToken").asText();

        String body = mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(memberId("a@a.com")))
                .andExpect(jsonPath("$.data.email").value("a@a.com"))
                .andExpect(jsonPath("$.data.nickname").value("nick1"))
                .andExpect(jsonPath("$.data.status").value("ACTIVATE"))
                .andExpect(jsonPath("$.data.authorities[0]").value("MEMBER"))
                .andExpect(jsonPath("$.data.createdAt").exists())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.deletedAt").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 비밀번호 원문과 해시가 응답 어디에도 없어야 한다.
        String hash = jdbc.queryForObject("select password from member where email = 'a@a.com'", String.class);
        assertThat(body).doesNotContain(PASSWORD).doesNotContain(hash);
    }

    /**
     * 토큰이 없거나 만료된 경우 내정보 조회는 401입니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void meRequiresValidToken() throws Exception {
        mockMvc.perform(get(ME_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.name").value("UNAUTHORIZED"));
    }

    /**
     * 토큰은 유효해도 회원이 삭제되었거나 정지·비활성 상태이면 401 INVALID_TOKEN입니다.
     *
     * @throws Exception MockMvc 수행 중 발생
     */
    @Test
    void meRejectsDeletedOrNonActiveMember() throws Exception {
        join("a@a.com", "nick1");
        join("b@b.com", "nick2");
        String accessA = loginData("a@a.com").get("accessToken").asText();
        String accessB = loginData("b@b.com").get("accessToken").asText();

        // 정지 상태로 바꾼 회원과 soft delete한 회원은 조회할 수 없다.
        jdbc.update("update member set status = 'SUSPENDED' where email = 'a@a.com'");
        jdbc.update("update member set deleted_at = now() where email = 'b@b.com'");
        for (String access : List.of(accessA, accessB)) {
            mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, bearer(access)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.name").value("INVALID_TOKEN"));
        }
    }

    /**
     * Bearer 헤더 값을 만듭니다.
     *
     * @param token 토큰
     * @return Bearer 헤더 값
     */
    private String bearer(String token) {
        return "Bearer " + token;
    }

    /**
     * 이메일의 회원 ID를 조회합니다.
     *
     * @param email 이메일
     * @return 회원 ID
     */
    private String memberId(String email) {
        return jdbc.queryForObject("select id from member where email = ?", String.class, email);
    }

    /**
     * 회원가입 API로 회원을 만듭니다.
     *
     * @param email 이메일
     * @param nickname 닉네임
     * @throws Exception MockMvc 수행 중 발생
     */
    private void join(String email, String nickname) throws Exception {
        MemberJoinRequest request = MemberJoinRequest.builder()
                .email(email)
                .password(PASSWORD)
                .nickname(nickname)
                .build();
        mockMvc.perform(post("/v1/member/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    /**
     * 로그인하고 응답의 data(토큰)를 반환합니다.
     *
     * @param email 이메일
     * @return 로그인 응답의 data
     * @throws Exception MockMvc 수행 중 발생
     */
    private JsonNode loginData(String email) throws Exception {
        ResultActions result = mockMvc.perform(post("/v1/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk());
        return objectMapper
                .readTree(result.andReturn().getResponse().getContentAsString())
                .get("data");
    }
}
