package ai.pluggy.client.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A financial institution. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExchangeOperationInstitution {

  /** CNPJ, as reported by the institution. It can be alphanumeric. */
  String cnpj;

  /** Name of the institution, may be null. */
  String name;
}
