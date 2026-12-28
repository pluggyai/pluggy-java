package ai.pluggy.client.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** An amount and its currency. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeOperationMoney {

  Double amount;

  /** ISO 4217 currency code. */
  String currencyCode;
}
