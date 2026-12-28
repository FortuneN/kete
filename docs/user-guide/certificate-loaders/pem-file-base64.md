# PEM File Base64

Load Base64-encoded PEM content.

| Property | Required | Description |
|----------|:--------:|-------------|
| `loader.kind` | ✓ | `pem-file-base64` |
| `loader.base64` | ✓ | Base64-encoded PEM content |

## Notes

- Supports certificates and private keys. For key stores the PEM must contain the private key **and** its certificate chain together; a key without a certificate is ignored, and the log shows a warning
- Private keys must be unencrypted (`BEGIN PRIVATE KEY`, `BEGIN RSA PRIVATE KEY` or `BEGIN EC PRIVATE KEY`). An encrypted PKCS#8 key (`BEGIN ENCRYPTED PRIVATE KEY`) is rejected; a key in the older encrypted form (`Proc-Type: 4,ENCRYPTED`) is ignored
- Multiple certificates can be concatenated
- Common extensions: `.pem`, `.crt`, `.cer`, `.key`

## Example

```bash
kete.routes.myroute.destination.tls.enabled=true

# Trust store (CA certificates)
kete.routes.myroute.destination.tls.trust-store.loader.kind=pem-file-base64
kete.routes.myroute.destination.tls.trust-store.loader.base64=LS0tLS1CRUdJTiBDRVJUSUZJQ0FURS0tLS0t...

# Key store (client certificate + private key)
kete.routes.myroute.destination.tls.key-store.loader.kind=pem-file-base64
kete.routes.myroute.destination.tls.key-store.loader.base64=LS0tLS1CRUdJTiBQUklWQVRFIEtFWS0tLS0t...
```
