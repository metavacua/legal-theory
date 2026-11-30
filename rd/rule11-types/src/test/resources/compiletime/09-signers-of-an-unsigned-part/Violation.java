// Reading signers() from an UnsignedPart: only a SignedPart has signers.
// expect: compiler.err.cant.resolve.location.args
// line: 11

import io.github.metavacua.rule11.document.signature.SignerParagraph;
import io.github.metavacua.rule11.document.signature.UnsignedPart;
import java.util.List;

class Violation {
  List<SignerParagraph> signersOf(UnsignedPart part) {
    return part.signers().toList();
  }
}
