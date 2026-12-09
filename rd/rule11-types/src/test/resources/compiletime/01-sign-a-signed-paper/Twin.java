// Twin of Violation.java: the same call on an unsigned paper compiles.
// expect: compiles

import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.signature.Signature;

class Twin {
  SignedPaper<Frcp11> once(UnsignedPaper<Frcp11> unsigned, Signature signature) {
    return unsigned.sign(signature);
  }
}
