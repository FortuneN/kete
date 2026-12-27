package io.github.fortunen.kete.destinations.sqlserverservicebroker;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.SqlserverUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "sqlserver-service-broker")
public class SqlserverServiceBrokerDestination extends Destination<SqlserverServiceBrokerDestinationConfig> {

	// SEND itself never fails for a service that is missing or refuses the event, and an event is lost without a trace when its conversation
	// ends before the refusal arrives. So the conversation only ends once the event is in the target queue (far_broker_instance is set), or
	// when the server keeps the event to deliver it later: its queue is disabled, or it is on another server that has not answered yet.
	// Messages 9791 and 9793: the broker of this database is disabled, and there is no such service.

	public static final String SQL = """
		SET NOCOUNT, XACT_ABORT ON;

		DECLARE @from sysname = ?, @to nvarchar(256) = ?, @contract sysname = ?, @type sysname = ?, @body varbinary(max) = ?;
		DECLARE @conversation uniqueidentifier, @state char(2), @receiver nvarchar(128), @problem nvarchar(2048), @polls int = 0;

		BEGIN TRANSACTION;
		BEGIN DIALOG CONVERSATION @conversation FROM SERVICE @from TO SERVICE @to ON CONTRACT @contract WITH ENCRYPTION = OFF;
		SEND ON CONVERSATION @conversation MESSAGE TYPE @type (@body);
		COMMIT;

		WHILE 1 = 1
		BEGIN
			SELECT @state = state, @receiver = far_broker_instance FROM sys.conversation_endpoints WHERE conversation_handle = @conversation;
			IF @state = 'ER' OR @receiver IS NOT NULL OR @polls = 25 BREAK;
			SET @polls += 1;
			WAITFOR DELAY '00:00:00.010';
		END;

		IF @state = 'ER'
			SET @problem = CONCAT('The service ', @to, ' refused the event. Does it support the contract ', @contract, '?');
		ELSE IF @receiver IS NULL
			SELECT @problem = text FROM sys.messages WHERE message_id IN (9791, 9793) AND text = GET_TRANSMISSION_STATUS(@conversation);

		IF @problem IS NOT NULL
		BEGIN
			END CONVERSATION @conversation WITH CLEANUP;
			THROW 50000, @problem, 1;
		END;

		END CONVERSATION @conversation;
		""";

	private String contract;
	private String toService;
	private String fromService;
	private String messageType;
	private int commandTimeoutSeconds;
	private boolean isToServiceTemplated;
	private boolean isMessageTypeTemplated;
	private SqlserverUtils.OpenConnection connection;

	@Override
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		contract = config.getContract();
		toService = config.getToService();
		fromService = config.getFromService();
		messageType = config.getMessageType();
		isToServiceTemplated = config.isToServiceTemplated();
		commandTimeoutSeconds = config.getCommandTimeoutSeconds();
		isMessageTypeTemplated = config.isMessageTypeTemplated();
		connection = SqlserverUtils.connect(config.getConnectionMaterial());
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(connection) && SqlserverUtils.isOpen(connection);
	}

	@Override
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var payload = encodePayload(message.eventBody());
		var actualToService = isToServiceTemplated ? TemplateUtils.substitute(toService, message) : toService;
		var actualMessageType = isMessageTypeTemplated ? TemplateUtils.substitute(messageType, message) : messageType;

		SqlserverUtils.execute(connection, commandTimeoutSeconds, SQL, fromService, actualToService, contract, actualMessageType, payload);
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(connection, "connection");
	}
}
