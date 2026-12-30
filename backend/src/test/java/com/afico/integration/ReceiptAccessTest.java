package com.afico.integration;

import com.afico.domain.model.User.UserRole;
import com.afico.support.IntegrationTest;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectResponse;
import okhttp3.Headers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayInputStream;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Un cobrador solo abre los comprobantes que subió; la oficina, todos. El almacenamiento está simulado. */
class ReceiptAccessTest extends IntegrationTest {

    @MockitoBean MinioClient storage;

    @BeforeEach
    void elAlmacenamientoResponde() throws Exception {
        StatObjectResponse stat = mock(StatObjectResponse.class);
        when(stat.contentType()).thenReturn("image/jpeg");
        when(stat.lastModified()).thenReturn(ZonedDateTime.now());
        when(storage.statObject(any())).thenReturn(stat);
        when(storage.getObject(any())).thenAnswer(call ->
                new GetObjectResponse(Headers.of(), "b", "r", "o", new ByteArrayInputStream(new byte[] {1})));
        when(storage.getPresignedObjectUrl(any())).thenReturn("http://almacen.local/firmada");
    }

    @Test
    void unCobradorNoAbreElComprobanteDeOtro() throws Exception {
        var owner = login(UserRole.COBRADOR);
        var other = login(UserRole.COBRADOR);
        var office = login(UserRole.OPERADOR);
        String receipt = upload(owner);

        for (var allowed : new Session[] {owner, office}) {
            assertThat(presigned(allowed, receipt)).isEqualTo(200);
            assertThat(download(allowed, receipt)).isEqualTo(200);
        }
        assertThat(presigned(other, receipt)).isEqualTo(403);
        assertThat(download(other, receipt)).isEqualTo(403);
    }

    @Test
    void unComprobanteSinDuenoSoloLoAbreLaOficina() {
        String old = "payment-receipts/3f0c2a9e-1111-2222-3333-444455556666.jpg";
        assertThat(presigned(login(UserRole.COBRADOR), old)).isEqualTo(403);
        assertThat(presigned(login(UserRole.OPERADOR), old)).isEqualTo(200);
    }

    private String upload(Session session) throws Exception {
        var response = mvc.perform(multipart("/api/v1/files/payment-receipt")
                        .file(new MockMultipartFile("file", "ticket.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                        .header("Authorization", "Bearer " + session.token()))
                .andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        ArgumentCaptor<PutObjectArgs> stored = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(storage).putObject(stored.capture());
        String name = json.readTree(response.getContentAsString()).path("objectName").asText();
        assertThat(name).startsWith("payment-receipts/").isEqualTo(stored.getValue().object());
        return name;
    }

    private int presigned(Session session, String objectName) {
        return call(HttpMethod.GET, "/api/v1/files/presigned-url?objectName=" + objectName, session.token(), null).status();
    }

    private int download(Session session, String objectName) {
        return call(HttpMethod.GET, "/api/v1/files/download/" + objectName, session.token(), null).status();
    }
}
