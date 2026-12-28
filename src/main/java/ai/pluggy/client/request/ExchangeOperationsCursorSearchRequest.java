package ai.pluggy.client.request;

import static ai.pluggy.utils.Asserts.assertNotNull;

import java.util.HashMap;

/**
 * Query params for GET /exchange-operations (cursor pagination). {@code itemId} is passed
 * separately to the service method.
 */
public class ExchangeOperationsCursorSearchRequest extends HashMap<String, Object> {

  /**
   * @param after String - opaque cursor from a previous response
   * ({@code ExchangeOperationsCursorResponse#getNextCursor()}).
   * @return this instance, useful to continue adding params
   */
  public ExchangeOperationsCursorSearchRequest after(String after) {
    assertNotNull(after, "after");
    put("after", after);
    return this;
  }

  public String getAfter() {
    return (String) get("after");
  }
}
