package io.github.metavacua.rule11.domain.signature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.shared.NonEmpty;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Rule 11(a): "must be signed by at least one attorney of record in the attorney's name or by a party personally if the party is unrepresented. The paper
 * must state the signer's address, e-mail address, and telephone number. Unless a rule or statute specifically states otherwise, a pleading need not be
 * verified or accompanied by an affidavit." Signing is a human act: the types record a signature that a person supplied.
 */
class SignatureTest {

  private static final ContactDetails CONTACT = new ContactDetails("1 Placeholder Way (not an address)", "who@example.invalid", "+0 000 000 0000");

  @Test
  void aSignerIsAnAttorneyOfRecordOrAnUnrepresentedPartyAndThereIsNoThird() {
    Signer attorney = new AttorneyOfRecord("A. Attorney (a placeholder)", CONTACT);
    Signer party = new UnrepresentedParty("B. Party (a placeholder)", CONTACT);
    assertEquals(Set.of(AttorneyOfRecord.class, UnrepresentedParty.class), Set.of(Signer.class.getPermittedSubclasses()));
    for (Signer s : List.of(attorney, party)) {
      String kind = switch (s) {
        case AttorneyOfRecord a -> "attorney of record: " + a.name();
        case UnrepresentedParty p -> "unrepresented party: " + p.name();
      };
      assertTrue(kind.endsWith(s.name()));
      assertEquals(CONTACT, s.contact());
    }
  }

  @Test
  void anAttorneyAndAnUnrepresentedPartyWithTheSameNameAndContactAreNotTheSameSigner() {
    assertNotEquals(new AttorneyOfRecord("Same (a placeholder)", CONTACT), new UnrepresentedParty("Same (a placeholder)", CONTACT));
    assertEquals(new AttorneyOfRecord("Same (a placeholder)", CONTACT), new AttorneyOfRecord("Same (a placeholder)", CONTACT));
  }

  @Test
  void theContactDetailsMustStateTheAddressTheEmailAddressAndTheTelephoneNumberAllThree() {
    assertThrows(IllegalArgumentException.class, () -> new ContactDetails("", "who@example.invalid", "+0 000"));
    assertThrows(IllegalArgumentException.class, () -> new ContactDetails("1 Placeholder Way", " ", "+0 000"));
    assertThrows(IllegalArgumentException.class, () -> new ContactDetails("1 Placeholder Way", "who@example.invalid", "\t"));
    assertEquals("1 Placeholder Way (not an address)", CONTACT.address());
    assertEquals("who@example.invalid", CONTACT.email());
    assertEquals("+0 000 000 0000", CONTACT.telephone());
  }

  @Test
  void aSignerNeedsANameAndContactDetails() {
    assertThrows(IllegalArgumentException.class, () -> new AttorneyOfRecord(" ", CONTACT));
    assertThrows(IllegalArgumentException.class, () -> new UnrepresentedParty("", CONTACT));
    assertThrows(NullPointerException.class, () -> new AttorneyOfRecord("A. Attorney", null));
    assertThrows(NullPointerException.class, () -> new UnrepresentedParty("B. Party", null));
  }

  @Test
  void aSignatureHasAtLeastOneSignerInTheOrderGivenTheDateAndTheDigestOfWhatWasSigned() {
    Signer attorney = new AttorneyOfRecord("A. Attorney (a placeholder)", CONTACT);
    Signer party = new UnrepresentedParty("B. Party (a placeholder)", CONTACT);
    Signature both = new Signature(NonEmpty.of(party, attorney), LocalDate.of(2000, 1, 3), Sha256.of("content"));
    assertEquals(List.of(party, attorney), both.signers().toList());
    assertEquals(LocalDate.of(2000, 1, 3), both.date());
    assertEquals(Sha256.of("content"), both.contentDigest());
    assertEquals(1, new Signature(NonEmpty.of(attorney), LocalDate.of(2000, 1, 3), Sha256.of("x")).signers().size());
    assertEquals(Signature.class.getRecordComponents()[0].getType(), NonEmpty.class, "the signers are a NonEmpty: a signature with no signer cannot be built");
  }

  @Test
  void aSignatureNeedsItsThreeComponents() {
    NonEmpty<Signer> signers = NonEmpty.of(new AttorneyOfRecord("A. Attorney", CONTACT));
    assertThrows(NullPointerException.class, () -> new Signature(null, LocalDate.of(2000, 1, 3), Sha256.of("x")));
    assertThrows(NullPointerException.class, () -> new Signature(signers, null, Sha256.of("x")));
    assertThrows(NullPointerException.class, () -> new Signature(signers, LocalDate.of(2000, 1, 3), null));
  }

  @Test
  void aPaperIsNotVerifiedUnlessItIsAccompaniedByAnAffidavit() {
    Verification none = new NotRequired();
    Verification verified = new Verified(new Affidavit("A. Declarant (a placeholder)", Statement.of("A declaration (a placeholder).")));
    assertEquals(Set.of(NotRequired.class, Verified.class), Set.of(Verification.class.getPermittedSubclasses()));
    assertEquals(new NotRequired(), none);
    for (Verification v : List.of(none, verified)) {
      String text = switch (v) {
        case NotRequired n -> "not required";
        case Verified x -> "verified by " + x.affidavit().declarant();
      };
      assertTrue(text.startsWith("not required") || text.startsWith("verified by A. Declarant"));
    }
    assertNotEquals(none, verified);
  }

  @Test
  void anAffidavitNeedsAWhoAndAWhat() {
    assertThrows(IllegalArgumentException.class, () -> new Affidavit("", Statement.of("x")));
    assertThrows(NullPointerException.class, () -> new Affidavit("A. Declarant", null));
    assertThrows(NullPointerException.class, () -> new Verified(null));
    assertEquals("A. Declarant", new Affidavit("A. Declarant", Statement.of("x")).declarant());
  }
}
