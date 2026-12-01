package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code paper}: what identifies a paper (Rule 11(a), "every pleading, written motion, and other paper") and the columns that say which
 * alternatives it has ({@code state}, {@code verification}, {@code denials_statement}). A row mirrors its table and states no rule: {@link RowsToPaper} turns
 * it into the model through the model's constructors.
 *
 * @param court the court that the paper is presented to, if it names one (Rule 11(b), "By presenting to the court")
 * @param inquiryText the signer's own account of the inquiry made before the paper was presented, if the signer gives one (Rule 11(b), "formed after an inquiry
 *                    reasonable under the circumstances")
 * @param denialsStatement the paper's statement that it denies no factual contention, if it makes one (Rule 11(b)(4)); absent when the paper lists denials or
 *                         says nothing about them
 */
public record PaperRow(String id, String regimeId, String category, String title, Optional<String> court, String matter, String proponent, String docDate,
                       String purposeText, Optional<String> inquiryText, Optional<String> denialsStatement, String verification, String state) {

  public PaperRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(regimeId, "regimeId");
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(court, "court");
    Objects.requireNonNull(matter, "matter");
    Objects.requireNonNull(proponent, "proponent");
    Objects.requireNonNull(docDate, "docDate");
    Objects.requireNonNull(purposeText, "purposeText");
    Objects.requireNonNull(inquiryText, "inquiryText");
    Objects.requireNonNull(denialsStatement, "denialsStatement");
    Objects.requireNonNull(verification, "verification");
    Objects.requireNonNull(state, "state");
  }
}
