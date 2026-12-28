# PEM File Text

Embed raw PEM content directly in configuration.

| Property | Required | Description |
|----------|:--------:|-------------|
| `loader.kind` | ✓ | `pem-file-text` |
| `loader.text` | ✓ | Raw PEM content |

## Notes

- The value must contain real line breaks (for example a block scalar in Docker Compose or a multi-line value from a Kubernetes secret); a literal `\n` is not converted
- Supports certificates and private keys. For key stores the PEM must contain the private key **and** its certificate chain together; a key without a certificate is ignored, and the log shows a warning
- Private keys must be unencrypted (`BEGIN PRIVATE KEY`, `BEGIN RSA PRIVATE KEY` or `BEGIN EC PRIVATE KEY`). An encrypted PKCS#8 key (`BEGIN ENCRYPTED PRIVATE KEY`) is rejected; a key in the older encrypted form (`Proc-Type: 4,ENCRYPTED`) is ignored
- Common extensions: `.pem`, `.crt`, `.cer`, `.key`

## Example

```yaml
environment:
  kete.routes.myroute.destination.tls.enabled: "true"

  # Trust store (CA certificates)
  kete.routes.myroute.destination.tls.trust-store.loader.kind: pem-file-text
  kete.routes.myroute.destination.tls.trust-store.loader.text: |
    -----BEGIN CERTIFICATE-----
    MIID...
    -----END CERTIFICATE-----

  # Key store (client certificate + private key)
  kete.routes.myroute.destination.tls.key-store.loader.kind: pem-file-text
  kete.routes.myroute.destination.tls.key-store.loader.text: |
    -----BEGIN PRIVATE KEY-----
    MIIE...
    -----END PRIVATE KEY-----
    -----BEGIN CERTIFICATE-----
    MIID...
    -----END CERTIFICATE-----
```
