# 01. S3 presigned upload URLs

## The problem

Users need to upload files that end up in S3. The simple design sends every file through the backend:

1. The client uploads the file to the API.
2. The API receives all the bytes, then sends them again to S3.

The API pays for the traffic twice and keeps connections open during slow uploads. Giving the client AWS credentials would avoid that, but it would also give away far more access than one upload needs.

## How presigned URLs solve it

The backend signs a URL that allows one operation, on one key, for a limited time.

1. The client asks the API for permission to upload.
2. The API checks the user, chooses the key, and returns a presigned URL.
3. The client sends the file straight to S3 with an HTTP `PUT`.

```java
try (S3Presigner presigner = S3Presigner.create()) {
    PresignedUploadService service = new PresignedUploadService(presigner);

    URL url = service.createUploadUrl(
            "my-uploads", "users/42/" + UUID.randomUUID(), Duration.ofMinutes(5));
}
```

```bash
curl --upload-file avatar.png "<presigned url>"
```

In a real service, create one presigner and reuse it.

The signature is computed locally from the server's credentials, with no call to AWS. This means that getting a URL does not prove the upload will work: S3 checks the bucket and the signer's `s3:PutObject` permission only when the client uses it.

Code: [PresignedUploadService.java](../src/main/java/dev/felipedss/aws/s3presigned/PresignedUploadService.java), tests: [PresignedUploadServiceTest.java](../src/test/java/dev/felipedss/aws/s3presigned/PresignedUploadServiceTest.java).

## When to use it

- Browser or mobile uploads, such as photos, documents, or videos.
- Files large enough that passing them through the API is a waste.
- Clients that should not have AWS credentials.

## When not to use it

- The content must be checked before it is stored. Here the backend sees the file only after the upload.
- Objects over 5 GB, the limit of a single `PUT`. Use multipart upload, where each part can have its own presigned URL.
- Strict size limits. A presigned `POST` policy supports a size range, while a presigned `PUT` does not.
- Service to service uploads inside AWS. Use an IAM role and the SDK directly.

## Security notes

Anyone who has the URL can use it, so treat it like a temporary password and keep it out of logs.

- **Short expiration:** use the shortest time that works. This example accepts from 1 minute to 1 hour. The URL can be used more than once until it expires, and each upload to the same key replaces the previous object (or adds a version, if versioning is on). If it was signed with temporary credentials, it also stops working when they expire.
- **Key naming:** build the key on the server, with a user prefix and a random ID. Never use a client file name as the key, or one user could overwrite another user's file.
- **Content-type binding:** this example does not sign a content type, so the client can send any. To bind it, call `contentType("image/png")` on the put request. The client must then send exactly that `Content-Type` header, or S3 rejects the signature. This checks the header only, not the bytes, so validate the file after the upload.
- **Least privilege:** the URL has the permissions of whoever signed it. Limit that role to `s3:PutObject` on the upload prefix.

For browser uploads, the bucket also needs a CORS rule that allows `PUT` from your site.

## The interview angle

- **Why not upload through the API?** It moves the bytes twice and ties up the backend. With a presigned URL the backend only handles authorization.
- **Does generating the URL call AWS?** No, it is a local signature. S3 validates it when the URL is used.
- **Can you revoke a URL?** Not individually. You can remove the signer's permission or disable its credentials, which affects everything else they signed. That is why a short expiration matters.
- **How does the backend know the upload finished?** Do not trust the client alone. Use S3 event notifications, or check the object with `HeadObject`.
