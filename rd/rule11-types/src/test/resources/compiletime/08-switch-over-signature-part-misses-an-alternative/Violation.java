// A switch over the sealed SignaturePart that leaves out SignedPart, with no default, is not exhaustive.
// expect: compiler.err.not.exhaustive
// line: 10

import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;

class Violation {
  String describe(SignaturePart part) {
    return switch (part) {
      case UnsignedPart u -> "unsigned";
    };
  }
}
