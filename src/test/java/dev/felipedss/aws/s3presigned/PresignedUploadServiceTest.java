package dev.felipedss.aws.s3presigned;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

class PresignedUploadServiceTest {

    private static final String BUCKET = "uploads";
    private static final String KEY = "users/42/avatar.png";
    private static final Duration EXPIRATION = Duration.ofMinutes(10);

    private final S3Presigner presigner = mock(S3Presigner.class);
    private final PresignedUploadService service = new PresignedUploadService(presigner);
    private URL signedUrl;

    @BeforeEach
    void stubPresigner() throws Exception {
        signedUrl = URI.create("https://uploads.s3.amazonaws.com/signed").toURL();
        PresignedPutObjectRequest presigned = mock(PresignedPutObjectRequest.class);
        when(presigned.url()).thenReturn(signedUrl);
        when(presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presigned);
    }

    @Test
    void returnsUrlSignedForBucketKeyAndDuration() {
        assertEquals(signedUrl, service.createUploadUrl(BUCKET, KEY, EXPIRATION));

        ArgumentCaptor<PutObjectPresignRequest> request =
                ArgumentCaptor.forClass(PutObjectPresignRequest.class);
        verify(presigner).presignPutObject(request.capture());
        assertEquals(BUCKET, request.getValue().putObjectRequest().bucket());
        assertEquals(KEY, request.getValue().putObjectRequest().key());
        assertEquals(EXPIRATION, request.getValue().signatureDuration());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void rejectsBlankBucketAndKey(String blank) {
        assertRejected(blank, KEY, EXPIRATION);
        assertRejected(BUCKET, blank, EXPIRATION);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"PT-1M", "PT0S", "PT59.999S", "PT1H0.001S"})
    void rejectsExpirationOutOfRange(Duration expiration) {
        assertRejected(BUCKET, KEY, expiration);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT1M", "PT1H"})
    void acceptsExpirationLimits(Duration expiration) {
        assertDoesNotThrow(() -> service.createUploadUrl(BUCKET, KEY, expiration));
    }

    private void assertRejected(String bucket, String key, Duration expiration) {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.createUploadUrl(bucket, key, expiration));
        verifyNoInteractions(presigner);
    }
}
