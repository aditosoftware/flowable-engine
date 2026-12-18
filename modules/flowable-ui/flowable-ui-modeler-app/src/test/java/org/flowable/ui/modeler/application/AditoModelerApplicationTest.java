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
package org.flowable.ui.modeler.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.flowable.aditoDataService.AditoDeploymentService;
import org.flowable.aditoDataService.EntityDataService;
import org.flowable.aditoDataService.JditoProcessService;
import org.flowable.aditoDataService.model.ConsumerDataModel;
import org.flowable.aditoDataService.model.ProcessDeployment;
import org.flowable.aditoDataService.model.TaskFormField;
import org.flowable.ui.common.model.RemoteToken;
import org.flowable.ui.common.model.RemoteUser;
import org.flowable.ui.common.security.CookieConstants;
import org.flowable.ui.common.security.DefaultPrivileges;
import org.flowable.ui.common.service.idm.RemoteIdmService;
import org.flowable.ui.modeler.serviceapi.ModelService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest(classes = FlowableModelerApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AditoModelerApplicationTest {

    private static final String BPMN_XML = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
        + "<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" "
        + "targetNamespace=\"http://www.flowable.org/processdef\">"
        + "<process id=\"aditoImportTest\" name=\"ADITO Import Test\" isExecutable=\"true\">"
        + "<startEvent id=\"start\"/><sequenceFlow id=\"flow1\" sourceRef=\"start\" targetRef=\"end\"/>"
        + "<endEvent id=\"end\"/>"
        + "</process></definitions>";

    @LocalServerPort
    private int serverPort;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ConfigurableEnvironment environment;

    @Autowired
    private ModelService modelService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RemoteIdmService remoteIdmService;

    @MockBean
    private AditoDeploymentService aditoDeploymentService;

    @MockBean
    private EntityDataService entityDataService;

    @MockBean
    private JditoProcessService jditoProcessService;

    private final Map<String, RemoteUser> users = new HashMap<>();
    private final Map<String, RemoteToken> tokens = new HashMap<>();

    @BeforeEach
    void setUp() {
        RemoteUser admin = remoteUser("test-admin", List.of(DefaultPrivileges.ACCESS_REST_API, DefaultPrivileges.ACCESS_MODELER));
        RemoteUser modeler = remoteUser("test-modeler", List.of(DefaultPrivileges.ACCESS_MODELER));
        RemoteUser anyUser = remoteUser("test-user", Collections.emptyList());
        users.put("admin", admin);
        users.put("modeler", modeler);
        users.put("user", anyUser);
        users.put("test-admin", admin);
        users.put("test-modeler", modeler);
        users.put("test-user", anyUser);

        when(remoteIdmService.authenticateUser(anyString(), anyString()))
            .thenAnswer(invocation -> users.get(invocation.getArgument(0, String.class)));
        when(remoteIdmService.getUser(anyString()))
            .thenAnswer(invocation -> users.get(invocation.getArgument(0, String.class)));
        when(remoteIdmService.getToken(anyString()))
            .thenAnswer(invocation -> tokens.get(invocation.getArgument(0, String.class)));
        tokens.put("admin-token", remoteToken("admin-token", "test-admin", "admin-value"));
        tokens.put("modeler-token", remoteToken("modeler-token", "test-modeler", "modeler-value"));
        tokens.put("user-token", remoteToken("user-token", "test-user", "user-value"));

        when(aditoDeploymentService.getProcessDefinitionUrl()).thenReturn("http://localhost:8080/core/WorkflowDefinition/filter");
        when(entityDataService.getConsumers()).thenReturn(List.of(new ConsumerDataModel()));
        when(jditoProcessService.getProcesses()).thenReturn(Map.of("TestProcess", "Test Process"));
        when(jditoProcessService.getVariables(eq("TestProcess"), eq("{\"field\":\"value\"}"))).thenReturn(List.of(new TaskFormField()));
    }

    @Test
    void contextShouldLoadWithAditoModelerConfiguration() {
        assertThat(modelService).isNotNull();
        assertThat(environment.getProperty("spring.liquibase.enabled")).isEqualTo("false");
        assertThat(environment.getProperty("flowable.rest.app.authentication-mode")).isEqualTo("any-user");
        assertThat(environment.getProperty("flowable.modeler.app.rest-enabled")).isEqualTo("true");
        assertThat(new ClassPathResource("static/modeler/index.html").exists()).isTrue();
        assertThat(new ClassPathResource("static/modeler/images/adito_logo144.png").exists()).isTrue();
    }

    @Test
    void unauthenticatedApiRequestShouldReturnUnauthorized() {
        ResponseEntity<String> response = restTemplate.getForEntity(url("/flowable-modeler/api/editor/models"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void anyUserShouldBeAbleToAccessApiInAditoAnyUserMode() {
        ResponseEntity<String> response = restTemplate.exchange(
            url("/flowable-modeler/api/editor/models"), HttpMethod.GET, new HttpEntity<>(headers("user", "pw")), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"data\"");
    }

    @Test
    void unauthenticatedAppRestRequestShouldRedirectToIdmLogin() {
        ResponseEntity<String> response = restTemplate.getForEntity(url("/flowable-modeler/modeler-app/rest/stencil-sets/editor"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getHeaders().getFirst(HttpHeaders.LOCATION))
            .startsWith("http://localhost:18081/flowable-idm/idm/#/login?redirectOnAuthSuccess=true&redirectUrl=");
    }

    @Test
    void aditoCustomRestEndpointsShouldBeReachableUnderModelerAppPath() {
        ResponseEntity<String> urlResponse = restTemplate.exchange(
            url("/flowable-modeler/modeler-app/rest/adito-process-definition-url"), HttpMethod.GET,
            new HttpEntity<>(cookieHeaders("modeler-token", "modeler-value")), String.class);
        assertThat(urlResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(urlResponse.getBody()).isEqualTo("http://localhost:8080/core/WorkflowDefinition/filter");

        ResponseEntity<String> consumersResponse = restTemplate.exchange(
            url("/flowable-modeler/modeler-app/rest/consumers"), HttpMethod.GET,
            new HttpEntity<>(cookieHeaders("modeler-token", "modeler-value")), String.class);
        assertThat(consumersResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(consumersResponse.getBody()).isNotNull();

        ResponseEntity<String> processesResponse = restTemplate.exchange(
            url("/flowable-modeler/modeler-app/rest/jditoprocesses"), HttpMethod.GET,
            new HttpEntity<>(cookieHeaders("modeler-token", "modeler-value")), String.class);
        assertThat(processesResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(processesResponse.getBody()).contains("TestProcess");

        ResponseEntity<String> variablesResponse = restTemplate.exchange(
            URI.create(url("/flowable-modeler/modeler-app/rest/taskvariables")
                + "?jditoProcess=TestProcess&currentValues=%7B%22field%22%3A%22value%22%7D"),
            HttpMethod.GET, new HttpEntity<>(cookieHeaders("modeler-token", "modeler-value")), String.class);
        assertThat(variablesResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(jditoProcessService).getVariables("TestProcess", "{\"field\":\"value\"}");
    }

    @Test
    void importProcessXmlEndpointShouldCreateModel() throws Exception {
        HttpHeaders headers = headers("admin", "test");
        headers.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<String> response = restTemplate.exchange(
            url("/flowable-modeler/api/editor/import-process-xml"), HttpMethod.POST,
            new HttpEntity<>(BPMN_XML, headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.path("key").asText()).isEqualTo("aditoImportTest");
        assertThat(body.path("name").asText()).isEqualTo("ADITO Import Test");
        assertThat(body.path("id").asText()).isNotBlank();
    }

    @Test
    void deployProcessEndpointShouldDelegateToAditoDeploymentService() throws Exception {
        HttpHeaders headers = headers("admin", "test");
        headers.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<String> importResponse = restTemplate.exchange(
            url("/flowable-modeler/api/editor/import-process-xml"), HttpMethod.POST,
            new HttpEntity<>(BPMN_XML, headers), String.class);
        String modelId = objectMapper.readTree(importResponse.getBody()).path("id").asText();

        when(aditoDeploymentService.deployProcess(anyString())).thenReturn(new ProcessDeployment(""));

        ResponseEntity<String> response = restTemplate.exchange(
            url("/flowable-modeler/modeler-app/rest/process-deploy/" + modelId), HttpMethod.POST,
            new HttpEntity<>(cookieHeaders("modeler-token", "modeler-value")), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(aditoDeploymentService).deployProcess(anyString());
    }

    private String url(String path) {
        return "http://localhost:" + serverPort + path;
    }

    private static RemoteUser remoteUser(String id, List<String> privileges) {
        RemoteUser user = new RemoteUser();
        user.setId(id);
        user.setPrivileges(privileges);
        return user;
    }

    private static RemoteToken remoteToken(String id, String userId, String value) {
        RemoteToken token = new RemoteToken();
        token.setId(id);
        token.setUserId(userId);
        token.setValue(value);
        token.setTokenDate(new Date());
        return token;
    }

    private static HttpHeaders cookieHeaders(String tokenId, String tokenValue) {
        HttpHeaders headers = new HttpHeaders();
        String auth = tokenId + ":" + tokenValue;
        headers.set(HttpHeaders.COOKIE, CookieConstants.COOKIE_NAME + "="
            + Base64.getEncoder().encodeToString(auth.getBytes()));
        return headers;
    }

    private static HttpHeaders headers(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION,
            "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes()));
        return headers;
    }
}
