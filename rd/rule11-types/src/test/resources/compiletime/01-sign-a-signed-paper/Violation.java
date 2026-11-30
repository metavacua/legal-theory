// Signing a signed paper: only an UnsignedPaper has sign(Signature); a SignedPaper has no such method.
// expect: compiler.err.cant.resolve.location.args
// line: 11

import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.signature.Signature;

class Violation {
  SignedPaper<Frcp11> again(SignedPaper<Frcp11> signed, Signature signature) {
    return signed.sign(signature);
  }
}
