// Twin of Violation.java: the same call on a SignedPart compiles.
// expect: compiles

import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.SignerParagraph;
import java.util.List;

class Twin {
  List<SignerParagraph> signersOf(SignedPart part) {
    return part.signers().toList();
  }
}
