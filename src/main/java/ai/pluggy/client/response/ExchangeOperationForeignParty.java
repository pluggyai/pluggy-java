package ai.pluggy.client.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Party abroad in an exchange operation event. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeOperationForeignParty {

  /** Name of the party, may be null. */
  String name;

  /** Country of the party, may be null. */
  String countryCode;

  /** Code of the relationship between the client and the party, may be null. */
  String relationshipCode;
}
