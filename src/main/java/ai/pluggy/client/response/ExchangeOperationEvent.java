package ai.pluggy.client.response;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Something that happened to an exchange operation. It carries only the values the institution
 * reported for it; the others are null.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeOperationEvent {

  /** Sequence number of the event, assigned by the Central Bank of Brazil. */
  String sequenceNumber;

  /**
   * A value of {@link ExchangeOperationEventType}. A String, so that values added later are passed
   * through.
   */
  String type;

  /** When the event happened. */
  Date date;

  /** Due date of the operation, as YYYY-MM-DD. */
  String dueDate;

  /** Exchange rate, in BRL per unit of foreign currency. */
  ExchangeOperationMoney exchangeRate;

  /** Value of the operation in BRL. */
  ExchangeOperationMoney localAmount;

  /** Value of the operation in the foreign currency. */
  ExchangeOperationMoney foreignAmount;

  /** Outstanding balance of the operation. */
  ExchangeOperationMoney outstandingBalance;

  /**
   * Total effective rate (VET): cost in BRL per unit of foreign currency, including fees and taxes.
   * It is not a total amount.
   */
  ExchangeOperationMoney totalEffectiveRate;

  /** Share of the local currency advanced, as a fraction: 1 is 100%. */
  Double advanceRate;

  /**
   * A value of {@link ExchangeOperationForeignCurrencyDelivery}. A String, so that values added
   * later are passed through.
   */
  String foreignCurrencyDelivery;

  /** 5 digit code of the nature of the operation, as reported by the institution. */
  String categoryCode;

  /** Party abroad in the event. */
  ExchangeOperationForeignParty foreignParty;
}
