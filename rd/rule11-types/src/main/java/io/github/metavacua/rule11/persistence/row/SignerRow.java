package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/**
 * A row of the table {@code signer}: an attorney of record or an unrepresented party who signs, with the contact details that Rule 11(a) requires.
 *
 * @param id the database's own number, which gives the order of the signers; the adapter does not write it
 * @param kind {@code ATTORNEY_OF_RECORD} or {@code UNREPRESENTED_PARTY}
 */
public record SignerRow(long id, String paperId, String kind, String name, String address, String email, String telephone) {

  public SignerRow {
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(address, "address");
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(telephone, "telephone");
  }
}
