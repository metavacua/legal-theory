import rule11.Rule11.*;
/** Must NOT compile: the support alternatives of Rule 11(b)(3) are closed (a third kind cannot be added). */
record N5_ClosedAlternative(String x) implements FactSupport {}
