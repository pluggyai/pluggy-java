package ai.pluggy.client.response;

import java.util.Date;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A foreign exchange operation. Amendments are not applied to it: apart from
 * {@code outstandingBalance} and {@code dueDate}, it keeps the values it was contracted with, and
 * later changes appear only in {@code events}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeOperation {

  /** Primary identifier. */
  String id;

  /** Identifier of the item linked to the operation. */
  String itemId;

  /** Identifier of the operation at the institution. */
  String providerId;

  /** Registration number at the Central Bank of Brazil; null while the operation has none. */
  String operationNumber;

  /**
   * A value of {@link ExchangeOperationType}. A String, so that values added later are passed
   * through.
   */
  String type;

  /** When the operation was contracted. */
  Date operationDate;

  /** Due date of the operation, as YYYY-MM-DD. */
  String dueDate;

  /** Institution authorized to carry out the operation. */
  ExchangeOperationInstitution institution;

  /** Intermediary institution, may be null. */
  ExchangeOperationInstitution intermediary;

  /** Exchange rate, in BRL per unit of foreign currency. */
  ExchangeOperationMoney exchangeRate;

  /** Value of the operation in BRL. */
  ExchangeOperationMoney localAmount;

  /** Value of the operation in the foreign currency. */
  ExchangeOperationMoney foreignAmount;

  /** Outstanding balance of the operation, may be null. */
  ExchangeOperationMoney outstandingBalance;

  /**
   * Total effective rate (VET): cost in BRL per unit of foreign currency, including fees and taxes.
   * It is not a total amount. May be null.
   */
  ExchangeOperationMoney totalEffectiveRate;

  /** Share of the local currency advanced, as a fraction: 1 is 100%. May be null. */
  Double advanceRate;

  /**
   * A value of {@link ExchangeOperationForeignCurrencyDelivery}. A String, so that values added
   * later are passed through.
   */
  String foreignCurrencyDelivery;

  /** 5 digit code of the nature of the operation, as reported by the institution. */
  String categoryCode;

  /**
   * Events, oldest first. Null when they were never collected, empty when the institution has none.
   */
  List<ExchangeOperationEvent> events;

  /** When the operation was first stored. */
  Date createdAt;

  /** When the operation was last stored. */
  Date updatedAt;
}
