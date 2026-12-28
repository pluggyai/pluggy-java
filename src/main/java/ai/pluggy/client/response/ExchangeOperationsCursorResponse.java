package ai.pluggy.client.response;

import ai.pluggy.utils.Cursors;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * GET /exchange-operations response: one cursor-paginated page of exchange operations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeOperationsCursorResponse {

  List<ExchangeOperation> results;
  /**
   * Query string to fetch the next page (e.g. {@code ?itemId=...&after=<cursor>}), or null on
   * the last page. Use {@link #getNextCursor()} to extract the cursor.
   */
  String next;

  /**
   * @return the URL-decoded {@code after} cursor to request the next page with, or null when this
   * is the last page.
   */
  public String getNextCursor() {
    return Cursors.parseAfterCursor(next);
  }

  /**
   * @return true when there is another page to fetch
   */
  public boolean hasNext() {
    return getNextCursor() != null;
  }
}
