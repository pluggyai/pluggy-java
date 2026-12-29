package ai.pluggy.client.response;

import com.google.gson.annotations.SerializedName;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Values of {@link ExchangeOperationEvent#getType()}. */
@AllArgsConstructor
public enum ExchangeOperationEventType {

  /** The operation was contracted */
  @SerializedName("CONTRACTING")
  CONTRACTING("CONTRACTING"),

  /** The terms of the operation were changed */
  @SerializedName("AMENDMENT")
  AMENDMENT("AMENDMENT"),

  /** The operation was cancelled */
  @SerializedName("CANCELLATION")
  CANCELLATION("CANCELLATION"),

  /** The operation was settled, in full or in part */
  @SerializedName("SETTLEMENT")
  SETTLEMENT("SETTLEMENT"),

  /** The operation was written off */
  @SerializedName("WRITE_OFF")
  WRITE_OFF("WRITE_OFF"),

  /** A write-off was reversed */
  @SerializedName("WRITE_OFF_REVERSAL")
  WRITE_OFF_REVERSAL("WRITE_OFF_REVERSAL"),

  /** The operation was annulled */
  @SerializedName("ANNULMENT")
  ANNULMENT("ANNULMENT"),

  /** A value not covered by the ones above */
  @SerializedName("OTHER")
  OTHER("OTHER");

  @Getter
  private String value;
}
