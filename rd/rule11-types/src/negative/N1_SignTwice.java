import rule11.Rule11.*;
/** Must NOT compile: only an Unsigned paper can be signed. */
class N1_SignTwice { static void f(Paper<Frcp11, Signed> signed, Signature s) { Paper.sign(signed, s); } }
