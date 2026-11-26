package ru.itmo.is.support;

import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Обёртка над {@link TestRestTemplate} (PLAYBOOK §10.2): все пути идут через
 * {@code /api/...}; при {@code expectedStatus} статус проверяется сразу, чтобы
 * диагностика падения содержала тело ответа.
 */
public final class ApiTestClient {

    private final TestRestTemplate rest;
    private final String token;

    public ApiTestClient(TestRestTemplate rest) {
        this(rest, null);
    }

    private ApiTestClient(TestRestTemplate rest, String token) {
        this.rest = rest;
        this.token = token;
    }

    public ApiTestClient withToken(String accessToken) {
        return new ApiTestClient(rest, accessToken);
    }

    public ApiTestClient loginAs(String email, String password) {
        return withToken(login(email, password));
    }

    /** {@code POST /api/auth/login} → accessToken (FR-AUTH-2). */
    public String login(String email, String password) {
        String accessToken = loginJson(email, password).text("accessToken");
        assertThat(accessToken).as("accessToken в ответе POST /api/auth/login").isNotBlank();
        return accessToken;
    }

    /** Полный ответ {@code POST /api/auth/login} (TokenResponse, FR-AUTH-2). */
    public JsonBody loginJson(String email, String password) {
        return postJson("/auth/login", Map.of("email", email, "password", password), 200);
    }

    /** {@code POST /api/auth/client/register} → 201 TokenResponse (FR-AUTH-1). */
    public JsonBody registerClient(String name, String email, String password) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("password", password);
        return postJson("/auth/client/register", body, 201);
    }

    /** {@code POST /api/auth/refresh} → 200 TokenResponse (FR-AUTH-3). */
    public JsonBody refresh(String refreshToken) {
        return postJson("/auth/refresh", Map.of("refreshToken", refreshToken), 200);
    }

    /** {@code POST /api/auth/logout} → 204 (FR-AUTH-4). */
    public void logout(String accessToken, String refreshToken) {
        withToken(accessToken).post("/auth/logout", Map.of("refreshToken", refreshToken), 204);
    }

    /** {@code POST /api/employees} → 201 EmployeeResponse (FR-EMP-1). */
    public JsonBody createEmployee(String managerToken, Map<String, Object> body) {
        return withToken(managerToken).postJson("/employees", body, 201);
    }

    public String url(String path) {
        return "/api" + path;
    }

    public ResponseEntity<String> get(String path) {
        return exchange(HttpMethod.GET, path, null, null);
    }

    public ResponseEntity<String> get(String path, int expectedStatus) {
        return exchange(HttpMethod.GET, path, null, expectedStatus);
    }

    public ResponseEntity<String> post(String path, Object body) {
        return exchange(HttpMethod.POST, path, body, null);
    }

    public ResponseEntity<String> post(String path, Object body, int expectedStatus) {
        return exchange(HttpMethod.POST, path, body, expectedStatus);
    }

    public ResponseEntity<String> put(String path, Object body, int expectedStatus) {
        return exchange(HttpMethod.PUT, path, body, expectedStatus);
    }

    public ResponseEntity<String> patch(String path, Object body, int expectedStatus) {
        return exchange(HttpMethod.PATCH, path, body, expectedStatus);
    }

    public ResponseEntity<String> delete(String path, int expectedStatus) {
        return exchange(HttpMethod.DELETE, path, null, expectedStatus);
    }

    public ResponseEntity<String> exchange(HttpMethod method, String path, Object body,
                                           Integer expectedStatus) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON, MediaType.ALL));
        if (token != null) {
            headers.setBearerAuth(token);
        }
        HttpEntity<Object> entity = body == null
                ? new HttpEntity<>(headers)
                : new HttpEntity<>(body, headers);

        ResponseEntity<String> response = rest.exchange(url(path), method, entity, String.class);
        if (expectedStatus != null) {
            assertThat(response.getStatusCode().value())
                    .as("%s %s: неожиданный HTTP-статус; тело ответа: %s",
                            method, url(path), response.getBody())
                    .isEqualTo(expectedStatus);
        }
        return response;
    }

    public JsonBody json(ResponseEntity<String> response) {
        return JsonBody.of(response);
    }

    public JsonBody getJson(String path, int expectedStatus) {
        return JsonBody.of(get(path, expectedStatus));
    }

    public JsonBody postJson(String path, Object body, int expectedStatus) {
        return JsonBody.of(post(path, body, expectedStatus));
    }
}