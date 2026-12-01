package io.github.metavacua.rule11.shared;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The ids that the structure of a document gives its own nodes: the identity, subdivisions (a) and (b) and what stands in them. A node of a document has one id, and a
 * document refuses two nodes that have the same, so nothing that a paper holds (a legal contention, a factual contention, a denial, the paper itself) can have one of
 * these ids: a paper that did would be stored and loaded, and would have no document. The document's own nodes take their ids from here, so that the composer, which makes the
 * document, and the model, which refuses the ids, name them from one place; the database says the same in a CHECK, which a test compares with this list.
 *
 * <p>The id of a constant is its name in lower case ({@code B_3_SUPPORTED} is {@code b_3_supported}). The paragraph of a signer is not a constant, since a paper has as many as it
 * has signers: it is {@code a_signer_} and the signer's number ({@link #signer}).
 */
public enum StructureId {
  IDENTITY, IDENTITY_1,
  A, A_UNSIGNED, A_SIGNED, A_VERIFICATION,
  B, B_LEAD, B_LEAD_1, B_LEAD_2,
  B_1, B_1_1,
  B_2,
  B_3, B_3_SUPPORTED, B_3_IDENTIFIED,
  B_4, B_4_WARRANTED, B_4_IDENTIFIED, B_4_NONE;

  private static final String SIGNER = "a_signer_";
  private static final Pattern SIGNER_ID = Pattern.compile(SIGNER + "[0-9]+");
  private static final Set<String> VALUES = Arrays.stream(values()).map(StructureId::value).collect(Collectors.toUnmodifiableSet());

  /** The id, as the nodes of a document and the formats write it. */
  public String value() { return name().toLowerCase(Locale.ROOT); }

  /** The id of the paragraph of the signer with this number, from 1: {@code a_signer_1}. */
  public static String signer(int number) { return SIGNER + Checks.itemNumber(number, "a signer"); }

  /** Whether the structure of a document uses the id: it is one of the constants, or it is the paragraph of a signer. */
  public static boolean uses(String id) { return VALUES.contains(id) || SIGNER_ID.matcher(id).matches(); }
}
