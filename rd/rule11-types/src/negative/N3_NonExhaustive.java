import rule11.Rule11.*;
/** Must NOT compile: a switch over the warrant alternatives of Rule 11(b)(2) must cover both. */
class N3_NonExhaustive { static String f(Warrant w) { return switch (w) { case ExistingLaw e -> "existing law"; }; } }
