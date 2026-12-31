package com.afico.integration;

import com.afico.domain.model.User.UserRole;
import com.afico.infrastructure.adapter.out.persistence.entity.Client;
import com.afico.support.IntegrationTest;
import io.minio.MinioClient;
import io.minio.StatObjectResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Una foto de perfil la abren su dueño, la oficina y el cobrador asignado a ese cliente. */
class FotosDePerfilTest extends IntegrationTest {

    @MockitoBean MinioClient storage;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void elAlmacenamientoResponde() throws Exception {
        StatObjectResponse stat = mock(StatObjectResponse.class);
        when(stat.contentType()).thenReturn("image/jpeg");
        when(stat.lastModified()).thenReturn(ZonedDateTime.now());
        when(storage.statObject(any())).thenReturn(stat);
        when(storage.getPresignedObjectUrl(any())).thenReturn("http://almacen.local/firmada");
    }

    @Test
    void laFotoDeUnUsuarioSoloLaAbrenElYLaOficina() throws Exception {
        var owner = login(UserRole.COBRADOR);
        String photo = upload(owner, null).name();

        assertThat(open(owner, photo)).isEqualTo(200);
        assertThat(open(login(UserRole.OPERADOR), photo)).isEqualTo(200);
        assertThat(open(login(UserRole.COBRADOR), photo)).isEqualTo(403);
    }

    @Test
    void laFotoDeUnClienteSoloLaAbrenLaOficinaYSuCobrador() throws Exception {
        var office = login(UserRole.OPERADOR);
        var assigned = login(UserRole.COBRADOR);
        var other = login(UserRole.COBRADOR);
        Client client = client();
        createLoan(login(UserRole.ADMIN), client, assigned.user());

        String photo = upload(office, client.getId()).name();

        assertThat(open(office, photo)).isEqualTo(200);
        assertThat(open(assigned, photo)).isEqualTo(200);
        assertThat(open(other, photo)).isEqualTo(403);
        assertThat(upload(other, client.getId()).status()).isEqualTo(403);
        assertThat(upload(assigned, client.getId()).status()).isEqualTo(200);

        jdbc.update("UPDATE loans SET status = 'OVERDUE' WHERE client_id = ?", client.getId());
        assertThat(open(assigned, photo)).isEqualTo(200);
        jdbc.update("UPDATE loans SET status = 'PAID' WHERE client_id = ?", client.getId());
        assertThat(open(assigned, photo)).isEqualTo(403);
        assertThat(upload(assigned, client.getId()).status()).isEqualTo(403);
        assertThat(open(office, photo)).isEqualTo(200);
    }

    @Test
    void unaFotoAnteriorSinDuenoSoloLaAbreLaOficina() {
        String old = "profile-images/3f0c2a9e-1111-2222-3333-444455556666.jpg";

        assertThat(open(login(UserRole.COBRADOR), old)).isEqualTo(403);
        assertThat(open(login(UserRole.GERENTE), old)).isEqualTo(200);
    }

    private record Upload(int status, String name) {
    }

    private Upload upload(Session session, Long clientId) throws Exception {
        var request = multipart("/api/v1/files/profile-image")
                .file(new MockMultipartFile("file", "foto.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                .header("Authorization", "Bearer " + session.token());
        if (clientId != null) {
            request.param("clientId", clientId.toString());
        }
        MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
        return new Upload(response.getStatus(), response.getStatus() == 200
                ? json.readTree(response.getContentAsString()).path("objectName").asText() : null);
    }

    private int open(Session session, String objectName) {
        return call(HttpMethod.GET, "/api/v1/files/presigned-url?objectName=" + objectName, session.token(), null)
                .status();
    }
}
