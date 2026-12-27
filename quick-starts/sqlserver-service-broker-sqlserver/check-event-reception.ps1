# Check if event was received by looking into the queue (SELECT leaves the messages there; RECEIVE would remove them)
# Returns $true if message found, $false otherwise

$result = docker exec sqlserver-service-broker-sqlserver-sqlserver-1 /opt/mssql-tools18/bin/sqlcmd -C -S localhost -U sa -P 'Password123!' -d events -y 0 -Q "SELECT CAST(message_body AS varchar(max)) FROM [keycloak-events] WHERE message_type_name = 'DEFAULT'" 2>&1
$matched = $result -match "LOGIN"
return $matched.Count -gt 0
