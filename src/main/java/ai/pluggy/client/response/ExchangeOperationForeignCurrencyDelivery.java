package ai.pluggy.client.response;

import com.google.gson.annotations.SerializedName;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** How the foreign currency is delivered: values of {@code foreignCurrencyDelivery}. */
@AllArgsConstructor
public enum ExchangeOperationForeignCurrencyDelivery {

  /** Foreign currency deposit account in Brazil */
  @SerializedName("DOMESTIC_FOREIGN_CURRENCY_ACCOUNT")
  DOMESTIC_FOREIGN_CURRENCY_ACCOUNT("DOMESTIC_FOREIGN_CURRENCY_ACCOUNT"),

  /** Exporter's deposit or payment account at an institution abroad */
  @SerializedName("EXPORTER_ACCOUNT_OR_PAYMENT_ABROAD")
  EXPORTER_ACCOUNT_OR_PAYMENT_ABROAD("EXPORTER_ACCOUNT_OR_PAYMENT_ABROAD"),

  /** Cash or traveller's cheques */
  @SerializedName("CASH_OR_TRAVELLERS_CHEQUES")
  CASH_OR_TRAVELLERS_CHEQUES("CASH_OR_TRAVELLERS_CHEQUES"),

  /** Prepaid card */
  @SerializedName("PREPAID_CARD")
  PREPAID_CARD("PREPAID_CARD"),

  /** Wire transfer */
  @SerializedName("WIRE_TRANSFER")
  WIRE_TRANSFER("WIRE_TRANSFER"),

  /** No movement of funds */
  @SerializedName("NO_MOVEMENT")
  NO_MOVEMENT("NO_MOVEMENT"),

  /** The institution's generic "others" option */
  @SerializedName("OTHERS")
  OTHERS("OTHERS"),

  /** Sight letter of credit */
  @SerializedName("SIGHT_LETTER_OF_CREDIT")
  SIGHT_LETTER_OF_CREDIT("SIGHT_LETTER_OF_CREDIT"),

  /** Term letter of credit */
  @SerializedName("TERM_LETTER_OF_CREDIT")
  TERM_LETTER_OF_CREDIT("TERM_LETTER_OF_CREDIT"),

  /** Deposit account */
  @SerializedName("DEPOSIT_ACCOUNT")
  DEPOSIT_ACCOUNT("DEPOSIT_ACCOUNT"),

  /** Cheque */
  @SerializedName("CHEQUE")
  CHEQUE("CHEQUE"),

  /** Securities */
  @SerializedName("SECURITIES")
  SECURITIES("SECURITIES"),

  /** Symbolic operation */
  @SerializedName("SYMBOLIC")
  SYMBOLIC("SYMBOLIC"),

  /** Exporter's deposit account held abroad */
  @SerializedName("EXPORTER_ACCOUNT_HELD_ABROAD")
  EXPORTER_ACCOUNT_HELD_ABROAD("EXPORTER_ACCOUNT_HELD_ABROAD"),

  /** Reciprocal payments and credits agreement */
  @SerializedName("RECIPROCAL_PAYMENTS_AGREEMENT")
  RECIPROCAL_PAYMENTS_AGREEMENT("RECIPROCAL_PAYMENTS_AGREEMENT"),

  /** A value not covered by the ones above */
  @SerializedName("OTHER")
  OTHER("OTHER");

  @Getter
  private String value;
}
