// Twin of Violation.java: with both alternatives of Rule 11(b)(4), and still no default, the switch is exhaustive.
// expect: compiles

import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.DenialBasis;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;

class Twin {
  String describe(DenialBasis basis) {
    return switch (basis) {
      case WarrantedOnEvidence w -> "warranted on the evidence";
      case BeliefOrLackOfInformation b -> "belief or lack of information";
    };
  }
}
