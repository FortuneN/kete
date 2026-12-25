package io.github.fortunen.kete.unittests.destination;

import java.util.ArrayList;
import java.util.List;

import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.EventMessage;

class TestDestination extends Destination<DestinationConfig> {

	private final List<EventMessage> sentMessages = new ArrayList<>();

	List<EventMessage> getSentMessages() {
		return sentMessages;
	}

	@Override
	protected void doInitialize() {}

	@Override
	public boolean isHealthy() {
		return true;
	}

	@Override
	protected void doSend(EventMessage message) {
		sentMessages.add(message);
	}

	@Override
	protected byte[] encodePayload(byte[] payload) {
		return super.encodePayload(payload);
	}

	@Override
	protected boolean isTextPayload(String contentType) {
		return super.isTextPayload(contentType);
	}

	@Override
	public void close() {}
}
