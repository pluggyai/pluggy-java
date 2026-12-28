package ai.pluggy.client.response;

import com.google.gson.annotations.SerializedName;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Values of {@link ExchangeOperation#getType()}, as the institution reports them. */
@AllArgsConstructor
public enum ExchangeOperationType {

  /** Reported as a purchase of foreign currency */
  @SerializedName("BUY")
  BUY("BUY"),

  /** Reported as a sale of foreign currency */
  @SerializedName("SELL")
  SELL("SELL");

  @Getter
  private String value;
}
