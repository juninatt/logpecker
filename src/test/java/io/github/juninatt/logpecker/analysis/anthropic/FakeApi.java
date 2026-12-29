package io.github.juninatt.logpecker.analysis.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

/** A local server that stands in for the Anthropic API, so that tests are free and offline. */
final class FakeApi implements AutoCloseable {

  static final ObjectMapper JSON = new ObjectMapper();

  private final HttpServer server;
  private final AtomicReference<JsonNode> request = new AtomicReference<>();
  private volatile int status = 200;
  private volatile String body = "";

  FakeApi() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/v1/messages", this::handle);
    server.start();
  }

  /** Returns a client that talks to this server and reports a failure at once. */
  AnthropicClient client() {
    return AnthropicOkHttpClient.builder()
        .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
        .apiKey("test")
        .maxRetries(0)
        .build();
  }

  /** Answers with this text, after an empty block of thinking like the real API sends. */
  void answer(String stopReason, String text) {
    ObjectNode message = message(stopReason);
    var content = message.putArray("content");
    content.addObject().put("type", "thinking").put("thinking", "").put("signature", "s");
    content.addObject().put("type", "text").put("text", text).putNull("citations");
    respond(200, message.toString());
  }

  /** Answers without any content. */
  void answerNothing(String stopReason) {
    ObjectNode message = message(stopReason);
    message.putArray("content");
    respond(200, message.toString());
  }

  void fail(int errorStatus, String type, String reason) {
    ObjectNode error = JSON.createObjectNode().put("type", "error");
    error.putObject("error").put("type", type).put("message", reason);
    respond(errorStatus, error.toString());
  }

  void respond(int newStatus, String newBody) {
    status = newStatus;
    body = newBody;
  }

  /** Returns the latest request received. */
  JsonNode request() {
    return request.get();
  }

  @Override
  public void close() {
    server.stop(0);
  }

  private static ObjectNode message(String stopReason) {
    ObjectNode message =
        JSON.createObjectNode()
            .put("id", "msg_1")
            .put("type", "message")
            .put("role", "assistant")
            .put("model", "some-model")
            .put("stop_reason", stopReason)
            .putNull("stop_sequence");
    message
        .putObject("usage")
        .put("input_tokens", 1_000)
        .put("cache_creation_input_tokens", 2_000)
        .put("cache_read_input_tokens", 3_000)
        .put("output_tokens", 400);
    return message;
  }

  private void handle(HttpExchange exchange) throws IOException {
    try (exchange) {
      request.set(JSON.readTree(exchange.getRequestBody().readAllBytes()));
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(status, bytes.length);
      exchange.getResponseBody().write(bytes);
    }
  }
}
