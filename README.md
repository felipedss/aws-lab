# AWS Lab

Small AWS examples in Java, one per package folder. Each one shows a single idea, with tests and a short doc.

## Examples

| # | Example | What it shows |
|---|---------|---------------|
| 01 | [S3 presigned upload URLs](docs/01-s3-presigned-urls.md) | Let clients upload straight to S3 without AWS credentials. |
| 02 | [S3 presigned download URLs](docs/02-s3-presigned-download-urls.md) | Let clients download private files straight from S3 for a limited time. |

## How to run

Requires Java 21 and Maven. The tests do not need an AWS account.

```bash
mvn test
```
