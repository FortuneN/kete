CREATE DATABASE events;
GO

USE events;
GO

-- the service KETE sends from
CREATE QUEUE [keycloak];
CREATE SERVICE [keycloak] ON QUEUE [keycloak];

-- the service that receives the events
CREATE QUEUE [keycloak-events];
CREATE SERVICE [keycloak-events] ON QUEUE [keycloak-events] ([DEFAULT]);
GO
