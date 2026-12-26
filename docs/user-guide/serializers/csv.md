# CSV Serializer

Comma-separated values format.

## Configuration

```bash
kete.routes.<name>.serializer.kind=csv
```

## Example Output

### User Event

```csv
clientId,details,error,id,ipAddress,realmId,realmName,sessionId,time,type,userId
my-app,"{""auth_method"":""openid-connect"",""username"":""john.doe""}",,"a7c2f8e1-4b3d-4a9e-8f7c-2d1e5b9a3c4f",192.168.1.100,master,master,abc-session-123,1704816000000,LOGIN,"550e8400-e29b-41d4-a716-446655440000"
```

### Admin Event

```csv
authDetails,error,id,operationType,realmId,realmName,representation,resourcePath,resourceType,resourceTypeAsString,time
"{""realmId"":""master"",""realmName"":""master"",""clientId"":""admin-cli"",""userId"":""admin-uuid"",""ipAddress"":""192.168.1.100""}",,"b9d3e7f2-5c4e-4b1f-9a8d-3e2f6c1b4a5e",CREATE,master,master,"{""username"":""newuser""}",users/user-uuid,USER,USER,1704816000000
```

## Columns

Columns are alphabetically ordered. All bean properties appear as columns, so the admin event columns depend on the Keycloak version: `details` is added in 26.0 and `resourceId` in 26.4 (see [Keycloak Version Differences](json.md#keycloak-version-differences)). Read columns by their header name, not by position. Values with a comma, a quote or a line break and values longer than 24 characters are quoted, and so are some others, for example values with a space. Read the output with a CSV reader instead of splitting it at the commas. A CSV cell cannot hold an object, so `details` and `authDetails` are written as JSON text, and are empty when the event has none.

In versions up to 2026.12.10.19.06, events with `details` or `authDetails` were not delivered.

## NUL Characters

Anybody can send a NUL character (U+0000), for example in the client ID of a failed login. CSV cannot escape it, and some readers refuse the whole file because of it, such as PostgreSQL's `COPY` and Python before 3.11. It is therefore replaced with `�` (U+FFFD). In the JSON text of `details` and `authDetails`, it arrives as the escape `\u0000`.

In versions up to 2026.12.26.13.40, the NUL character was kept.


