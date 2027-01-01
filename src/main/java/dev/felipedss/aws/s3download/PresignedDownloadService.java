package dev.felipedss.aws.s3download;

import java.net.URL;
import java.time.Duration;
import java.util.Objects;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

/**
 * Generates presigned URLs that let a client download one object straight from S3.
 *
 * <p>It does not check who is asking. The caller must authorize the user before asking for a URL.
 */
public final class PresignedDownloadService {

    private static final Duration MIN_EXPIRATION = Duration.ofMinutes(1);
    private static final Duration MAX_EXPIRATION = Duration.ofHours(1);

    private final S3Presigner presigner;

    public PresignedDownloadService(S3Presigner presigner) {
        this.presigner = Objects.requireNonNull(presigner, "presigner must not be null");
    }

    /**
     * Creates a presigned GET URL. Signing happens locally, without a call to AWS.
     *
     * @param bucket    the bucket that holds the object
     * @param key       the object key
     * @param expiresIn how long the URL is valid, from 1 minute to 1 hour, both inclusive
     * @return the URL the client downloads from
     * @throws IllegalArgumentException if any argument is invalid
     */
    public URL createDownloadUrl(String bucket, String key, Duration expiresIn) {
        return presign(bucket, key, expiresIn, null);
    }

    /**
     * Creates a presigned GET URL that makes browsers save the object with the given file name.
     *
     * @param bucket           the bucket that holds the object
     * @param key              the object key
     * @param expiresIn        how long the URL is valid, from 1 minute to 1 hour, both inclusive
     * @param downloadFileName the file name, without quotes, slashes, or control characters
     * @return the URL the client downloads from
     * @throws IllegalArgumentException if any argument is invalid
     */
    public URL createDownloadUrl(
            String bucket, String key, Duration expiresIn, String downloadFileName) {
        requireSafeFileName(downloadFileName);
        return presign(bucket, key, expiresIn, "attachment; filename=\"" + downloadFileName + "\"");
    }

    private URL presign(String bucket, String key, Duration expiresIn, String contentDisposition) {
        requireNotBlank(bucket, "bucket");
        requireNotBlank(key, "key");
        if (expiresIn == null
                || expiresIn.compareTo(MIN_EXPIRATION) < 0
                || expiresIn.compareTo(MAX_EXPIRATION) > 0) {
            throw new IllegalArgumentException("expiresIn must be between 1 minute and 1 hour");
        }

        // A null content disposition is left out of the request.
        GetObjectRequest getObject = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .responseContentDisposition(contentDisposition)
                .build();
        GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                .signatureDuration(expiresIn)
                .getObjectRequest(getObject)
                .build();
        return presigner.presignGetObject(request).url();
    }

    // The name goes inside a quoted header value, so these characters could change the header
    // or be read as a path. Control characters include line breaks.
    private static void requireSafeFileName(String fileName) {
        requireNotBlank(fileName, "downloadFileName");
        if (fileName.chars().anyMatch(c -> Character.isISOControl(c) || "\"/\\".indexOf(c) >= 0)) {
            throw new IllegalArgumentException(
                    "downloadFileName must not contain quotes, slashes, or control characters");
        }
    }

    private static void requireNotBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
