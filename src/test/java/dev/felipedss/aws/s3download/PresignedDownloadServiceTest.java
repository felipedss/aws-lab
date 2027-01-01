package dev.felipedss.aws.s3download;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.URL;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

class PresignedDownloadServiceTest {

    private static final String BUCKET = "invoices";
    private static final String KEY = "users/42/7f3a9c1e";
    private static final Duration EXPIRES_IN = Duration.ofMinutes(5);

    private final S3Presigner presigner = mock(S3Presigner.class);
    private final PresignedDownloadService service = new PresignedDownloadService(presigner);
    private URL signedUrl;

    @BeforeEach
    void stubPresigner() throws Exception {
        signedUrl = URI.create("https://invoices.s3.amazonaws.com/signed").toURL();
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(signedUrl);
        when(presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);
    }

    @Test
    void returnsUrlSignedForBucketKeyAndExpiration() {
        assertEquals(signedUrl, service.createDownloadUrl(BUCKET, KEY, EXPIRES_IN));

        GetObjectPresignRequest request = capturedRequest();
        assertEquals(BUCKET, request.getObjectRequest().bucket());
        assertEquals(KEY, request.getObjectRequest().key());
        assertEquals(EXPIRES_IN, request.signatureDuration());
        assertNull(request.getObjectRequest().responseContentDisposition());
    }

    @Test
    void fileNameIsSentAsAttachment() {
        assertEquals(
                signedUrl, service.createDownloadUrl(BUCKET, KEY, EXPIRES_IN, "invoice 2027-01.pdf"));

        GetObjectPresignRequest request = capturedRequest();
        assertEquals(BUCKET, request.getObjectRequest().bucket());
        assertEquals(KEY, request.getObjectRequest().key());
        assertEquals(EXPIRES_IN, request.signatureDuration());
        assertEquals(
                "attachment; filename=\"invoice 2027-01.pdf\"",
                request.getObjectRequest().responseContentDisposition());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void rejectsBlankBucketAndKey(String blank) {
        assertRejected(() -> service.createDownloadUrl(blank, KEY, EXPIRES_IN));
        assertRejected(() -> service.createDownloadUrl(BUCKET, blank, EXPIRES_IN));
        assertRejected(() -> service.createDownloadUrl(blank, KEY, EXPIRES_IN, "a.pdf"));
        assertRejected(() -> service.createDownloadUrl(BUCKET, blank, EXPIRES_IN, "a.pdf"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"PT-1M", "PT0S", "PT59.999S", "PT1H0.001S"})
    void rejectsExpirationOutOfRange(Duration expiresIn) {
        assertRejected(() -> service.createDownloadUrl(BUCKET, KEY, expiresIn));
        assertRejected(() -> service.createDownloadUrl(BUCKET, KEY, expiresIn, "a.pdf"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT1M", "PT1H"})
    void acceptsExpirationLimits(Duration expiresIn) {
        assertDoesNotThrow(() -> service.createDownloadUrl(BUCKET, KEY, expiresIn));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "a\".pdf", "a\n.pdf", "a\r.pdf", "../a.pdf", "a\\b.pdf"})
    void rejectsUnsafeFileName(String fileName) {
        assertRejected(() -> service.createDownloadUrl(BUCKET, KEY, EXPIRES_IN, fileName));
    }

    private GetObjectPresignRequest capturedRequest() {
        ArgumentCaptor<GetObjectPresignRequest> request =
                ArgumentCaptor.forClass(GetObjectPresignRequest.class);
        verify(presigner).presignGetObject(request.capture());
        return request.getValue();
    }

    private void assertRejected(Executable call) {
        assertThrows(IllegalArgumentException.class, call);
        verifyNoInteractions(presigner);
    }
}
