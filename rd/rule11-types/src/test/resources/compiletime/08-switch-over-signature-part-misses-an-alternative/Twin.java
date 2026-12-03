// Twin of Violation.java: with both states of subdivision (a), and still no default, the switch is exhaustive.
// expect: compiles

import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;

class Twin {
  String describe(SignaturePart part) {
    return switch (part) {
      case UnsignedPart u -> "unsigned";
      case SignedPart s -> "signed";
    };
  }
}
