# 02. S3 presigned download URLs

## The problem

Users need to download private files, such as invoices or reports. Making the bucket public would expose every file. Sending each file through the backend works, but the backend then spends bandwidth and connections only to copy bytes.

## How presigned URLs solve it

The bucket stays private. The backend checks the user, then signs a URL that allows a `GET` on one object for a limited time.

1. The client asks the API for a file.
2. The API checks that this user may read this file, and returns a presigned URL.
3. The client downloads the file straight from S3.

```java
Invoice invoice = invoices.findByIdAndOwner(invoiceId, currentUserId); // Authorization first.

URL url = downloads.createDownloadUrl(
        "my-invoices", invoice.key(), Duration.ofMinutes(5), "invoice-2027-01.pdf");
```

The file name is optional. With it, S3 answers with `Content-Disposition: attachment`, so the browser saves the file under that name instead of using the object key. Without it, the browser decides whether to show or save the file.

Signing is local, with no call to AWS. A URL can be created for an object that does not exist, and the error appears only when the client uses it.

Code: [PresignedDownloadService.java](../src/main/java/dev/felipedss/aws/s3download/PresignedDownloadService.java), tests: [PresignedDownloadServiceTest.java](../src/test/java/dev/felipedss/aws/s3download/PresignedDownloadServiceTest.java).

## When to use it

- Private files that belong to a user, such as invoices, reports, or exports.
- Files large enough that passing them through the API is a waste.
- Clients that should not have AWS credentials.

## When not to use it

- Public files, such as images on a website. Serve them through a CDN.
- Files requested very often by many users. CloudFront signed URLs or cookies add caching.
- Access that must be revoked at once, or limited to a single download. A presigned URL supports neither.
- Content that must change per request, such as a watermark. The backend has to produce it.

## Security notes

**Anyone with the link can download the file until it expires.** S3 checks the signature, not who is using it.

- **Authorize before signing:** never sign a key just because the client sent it. Look the file up by ID and owner, or one user could download the files of another.
- **Short expiration:** use the shortest time that works. This example accepts from 1 minute to 1 hour. Create the URL when the user clicks, and do not store it or send it by email.
- **Keep it out of logs:** the query string holds the signature, so a logged URL works for whoever reads the log.
- **Temporary credentials:** if the URL was signed with them, it stops working when they expire, even if the URL should last longer.
- **File name:** quotes, line breaks, `/`, and `\` are rejected, because they could change the header or look like a path.
- **Least privilege:** limit the signing role to `s3:GetObject` on the prefix it needs.

This example writes the file name as is, so keep it to ASCII. Names with accents need the `filename*=UTF-8''...` form from RFC 6266.

## How it differs from the upload example

| | [01. Upload](01-s3-presigned-urls.md) | 02. Download |
|---|---|---|
| HTTP method | `PUT` | `GET` |
| Permission of the signer | `s3:PutObject` | `s3:GetObject` |
| Object key | Created by the server for each upload | Already stored, looked up by the server |
| If the link leaks | Someone can replace the object | Someone can read the object |
| After the transfer | Confirm that the object arrived | Nothing to confirm |

The method is part of the signature, so an upload URL cannot be used to download, or the other way around.

## The interview angle

- **Why not make the bucket public with random keys?** A random key is hard to guess, but it never expires. A leaked link would work forever.
- **What if the URL expires during a download?** S3 checks the expiration when the request starts, so a running download can finish. Resuming it later needs a new URL.
- **Does the client need CORS?** Not for a plain link or redirect. It does when JavaScript reads the file with `fetch`.
