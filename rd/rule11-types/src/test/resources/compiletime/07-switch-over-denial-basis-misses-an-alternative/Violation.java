// A switch over the sealed DenialBasis that leaves out BeliefOrLackOfInformation, with no default, is not exhaustive.
// expect: compiler.err.not.exhaustive
// line: 10

import io.github.metavacua.rule11.domain.denial.DenialBasis;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;

class Violation {
  String describe(DenialBasis basis) {
    return switch (basis) {
      case WarrantedOnEvidence w -> "warranted on the evidence";
    };
  }
}
