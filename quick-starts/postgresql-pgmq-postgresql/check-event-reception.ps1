# Check if event was received via pgmq.read (a visibility timeout of 0 seconds leaves the messages readable for others)
# Returns $true if message found, $false otherwise

$result = docker exec postgresql-pgmq-postgresql-postgresql-1 psql -U kete -d events -At -c "SELECT message FROM pgmq.read('keycloak-events', 0, 10)" 2>&1
$matched = $result -match "LOGIN"
return $matched.Count -gt 0
