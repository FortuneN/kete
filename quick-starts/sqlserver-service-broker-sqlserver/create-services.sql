-- Runs again on every "docker compose up", so it only creates what is not there yet

IF DB_ID('events') IS NULL CREATE DATABASE events;
GO

USE events;
GO

IF NOT EXISTS (SELECT * FROM sys.services WHERE name = 'keycloak-events')
BEGIN
	-- the service KETE sends from
	CREATE QUEUE [keycloak];
	CREATE SERVICE [keycloak] ON QUEUE [keycloak];

	-- the service that receives the events
	CREATE QUEUE [keycloak-events];
	CREATE SERVICE [keycloak-events] ON QUEUE [keycloak-events] ([DEFAULT]);
END;
GO
