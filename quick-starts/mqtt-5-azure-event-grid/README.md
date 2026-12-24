# Azure Event Grid (MQTT Broker)

Stream Keycloak events to Azure Event Grid's MQTT broker using MQTT 5 protocol.

[GUIDE.md](GUIDE.md) has the complete steps: creating the namespace, the certificates, the client and the topic space, and running the quick start. This page lists the options you have after that.

## Verify Events in Azure

```bash
# Show the registered client
az eventgrid namespace client show \
  --resource-group keycloak-events-rg \
  --namespace-name <your-namespace> \
  --client-name keycloak-client

# Subscribe to view published messages (requires separate subscriber setup)
# See: https://learn.microsoft.com/en-us/azure/event-grid/mqtt-publish-and-subscribe-portal
```

## Configuration Options

### Authentication Methods

Event Grid supports multiple authentication methods:

- **X.509 Certificate** (used by this quick start) - Industry standard for IoT
- **Microsoft Entra ID** - Azure AD integration
- **JWT OAuth 2.0** - For non-Azure clients
- **Custom Webhook** - External auth via HTTP endpoint

See: [MQTT Client Authentication](https://learn.microsoft.com/en-us/azure/event-grid/mqtt-client-authentication)

### QoS Levels

Event Grid supports QoS 0 and 1:

```yaml
kete.routes.quick-start.destination.qos: 0  # At most once
kete.routes.quick-start.destination.qos: 1  # At least once (default)
```

### Topic Templates

Customize the MQTT topic structure:

```yaml
# Include realm in topic
kete.routes.quick-start.destination.topic: keycloak/$${realmLowerCase}/events

# Separate topics by event type
kete.routes.quick-start.destination.topic: keycloak/$${eventTypeLowerCase}
```

## Integration with Azure Services

Route MQTT messages from Event Grid to other Azure services:

- **Event Hubs** - Stream analytics
- **Azure Functions** - Serverless processing
- **Azure Stream Analytics** - Real-time insights
- **Microsoft Fabric** - Data warehousing

See: [MQTT Message Routing](https://learn.microsoft.com/en-us/azure/event-grid/mqtt-routing)

## Resources

- [Azure Event Grid MQTT Overview](https://learn.microsoft.com/en-us/azure/event-grid/mqtt-overview)
- [Publish and Subscribe to MQTT messages](https://learn.microsoft.com/en-us/azure/event-grid/mqtt-publish-and-subscribe-portal)
- [MQTT Client Authentication](https://learn.microsoft.com/en-us/azure/event-grid/mqtt-client-authentication)
- [MQTT Access Control](https://learn.microsoft.com/en-us/azure/event-grid/mqtt-access-control)
