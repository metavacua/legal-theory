package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_UNITS;

import java.util.Objects;

import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.rule.Provision;

/** "The challenged paper, claim, defense, contention, or denial": the units that can be withdrawn or corrected, each named by its identity. */
@Provision(C_2_S2_UNITS)
public sealed interface ChallengedUnit permits ChallengedUnit.OfPaper, ChallengedUnit.OfLegalContention, ChallengedUnit.OfFactualContention, ChallengedUnit.OfDenial {

  record OfPaper(PaperId id) implements ChallengedUnit {
    public OfPaper {
      Objects.requireNonNull(id, "id");
    }
  }

  record OfLegalContention(ContentionId id) implements ChallengedUnit {
    public OfLegalContention {
      Objects.requireNonNull(id, "id");
    }
  }

  record OfFactualContention(FactId id) implements ChallengedUnit {
    public OfFactualContention {
      Objects.requireNonNull(id, "id");
    }
  }

  record OfDenial(DenialId id) implements ChallengedUnit {
    public OfDenial {
      Objects.requireNonNull(id, "id");
    }
  }
}
