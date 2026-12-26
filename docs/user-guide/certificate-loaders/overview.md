# Certificate Loaders

Loaders specify how KETE reads certificates and keys for TLS connections.

| Loader Kind | Source | Description |
|-------------|--------|-------------|
| [`pem-file-path`](pem-file-path.md) | File | PEM file (.pem, .crt, .cer, .key) |
| [`pem-file-base64`](pem-file-base64.md) | Inline | Base64-encoded PEM content |
| [`pem-file-text`](pem-file-text.md) | Inline | PEM text directly in configuration |
| [`pkcs12-file-path`](pkcs12-file-path.md) | File | PKCS#12 file (.p12, .pfx) |
| [`pkcs12-file-base64`](pkcs12-file-base64.md) | Inline | Base64-encoded PKCS#12 content |
| [`pkcs7-file-path`](pkcs7-file-path.md) | File | PKCS#7 file (.p7b, .p7c) — trust stores only |
| [`pkcs7-file-base64`](pkcs7-file-base64.md) | Inline | Base64-encoded PKCS#7 content — trust stores only |
| [`der-file-path`](der-file-path.md) | File | DER file (.der, .cer) — trust stores only |
| [`der-file-base64`](der-file-base64.md) | Inline | Base64-encoded DER content — trust stores only |
| [`jks-file-path`](jks-file-path.md) | File | Java KeyStore (.jks, .keystore) — auto-detects JKS/PKCS12 |
| [`jks-file-base64`](jks-file-base64.md) | Inline | Base64-encoded keystore content — auto-detects JKS/PKCS12 |



## Where the Files Come From

A loader that ends in `-file-path` reads a file **inside the Keycloak container**. You have three ways to provide it:

=== "Mount it"

    The file stays outside the image, for example in a Docker volume or a Kubernetes Secret:

    ```bash
    docker run -v /path/on/host/certs:/certs:ro … my-keycloak start
    ```

    ```yaml
    # Kubernetes
    containers:
      - name: keycloak
        volumeMounts:
          - name: broker-certs
            mountPath: /certs
            readOnly: true
    volumes:
      - name: broker-certs
        secret:
          secretName: broker-certs
    ```

=== "Build it into the image"

    ```dockerfile
    COPY --chown=keycloak:keycloak kete.jar /opt/keycloak/providers/
    COPY --chown=keycloak:keycloak ca.pem /certs/ca.pem
    ```

    This suits public CA certificates. Everybody who can pull the image can read the file, so do not put private keys or passwords into it.

=== "Pass the content as a setting"

    No file is needed: use a loader that ends in `-base64` or `pem-file-text`.

The same choice exists for the credential files of the destinations (`credentials-file-path`, `credentials-file-base64` and `credentials-file-text`).

- The file must be readable for the user that runs Keycloak (`keycloak`, UID 1000, in the official image).
- It is read once, when the route starts. After you have renewed a certificate, restart Keycloak.
- When the file is missing, Keycloak still starts, and only that route stays off until the next restart. The log shows `WARN Failed to initialize route : <name>` with a `NoSuchFileException`.
