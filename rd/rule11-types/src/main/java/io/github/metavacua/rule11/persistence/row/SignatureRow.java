package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code signature}: the date a person signed and the digest of the content that was signed. Signing is a human act; the row records it. */
public record SignatureRow(String paperId, String signedOn, String contentSha256) {

  public SignatureRow {
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(signedOn, "signedOn");
    Objects.requireNonNull(contentSha256, "contentSha256");
  }
}
