/* Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.flowable.ui.idm.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;

import org.flowable.idm.api.IdmIdentityService;
import org.flowable.idm.api.Privilege;
import org.flowable.idm.api.User;
import org.flowable.ui.common.security.DefaultPrivileges;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

@SpringBootTest(classes = FlowableIdmApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AditoIdmApplicationTest {

    @LocalServerPort
    private int serverPort;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ConfigurableEnvironment environment;

    @Autowired
    private IdmIdentityService idmIdentityService;

    @Test
    void contextShouldLoadWithAditoIdmConfiguration() {
        assertThat(environment.getProperty("flowable.rest.app.authentication-mode")).isEqualTo("verify-privilege");
        assertThat(new ClassPathResource("static/idm/index.html").exists()).isTrue();
        assertThat(new ClassPathResource("static/idm/scripts/app-cfg.js").exists()).isTrue();

        User admin = idmIdentityService.createUserQuery().userId("admin").singleResult();
        assertThat(admin).isNotNull();
        assertThat(idmIdentityService.createPrivilegeQuery().userId("admin").list())
            .extracting(Privilege::getName)
            .contains(DefaultPrivileges.ACCESS_IDM, DefaultPrivileges.ACCESS_REST_API,
                DefaultPrivileges.ACCESS_MODELER, DefaultPrivileges.ACCESS_ADMIN);
    }

    @Test
    void defaultAdminShouldBeAbleToAuthenticate() {
        ResponseEntity<String> response = authenticate("admin", "test");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void authenticationWithWrongPasswordShouldFail() {
        ResponseEntity<String> response = authenticate("admin", "wrong");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void authenticatedAdminShouldBeAbleToAccessRestApi() {
        ResponseEntity<String> response = restTemplate.exchange(
            url("/flowable-idm/api/idm/users/admin"), HttpMethod.GET, new HttpEntity<>(basicHeaders("admin", "test")), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"id\":\"admin\"");
    }

    @Test
    void userWithoutRestPrivilegeShouldNotBeAbleToAccessRestApi() {
        User user = idmIdentityService.newUser("plain-user");
        user.setPassword("pw");
        idmIdentityService.saveUser(user);

        ResponseEntity<String> response = restTemplate.exchange(
            url("/flowable-idm/api/idm/users/admin"), HttpMethod.GET, new HttpEntity<>(basicHeaders("plain-user", "pw")), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unauthenticatedAppRestRequestShouldRedirectToLogin() {
        ResponseEntity<String> response = restTemplate.getForEntity(url("/flowable-idm/idm-app/rest/admin/groups"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getHeaders().getFirst(HttpHeaders.LOCATION)).endsWith("/flowable-idm/idm/#/login");
    }

    private ResponseEntity<String> authenticate(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("j_username", username);
        form.add("j_password", password);
        return restTemplate.postForEntity(url("/flowable-idm/app/authentication"), new HttpEntity<>(form, headers), String.class);
    }

    private String url(String path) {
        return "http://localhost:" + serverPort + path;
    }

    private static HttpHeaders basicHeaders(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION,
            "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes()));
        return headers;
    }
}
