package dev.felipedss.aws.s3presigned;

import java.net.URL;
import java.time.Duration;
import java.util.Objects;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/** Generates presigned URLs that let a client upload one object straight to S3. */
public final class PresignedUploadService {

    static final Duration MIN_EXPIRATION = Duration.ofMinutes(1);
    static final Duration MAX_EXPIRATION = Duration.ofHours(1);

    private final S3Presigner presigner;

    public PresignedUploadService(S3Presigner presigner) {
        this.presigner = Objects.requireNonNull(presigner, "presigner must not be null");
    }

    /**
     * Creates a presigned PUT URL. Signing happens locally, without a call to AWS.
     *
     * @param bucket     the target bucket
     * @param key        the object key, chosen by the server and not by the client
     * @param expiration how long the URL is valid, from 1 minute to 1 hour, both inclusive
     * @return the URL the client sends the PUT request to
     * @throws IllegalArgumentException if any argument is invalid
     */
    public URL createUploadUrl(String bucket, String key, Duration expiration) {
        requireNotBlank(bucket, "bucket");
        requireNotBlank(key, "key");
        if (expiration == null
                || expiration.compareTo(MIN_EXPIRATION) < 0
                || expiration.compareTo(MAX_EXPIRATION) > 0) {
            throw new IllegalArgumentException("expiration must be between 1 minute and 1 hour");
        }

        PutObjectPresignRequest request = PutObjectPresignRequest.builder()
                .signatureDuration(expiration)
                .putObjectRequest(put -> put.bucket(bucket).key(key))
                .build();
        return presigner.presignPutObject(request).url();
    }

    private static void requireNotBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
