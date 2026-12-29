package ai.pluggy.client.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.pluggy.client.PluggyClient;
import ai.pluggy.client.request.ExchangeOperationsCursorSearchRequest;
import ai.pluggy.client.response.ExchangeOperation;
import ai.pluggy.client.response.ExchangeOperationEvent;
import ai.pluggy.client.response.ExchangeOperationEventType;
import ai.pluggy.client.response.ExchangeOperationType;
import ai.pluggy.client.response.ExchangeOperationsCursorResponse;
import ai.pluggy.client.response.ExecutionStatus;
import ai.pluggy.client.response.ItemResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ExchangeOperationsTest {

  private static final String ITEM_ID = "a5c763cb-0952-457b-9936-630f79c5b016";
  private static final String ID = "0b0c2c5e-5a0c-4b7e-9a63-0d4e8a1c2f11";
  private static final String CURSOR = "MjAyNi0xMi0yOFQxMjowMDowMC4wMDBafDBiMGMyYzVlLTVhMGMtNGI3ZS05YTYzLTBkNGU4YTFjMmYxMQ%3D%3D";
  private static final String OPERATION = "{\"id\":\"0b0c2c5e-5a0c-4b7e-9a63-0d4e8a1c2f11\","
    + "\"itemId\":\"a5c763cb-0952-457b-9936-630f79c5b016\","
    + "\"providerId\":\"92792126019929240\",\"operationNumber\":\"393874649456\","
    + "\"type\":\"BUY\",\"operationDate\":\"2026-03-07T08:30:00.000Z\","
    + "\"dueDate\":\"2026-09-07\",\"institution\":{\"cnpj\":\"12345678000195\","
    + "\"name\":\"Banco Exemplo\"},\"intermediary\":null,"
    + "\"exchangeRate\":{\"amount\":5.1234,\"currencyCode\":\"BRL\"},"
    + "\"localAmount\":{\"amount\":51234,\"currencyCode\":\"BRL\"},"
    + "\"foreignAmount\":{\"amount\":10000,\"currencyCode\":\"USD\"},"
    + "\"outstandingBalance\":{\"amount\":4000,\"currencyCode\":\"USD\"},"
    + "\"totalEffectiveRate\":null,\"advanceRate\":1,"
    + "\"foreignCurrencyDelivery\":\"WIRE_TRANSFER\",\"categoryCode\":\"90302\","
    + "\"events\":[{\"sequenceNumber\":\"000000000001\",\"type\":\"SETTLEMENT\","
    + "\"date\":\"2026-06-07T08:30:00.000Z\",\"dueDate\":null,\"exchangeRate\":null,"
    + "\"localAmount\":null,\"foreignAmount\":{\"amount\":6000,"
    + "\"currencyCode\":\"USD\"},\"outstandingBalance\":null,"
    + "\"totalEffectiveRate\":null,\"advanceRate\":null,"
    + "\"foreignCurrencyDelivery\":null,\"categoryCode\":null,"
    + "\"foreignParty\":{\"name\":\"ACME Corp\",\"countryCode\":\"US\","
    + "\"relationshipCode\":\"50\"}}],\"createdAt\":\"2026-12-28T12:00:00.000Z\","
    + "\"updatedAt\":\"2026-12-28T12:00:00.000Z\"}";

  private FakePluggyServer server;
  private PluggyClient client;

  @BeforeEach
  void setUp() throws IOException {
    server = new FakePluggyServer();
    client = PluggyClient.builder()
      .clientIdAndSecret("client-id", "client-secret")
      .baseUrl(server.url())
      .noAuthInterceptor()
      .build();
  }

  @AfterEach
  void tearDown() {
    server.close();
  }

  private void respond(String path, String body) {
    server.on("GET", path, request -> FakePluggyServer.Reply.json(200, body));
  }

  private String lastQuery() {
    return server.received().get(server.received().size() - 1).query;
  }

  @Test
  void getExchangeOperation_parsesExampleWithNulls() throws IOException {
    respond("/exchange-operations/" + ID, OPERATION);

    ExchangeOperation operation = client.service().getExchangeOperation(ID).execute().body();

    assertNull(lastQuery());
    assertEquals(ID, operation.getId());
    assertEquals(ITEM_ID, operation.getItemId());
    assertEquals(ExchangeOperationType.BUY.getValue(), operation.getType());
    assertEquals(Date.from(Instant.parse("2026-03-07T08:30:00Z")), operation.getOperationDate());
    assertEquals("2026-09-07", operation.getDueDate());
    assertEquals("12345678000195", operation.getInstitution().getCnpj());
    assertNull(operation.getIntermediary());
    assertNull(operation.getTotalEffectiveRate());
    assertEquals(5.1234, operation.getExchangeRate().getAmount());
    assertEquals("USD", operation.getForeignAmount().getCurrencyCode());
    assertEquals(1.0, operation.getAdvanceRate());

    ExchangeOperationEvent event = operation.getEvents().get(0);
    assertEquals(ExchangeOperationEventType.SETTLEMENT.getValue(), event.getType());
    assertNull(event.getDueDate());
    assertNull(event.getExchangeRate());
    assertNull(event.getForeignCurrencyDelivery());
    assertEquals(6000.0, event.getForeignAmount().getAmount());
    assertEquals("US", event.getForeignParty().getCountryCode());
  }

  @Test
  void getExchangeOperation_nullEventsAndUnknownValues() throws IOException {
    respond("/exchange-operations/" + ID,
      "{\"type\":\"SWAP\",\"foreignCurrencyDelivery\":\"CARRIER_PIGEON\",\"events\":null}");

    ExchangeOperation operation = client.service().getExchangeOperation(ID).execute().body();

    assertEquals("SWAP", operation.getType());
    assertEquals("CARRIER_PIGEON", operation.getForeignCurrencyDelivery());
    assertNull(operation.getEvents());
  }

  @Test
  void getExchangeOperations_followsCursor() throws IOException {
    respond("/exchange-operations", "{\"results\":[" + OPERATION + "],"
      + "\"next\":\"?itemId=" + ITEM_ID + "&after=" + CURSOR + "\"}");

    ExchangeOperationsCursorResponse page =
      client.service().getExchangeOperations(ITEM_ID).execute().body();

    assertEquals("itemId=" + ITEM_ID, lastQuery());
    assertEquals(ID, page.getResults().get(0).getId());
    assertTrue(page.hasNext());

    client.service().getExchangeOperations(ITEM_ID,
      new ExchangeOperationsCursorSearchRequest().after(page.getNextCursor())).execute();

    // the cursor goes back on the wire exactly as the API sent it
    assertEquals("itemId=" + ITEM_ID + "&after=" + CURSOR, lastQuery());
    assertEquals(2, server.received("/exchange-operations").size());
  }

  @Test
  void getExchangeOperations_lastPage_hasNoCursor() throws IOException {
    respond("/exchange-operations", "{\"results\":[],\"next\":null}");

    ExchangeOperationsCursorResponse page =
      client.service().getExchangeOperations(ITEM_ID).execute().body();

    assertTrue(page.getResults().isEmpty());
    assertNull(page.getNextCursor());
    assertFalse(page.hasNext());
  }

  @Test
  void getItem_exchangeOperationsStatus_parsed() throws IOException {
    respond("/items/" + ITEM_ID, "{\"executionStatus\":\"EXCHANGE_OPERATIONS_IN_PROGRESS\","
      + "\"statusDetail\":{\"exchangeOperations\":{\"isUpdated\":true}}}");

    ItemResponse item = client.service().getItem(ITEM_ID).execute().body();

    assertEquals(ExecutionStatus.EXCHANGE_OPERATIONS_IN_PROGRESS, item.getExecutionStatus());
    assertTrue(item.getStatusDetail().getExchangeOperations().isUpdated());
  }
}
