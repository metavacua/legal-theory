import rule11.Rule11.*;
/** Must NOT compile: the state classes are phantom; no one can construct a Signed marker to forge a state. */
class N2_PhantomState { Object f() { return new Signed(); } }
