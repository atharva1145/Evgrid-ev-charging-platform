package com.evgrid.session.ocpp;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class OcppWebSocketHandler extends TextWebSocketHandler {

    private final OcppProcessorService ocppProcessor;

    public OcppWebSocketHandler(OcppProcessorService ocppProcessor) {
        this.ocppProcessor = ocppProcessor;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String path = session.getUri() != null ? session.getUri().getPath() : "";
        String cpCode = "OCPP-CP";
        if (path != null && path.contains("/ocpp/")) {
            cpCode = path.substring(path.lastIndexOf('/') + 1);
        }
        String reply = ocppProcessor.processFrame(cpCode, message.getPayload());
        session.sendMessage(new TextMessage(reply));
    }
}
