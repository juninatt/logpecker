package io.github.juninatt.logpecker.analysis.anthropic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.juninatt.logpecker.analysis.AnalysisException;
import io.github.juninatt.logpecker.analysis.Finding;
import io.github.juninatt.logpecker.analysis.Severity;
import io.github.juninatt.logpecker.analysis.Usage;
import io.github.juninatt.logpecker.batch.Batch;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AnthropicAnalyserTest {

  private static final Batch BATCH =
      new Batch(List.of("INFO started", "WARN: \"disk\" åäö", "ERROR out of coffee"));
  private static final Profile PROFILE =
      new Profile(
          "some-model",
          Effort.XHIGH,
          4_000,
          Pricing.flat(
              new TokenPrices(
                  new BigDecimal("2"),
                  new BigDecimal("2.5"),
                  new BigDecimal("0.1"),
                  new BigDecimal("10"))));

  /** 1,000 new, 2,000 written and 3,000 read input tokens, and 400 output tokens. */
  private static final Usage USAGE = new Usage(6_000, 400, new BigDecimal("0.0113"));

  private static final String NOTHING = "{\"findings\":[]}";

  private FakeApi api;
  private AnthropicAnalyser analyser;

  @BeforeEach
  void start() throws IOException {
    api = new FakeApi();
    analyser = new AnthropicAnalyser(api.client(), PROFILE, "Coffee matters most.");
  }

  @AfterEach
  void stop() {
    api.close();
  }

  @Test
  void sendsTheLinesUntouchedAndNumbered() throws AnalysisException {
    api.answer("end_turn", NOTHING);
    analyser.analyse(BATCH);
    JsonNode message = api.request().get("messages").get(0);
    assertEquals("user", message.get("role").asText());
    assertEquals(
        "1: INFO started\n2: WARN: \"disk\" åäö\n3: ERROR out of coffee\n",
        message.get("content").asText());
  }

  @Test
  void followsTheProfile() throws AnalysisException {
    api.answer("end_turn", NOTHING);
    analyser.analyse(BATCH);
    assertEquals("some-model", api.request().get("model").asText());
    assertEquals(4_000, api.request().get("max_tokens").asInt());
    assertEquals("xhigh", api.request().get("output_config").get("effort").asText());
  }

  @Test
  void sendsTheInstructionsWhereTheyCanBeCached() throws AnalysisException {
    api.answer("end_turn", NOTHING);
    analyser.analyse(BATCH);
    JsonNode system = api.request().get("system").get(0);
    assertTrue(system.get("text").asText().endsWith("\nCoffee matters most."));
    assertEquals("ephemeral", system.get("cache_control").get("type").asText());

    analyser.analyse(new Batch(List.of("something else")));
    assertEquals(system, api.request().get("system").get(0));
  }

  @Test
  void asksForAnswersInAFixedFormat() throws AnalysisException {
    api.answer("end_turn", NOTHING);
    analyser.analyse(BATCH);
    JsonNode format = api.request().get("output_config").get("format");
    assertEquals("json_schema", format.get("type").asText());
    String schema = format.get("schema").toString();
    for (String part :
        List.of("severity", "title", "explanation", "lineNumbers", "LOW", "MEDIUM", "HIGH")) {
      assertTrue(schema.contains('"' + part + '"'), () -> part + " is missing in " + schema);
    }
  }

  @Test
  void returnsTheFindingsWithTheLinesTheyAreAbout() throws AnalysisException {
    api.answer(
        "end_turn",
        """
        {"findings":[
          {"severity":"HIGH","title":"No coffee","explanation":"It ran out.","lineNumbers":[3,2]},
          {"severity":"LOW","title":"No heartbeat","explanation":"Missing.","lineNumbers":[]}]}
        """);
    assertEquals(
        List.of(
            new Finding(
                Severity.HIGH,
                "No coffee",
                "It ran out.",
                List.of("WARN: \"disk\" åäö", "ERROR out of coffee")),
            new Finding(Severity.LOW, "No heartbeat", "Missing.", List.of())),
        analyser.analyse(BATCH).findings());
  }

  @Test
  void ignoresLineNumbersThatDoNotExistOrAreRepeated() throws AnalysisException {
    api.answer(
        "end_turn",
        """
        {"findings":[{"severity":"LOW","title":" ","explanation":"","lineNumbers":[0,-1,4,1,1]}]}
        """);
    assertEquals(
        List.of(new Finding(Severity.LOW, "Untitled", "", List.of("INFO started"))),
        analyser.analyse(BATCH).findings());
  }

  @Test
  void tellsTheCostWhenNothingWasFound() throws AnalysisException {
    api.answer("end_turn", NOTHING);
    var result = analyser.analyse(BATCH);
    assertTrue(result.findings().isEmpty());
    assertUsage(result.usage());
  }

  @ParameterizedTest
  @CsvSource({
    "refusal, declined",
    "max_tokens, cut off",
    "model_context_window_exceeded, too many lines",
    "schema_enforcement_failed, did not finish",
    "some_new_reason, did not finish",
    ", did not finish"
  })
  void anUnfinishedAnswerIsAFailureThatStillCosts(String stopReason, String expected) {
    api.answer(stopReason, NOTHING);
    AnalysisException error = failure();
    assertTrue(error.getMessage().contains(expected), error::getMessage);
    assertUsage(error.usage());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "not json",
        "{\"findings\":[{\"severity\":\"LOW\"",
        "{}",
        "{\"findings\":[{\"severity\":\"LOW\",\"title\":\"T\"}]}",
        "{\"findings\":[{\"severity\":\"HUGE\",\"title\":\"T\",\"explanation\":\"\","
            + "\"lineNumbers\":[]}]}"
      })
  void anUnreadableAnswerIsAFailureThatStillCosts(String text) {
    api.answer("end_turn", text);
    AnalysisException error = failure();
    assertTrue(error.getMessage().contains("cannot be read"), error::getMessage);
    assertUsage(error.usage());
  }

  @Test
  void anEmptyAnswerIsAFailureThatStillCosts() {
    api.answerNothing("end_turn");
    AnalysisException error = failure();
    assertTrue(error.getMessage().contains("empty answer"), error::getMessage);
    assertUsage(error.usage());
  }

  @ParameterizedTest
  @CsvSource({
    "400, invalid_request_error, credit balance is too low",
    "401, authentication_error, ant auth login",
    "403, permission_error, may not use",
    "404, not_found_error, does not exist",
    "413, request_too_large, too many lines",
    "429, rate_limit_error, limit",
    "500, api_error, not available",
    "529, overloaded_error, not available"
  })
  void anErrorFromTheApiIsExplainedAndFree(int status, String type, String expected) {
    api.fail(status, type, "Your credit balance is too low");
    AnalysisException error = failure();
    assertTrue(error.getMessage().contains(expected), error::getMessage);
    assertEquals(Usage.NONE, error.usage());
  }

  @Test
  void anUnreachableApiIsExplained() {
    api.close();
    assertTrue(failure().getMessage().contains("could not be reached"));
  }

  @Test
  void aResponseThatIsNotFromTheApiIsAFailure() {
    api.respond(200, "<html>Log in to the network</html>");
    assertFalse(failure().getMessage().isBlank());
  }

  private AnalysisException failure() {
    return assertThrows(AnalysisException.class, () -> analyser.analyse(BATCH));
  }

  private static void assertUsage(Usage actual) {
    assertEquals(USAGE.inputTokens(), actual.inputTokens());
    assertEquals(USAGE.outputTokens(), actual.outputTokens());
    assertEquals(0, USAGE.costUsd().compareTo(actual.costUsd()), actual::toString);
  }
}
