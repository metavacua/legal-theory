/*
 * Rule11.java - Federal Rule of Civil Procedure 11(a)-(b) as the form: the structure of a paper that will be signed.
 *
 * What it is
 *  - The rule's own text is embedded once (RULE). Every Java type below carries, in @Of, the phrase of the rule it
 *    embodies: interfaces (Signing, Recipient, Warrant, Support, Basis), records (Paper, Signer, Contact, ...), enums
 *    (Kind, Capacity, ...: the rule's closed lists), the class Refusal (the rule's "must"), and the objects that are
 *    instances of them (a Paper). main prints the mapping, derived from the annotations, and checks it.
 *  - The words of any rendering are the rule's words passed through a lexicon (the view); the code holds none. The
 *    author's text goes in slots. The same types are read as the blank form, as the data an author or an LLM fills,
 *    and as a relational schema.
 *  - What a paper says is irrelevant to its structure: Rule 11 names no subject, so every slot takes any text.
 *  - It uses no deprecated Java element, none planned for removal, and no preview feature: a check compiles this source
 *    with javac's lint against release 21 and against the running release, and fails on any report.
 *
 * What it is not
 *  - Nothing here judges. "The court must strike", "promptly", "nonfrivolous", "reasonable" ... are the receiving
 *    body's acts and standards: they are declared external (@Of(external = ...)) and only their words are kept.
 *  - Rule 11(c) (sanctions), (d) and (e) are not part of the form.
 *
 * Run (JDK 21 or later, nothing else; verified on 21, 25 and 26):   java rd/Rule11.java
 *   or: javac -Xlint:deprecation,removal,dep-ann,strictfp,synchronization,preview -Werror -d DIR rd/Rule11.java && java -cp DIR Rule11
 */
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public final class Rule11 {
    private Rule11() {}

    // ======================================================================================================
    // 1. THE RULE. The only source of words and of structure. (U+2014 is the rule's em dash.)
    // ======================================================================================================
    record Provision(String id, String text) {}

    /** Rule 11(a)-(b) as published at the Legal Information Institute; the provisions joined by newlines have this SHA-256. */
    static final String SOURCE = "https://www.law.cornell.edu/rules/frcp/rule_11, retrieved 2026-11-30";
    static final String DIGEST = "a696512f576eb2aca2661802665f0f69a92fc96b68fe008573afc7a359d754c2";

    static String digest() throws java.security.NoSuchAlgorithmException {
        String text = RULE.stream().map(Provision::text).collect(Collectors.joining("\n"));
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    static final List<Provision> RULE = List.of(
        new Provision("a", "(a) Signature. Every pleading, written motion, and other paper must be signed by at least one attorney of record in the attorney's name—or by a party personally if the party is unrepresented. The paper must state the signer's address, e-mail address, and telephone number. Unless a rule or statute specifically states otherwise, a pleading need not be verified or accompanied by an affidavit. The court must strike an unsigned paper unless the omission is promptly corrected after being called to the attorney's or party's attention."),
        new Provision("b", "(b) Representations to the Court. By presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:"),
        new Provision("b1", "(1) it is not being presented for any improper purpose, such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation;"),
        new Provision("b2", "(2) the claims, defenses, and other legal contentions are warranted by existing law or by a nonfrivolous argument for extending, modifying, or reversing existing law or for establishing new law;"),
        new Provision("b3", "(3) the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after a reasonable opportunity for further investigation or discovery; and"),
        new Provision("b4", "(4) the denials of factual contentions are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a lack of information."));

    // ======================================================================================================
    // 2. THE MAPPING. @Of(in, is): this element embodies the phrase `is` of provision(s) `in`. "head...tail" points at
    //    the span that begins with head and ends with tail. Roles are not declared; they are derived (see phrases()):
    //    UNIT = a maximal phrase (units tile a provision exactly), MARK = an alternative the rule lists (an enum
    //    constant or a sealed alternative), LABEL = any other nested phrase, EXTERNAL = the receiving body's act.
    // ======================================================================================================
    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.METHOD})
    @Repeatable(Of.All.class)
    @interface Of {
        String[] in();
        String is();
        boolean heading() default false;
        String external() default "";

        @Retention(RetentionPolicy.RUNTIME)
        @Target({ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.METHOD})
        @interface All { Of[] value(); }
    }

    // ======================================================================================================
    // 3. THE TYPES. Rule 11(a): signature.
    // ======================================================================================================
    /** "Every pleading, written motion, and other paper" - a closed list of the rule, hence an enum. */
    public enum Kind {
        @Of(in = "a", is = "Every pleading") @Of(in = "b", is = "a pleading") PLEADING,
        @Of(in = {"a", "b"}, is = "written motion") WRITTEN_MOTION,
        @Of(in = {"a", "b"}, is = "other paper") OTHER_PAPER
    }

    /** Who signs, and who certifies: an attorney, or a party who is unrepresented. */
    public enum Capacity {
        @Of(in = "a", is = "attorney of record in the attorney's name") @Of(in = "b", is = "an attorney") ATTORNEY,
        @Of(in = "a", is = "a party personally if the party is unrepresented") @Of(in = "b", is = "unrepresented party") UNREPRESENTED_PARTY
    }

    /** "The paper must state the signer's address, e-mail address, and telephone number." */
    @Of(in = "a", is = "The paper must state...telephone number.")
    public record Contact(
            @Of(in = "a", is = "the signer's address") String address,
            @Of(in = "a", is = "e-mail address") String email,
            @Of(in = "a", is = "telephone number") String telephone) {
        public Contact {
            address = text(address, Contact.class, "address");
            email = text(email, Contact.class, "email");
            telephone = text(telephone, Contact.class, "telephone");
        }
    }

    /** One signer: a capacity, the name signed, and the contact details the paper must state. */
    @Of(in = "a", is = "must be signed by")
    public record Signer(Capacity capacity, String name, Contact contact) {
        public Signer {
            req(capacity, Signer.class, "capacity");
            name = text(name, Signer.class, "name");
            req(contact, Signer.class, "contact");
        }
    }

    /** The state of the signature. A paper is Unsigned until a qualifying signer signs it. */
    @Of(in = "a", is = "(a) Signature.", heading = true)
    public sealed interface Signing permits Unsigned, Signed {}

    @Of(in = "a", is = "The court must strike...attention.")
    @Of(in = "a", is = "an unsigned paper")
    @Of(in = "a", is = "The court must strike", external = "the court's own act; the form records the state, the court acts on it")
    @Of(in = "a", is = "after being called to the attorney's or party's attention", external = "notice is a fact of the proceeding, not of the paper")
    public record Unsigned() implements Signing {}

    /** "must be signed by at least one ...": a List that is checked for being non-empty (the JDK has no NonEmpty). */
    public record Signed(@Of(in = "a", is = "must be signed by at least one") List<Signer> signers) implements Signing {
        public Signed {
            signers = List.copyOf(signers);
            need(!signers.isEmpty(), Problem.EMPTY, Signed.class, "signers");
        }
    }

    /** "Unless a rule or statute specifically states otherwise, a pleading need not be verified or accompanied by an affidavit." */
    public enum Means {
        @Of(in = "a", is = "verified") VERIFIED,
        @Of(in = "a", is = "accompanied by an affidavit") AFFIDAVIT
    }

    @Of(in = "a", is = "Unless a rule...an affidavit.")
    public record Verification(Means means,
            @Of(in = "a", is = "a rule or statute specifically states otherwise") String requiredBy) {
        public Verification {
            req(means, Verification.class, "means");
            requiredBy = text(requiredBy, Verification.class, "requiredBy");
        }
    }

    // ---- Rule 11(b): representations to the court -----------------------------------------------------------
    /** "the court": the receiving body. Courts are one instance; governors, legislatures and agencies are others. */
    @Of(in = "b", is = "the court")
    public sealed interface Recipient permits Court, Executive, Legislature, Agency { String name(); }

    public record Court(String name) implements Recipient {
        public Court { name = text(name, Court.class, "name"); }
    }
    public record Executive(String name) implements Recipient {
        public Executive { name = text(name, Executive.class, "name"); }
    }
    public record Legislature(String name) implements Recipient {
        public Legislature { name = text(name, Legislature.class, "name"); }
    }
    public record Agency(String name) implements Recipient {
        public Agency { name = text(name, Agency.class, "name"); }
    }

    /** (b)(2) "the claims, defenses, and other legal contentions" */
    public enum LegalKind {
        @Of(in = "b2", is = "claims") CLAIM,
        @Of(in = "b2", is = "defenses") DEFENSE,
        @Of(in = "b2", is = "other legal contentions") OTHER
    }

    /** "or for establishing new law" / "extending, modifying, or reversing existing law" */
    public enum Aim {
        @Of(in = "b2", is = "extending") EXTENDING,
        @Of(in = "b2", is = "modifying") MODIFYING,
        @Of(in = "b2", is = "reversing") REVERSING,
        @Of(in = "b2", is = "establishing new law") ESTABLISHING_NEW_LAW
    }

    public sealed interface Warrant permits ExistingLaw, Argument {}

    @Of(in = "b2", is = "warranted by existing law")
    public record ExistingLaw(String authority) implements Warrant {
        public ExistingLaw { authority = text(authority, ExistingLaw.class, "authority"); }
    }

    @Of(in = "b2", is = "a nonfrivolous argument")
    @Of(in = "b2", is = "nonfrivolous", external = "whether an argument is nonfrivolous is the court's judgment")
    public record Argument(Aim aim, String argument) implements Warrant {
        public Argument {
            req(aim, Argument.class, "aim");
            argument = text(argument, Argument.class, "argument");
        }
    }

    @Of(in = "b2", is = "(2) the claims...new law;")
    public record Legal(LegalKind kind, String statement, Warrant warrant) {
        public Legal {
            req(kind, Legal.class, "kind");
            statement = text(statement, Legal.class, "statement");
            req(warrant, Legal.class, "warrant");
        }
    }

    /** (b)(3) "the factual contentions have evidentiary support or, if specifically so identified, will likely ..." */
    public sealed interface Support permits Evidenced, Anticipated {}

    @Of(in = "b3", is = "the factual contentions have evidentiary support")
    public record Evidenced(String evidence) implements Support {
        public Evidenced { evidence = text(evidence, Evidenced.class, "evidence"); }
    }

    @Of(in = "b3", is = "if specifically so identified")
    @Of(in = "b3", is = "a reasonable opportunity for further investigation or discovery", external = "reasonableness and likelihood are the court's judgment")
    public record Anticipated(String identification) implements Support {
        public Anticipated { identification = text(identification, Anticipated.class, "identification"); }
    }

    @Of(in = "b3", is = "(3) the factual contentions...discovery; and")
    public record Factual(String statement, Support support) {
        public Factual {
            statement = text(statement, Factual.class, "statement");
            req(support, Factual.class, "support");
        }
    }

    /** (b)(4) "the denials of factual contentions are warranted on the evidence or, if specifically so identified, ..." */
    public sealed interface Basis permits OnEvidence, Belief {}

    public enum Ground {
        @Of(in = "b4", is = "belief") BELIEF,
        @Of(in = "b4", is = "a lack of information") LACK_OF_INFORMATION
    }

    @Of(in = "b4", is = "are warranted on the evidence")
    public record OnEvidence(String evidence) implements Basis {
        public OnEvidence { evidence = text(evidence, OnEvidence.class, "evidence"); }
    }

    @Of(in = "b4", is = "if specifically so identified")
    public record Belief(Ground ground, String identification) implements Basis {
        public Belief {
            req(ground, Belief.class, "ground");
            identification = text(identification, Belief.class, "identification");
        }
    }

    @Of(in = "b4", is = "(4) the denials...information.")
    public record Denial(String denied, Basis basis) {
        public Denial {
            denied = text(denied, Denial.class, "denied");
            req(basis, Denial.class, "basis");
        }
    }

    /** The four representations. (1) is the form's fixed words; (2)-(4) are the lists of contentions: zero or more. */
    @Of(in = "b", is = "(b) Representations to the Court.", heading = true)
    @Of(in = "b1", is = "(1) it is not...litigation;")
    @Of(in = "b1", is = "any improper purpose, such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation", external = "whether a purpose is improper is the court's judgment")
    public record Representations(
            @Of(in = "b2", is = "the claims, defenses, and other legal contentions") List<Legal> legal,
            @Of(in = "b3", is = "the factual contentions") List<Factual> factual,
            @Of(in = "b4", is = "the denials of factual contentions") List<Denial> denials) {
        public Representations {
            legal = List.copyOf(legal);
            factual = List.copyOf(factual);
            denials = List.copyOf(denials);
        }
    }

    /**
     * The paper: generic in the receiving body R and in the state S of its signature (non-exclusive, like List&lt;T&gt;).
     * Paper&lt;R, Unsigned&gt; becomes Paper&lt;R, Signed&gt; only through sign(), which takes only an unsigned paper.
     */
    @Of(in = "a", is = "Every pleading...unrepresented.")
    @Of(in = "b", is = "By presenting...circumstances:")
    @Of(in = "b", is = "to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances", external = "whether the inquiry was reasonable is the court's judgment")
    public record Paper<R extends Recipient, S extends Signing>(Kind kind, S signing, Optional<Verification> verification,
                                                                R to, Representations representations) {
        public Paper {
            req(kind, Paper.class, "kind");
            req(signing, Paper.class, "signing");
            req(verification, Paper.class, "verification");
            req(to, Paper.class, "to");
            req(representations, Paper.class, "representations");
        }

        public static <R extends Recipient> Paper<R, Unsigned> draft(Kind kind, Optional<Verification> verification,
                                                                     R to, Representations representations) {
            return new Paper<>(kind, new Unsigned(), verification, to, representations);
        }

        /** The omission is corrected: only an unsigned paper can be signed, and only with at least one qualifying signer. */
        @Of(in = "a", is = "the omission is promptly corrected")
        @Of(in = "a", is = "promptly", external = "promptness is the court's judgment")
        public static <R extends Recipient> Paper<R, Signed> sign(Paper<R, Unsigned> draft, List<Signer> signers) {
            return new Paper<>(draft.kind(), new Signed(signers), draft.verification(), draft.to(), draft.representations());
        }
    }

    // ======================================================================================================
    // 4. REFUSAL. "must be signed", "must state": the form will not be constructed unless the obligation holds.
    // ======================================================================================================
    public enum Problem { EMPTY, BLANK, MISSING, UNKNOWN, INCONSISTENT }

    @Of(in = "a", is = "must be signed")
    @Of(in = "a", is = "must state")
    @SuppressWarnings("serial")
    public static final class Refusal extends IllegalArgumentException {
        private final Problem problem;
        private final String provision;

        Refusal(Problem problem, Class<?> owner, String component) {
            super(describe(problem, owner, component));
            this.problem = problem;
            this.provision = cite(owner, component).map(of -> of.in()[0]).orElse("");
        }

        Refusal(Problem problem, String message) {
            super(problem + " " + message);
            this.problem = problem;
            this.provision = "";
        }

        /** The same refusal, told where in the data it arose: the key of the record (or slot) whose construction refused. */
        private Refusal(Refusal r, String where) {
            super(r.getMessage() + " [data: " + where + "]");
            this.problem = r.problem;
            this.provision = r.provision;
        }

        Refusal at(String where) { return new Refusal(this, where.isEmpty() ? "the paper itself" : where); }

        public Problem problem() { return problem; }
        public String provision() { return provision; }

        private static Optional<Of> cite(Class<?> owner, String component) {
            if (component != null && owner.isRecord()) {
                for (RecordComponent rc : owner.getRecordComponents()) {
                    if (rc.getName().equals(component) && rc.getAnnotationsByType(Of.class).length > 0) {
                        return Optional.of(rc.getAnnotationsByType(Of.class)[0]);
                    }
                }
            }
            // a record with no phrase of its own is cited through the interface it implements (the four recipients)
            return Arrays.stream(owner.getAnnotationsByType(Of.class)).findFirst()
                .or(() -> Arrays.stream(owner.getInterfaces()).flatMap(i -> Arrays.stream(i.getAnnotationsByType(Of.class))).findFirst());
        }

        private static String describe(Problem problem, Class<?> owner, String component) {
            String where = owner.getSimpleName() + (component == null ? "" : "." + component);
            return problem + " " + where + cite(owner, component)
                .map(of -> " -> Rule 11(" + of.in()[0] + ") \"" + of.is() + "\"").orElse("");
        }
    }

    static void need(boolean ok, Problem problem, Class<?> owner, String component) {
        if (!ok) throw new Refusal(problem, owner, component);
    }

    static <T> T req(T value, Class<?> owner, String component) {
        need(value != null, Problem.MISSING, owner, component);
        return value;
    }

    static String text(String value, Class<?> owner, String component) {
        need(value != null, Problem.MISSING, owner, component);
        need(!value.isBlank(), Problem.BLANK, owner, component);
        return value.strip();
    }

    // ======================================================================================================
    // 5. THE SCHEMA, DERIVED BY REFLECTION: the types reachable from Paper, and the phrases they carry.
    // ======================================================================================================
    enum Role { UNIT, MARK, LABEL, EXTERNAL }

    record Raw(String key, Object owner, String kind, Of of) {}

    record Ph(String provision, String text, int start, int end, String key, Object owner, String kind,
              Role role, boolean heading, String external) {
        Ph withRole(Role r) { return new Ph(provision, text, start, end, key, owner, kind, r, heading, external); }
    }

    static final List<Class<?>> TYPES = closure(Paper.class, Refusal.class);
    static final List<Raw> RAW = raws();
    static final List<String> PROBLEMS = new ArrayList<>();
    static final List<Ph> PH = phrases(PROBLEMS);

    static List<Class<?>> closure(Class<?>... roots) {
        var seen = new LinkedHashSet<Class<?>>();
        Deque<Type> todo = new ArrayDeque<>(List.of(roots));
        while (!todo.isEmpty()) {
            Type t = todo.poll();
            if (t instanceof TypeVariable<?> v) {
                todo.addAll(List.of(v.getBounds()));
            } else if (t instanceof ParameterizedType p) {
                todo.add(p.getRawType());
                todo.addAll(List.of(p.getActualTypeArguments()));
            } else if (t instanceof Class<?> c && c.getEnclosingClass() == Rule11.class && seen.add(c)) {
                if (c.isRecord()) for (RecordComponent rc : c.getRecordComponents()) todo.add(rc.getGenericType());
                if (c.isSealed()) todo.addAll(List.of(c.getPermittedSubclasses()));
            }
        }
        return List.copyOf(seen);
    }

    static String kindOf(Class<?> c) {
        return c.isInterface() ? "interface" : c.isRecord() ? "record" : c.isEnum() ? "enum" : "class";
    }

    static String key(Class<?> c) { return c.getSimpleName(); }
    static String key(Class<?> c, String component) { return c.getSimpleName() + "#" + component; }
    static String key(Enum<?> e) { return e.getDeclaringClass().getSimpleName() + "." + e.name(); }

    static List<Raw> raws() {
        var out = new ArrayList<Raw>();
        for (Class<?> c : TYPES) {
            for (Of of : c.getAnnotationsByType(Of.class)) out.add(new Raw(key(c), c, kindOf(c), of));
            if (c.isEnum()) {
                for (Object constant : c.getEnumConstants()) {
                    Enum<?> e = (Enum<?>) constant;
                    try {
                        for (Of of : c.getField(e.name()).getAnnotationsByType(Of.class)) out.add(new Raw(key(e), e, "enum constant", of));
                    } catch (NoSuchFieldException ex) { throw new IllegalStateException(ex); }
                }
            }
            if (c.isRecord()) {
                for (RecordComponent rc : c.getRecordComponents()) {
                    for (Of of : rc.getAnnotationsByType(Of.class)) out.add(new Raw(key(c, rc.getName()), null, "record component", of));
                }
            }
            for (Method m : c.getDeclaredMethods()) {
                if (!Modifier.isStatic(m.getModifiers())) continue;
                for (Of of : m.getAnnotationsByType(Of.class)) out.add(new Raw(key(c, m.getName() + "()"), null, "method", of));
            }
        }
        return out;
    }

    static int[] resolve(String text, String is) {
        int dots = is.indexOf("...");
        if (dots < 0) {
            int s = text.indexOf(is);
            return s < 0 || text.indexOf(is, s + 1) >= 0 ? null : new int[] {s, s + is.length()};
        }
        String head = is.substring(0, dots), tail = is.substring(dots + 3);
        int s = text.indexOf(head);
        if (s < 0 || text.indexOf(head, s + 1) >= 0) return null;
        int e = text.indexOf(tail, s + head.length());
        return e < 0 ? null : new int[] {s, e + tail.length()};
    }

    static boolean isAlternative(Object owner) {
        return owner instanceof Class<?> c && Arrays.stream(c.getInterfaces()).anyMatch(Class::isSealed);
    }

    static List<Ph> phrases(List<String> problems) {
        var all = new ArrayList<Ph>();
        for (Provision pr : RULE) {
            var rs = new ArrayList<Ph>();
            for (Raw r : RAW) {
                for (String in : r.of().in()) {
                    if (!in.equals(pr.id())) continue;
                    int[] span = resolve(pr.text(), r.of().is());
                    if (span == null) {
                        problems.add("not found exactly once in (" + in + "): \"" + r.of().is() + "\" on " + r.key());
                        continue;
                    }
                    rs.add(new Ph(pr.id(), pr.text().substring(span[0], span[1]), span[0], span[1], r.key(), r.owner(),
                        r.kind(), Role.LABEL, r.of().heading(), r.of().external()));
                }
            }
            rs.sort(Comparator.comparingInt(Ph::start).thenComparing(Comparator.comparingInt(Ph::end).reversed()));
            Deque<Ph> open = new ArrayDeque<>();
            for (int i = 0; i < rs.size(); i++) {
                Ph x = rs.get(i);
                while (!open.isEmpty() && open.peek().end() <= x.start()) open.pop();
                if (!open.isEmpty() && x.end() > open.peek().end()) {
                    problems.add("partial overlap in (" + pr.id() + "): \"" + x.text() + "\" and \"" + open.peek().text() + "\"");
                }
                boolean top = open.isEmpty();
                open.push(x);
                Role role = !x.external().isEmpty() ? Role.EXTERNAL
                    : top ? Role.UNIT
                    : x.owner() instanceof Enum<?> || isAlternative(x.owner()) ? Role.MARK : Role.LABEL;
                if (top && role == Role.EXTERNAL) problems.add("external phrase outside a unit in (" + pr.id() + "): \"" + x.text() + "\"");
                rs.set(i, x.withRole(role));
            }
            var marks = rs.stream().filter(x -> x.role() == Role.MARK).toList();
            for (int i = 0; i < marks.size(); i++) {
                for (int j = i + 1; j < marks.size(); j++) {
                    if (marks.get(i).start() < marks.get(j).end() && marks.get(j).start() < marks.get(i).end()) {
                        problems.add("two marks overlap in (" + pr.id() + "): \"" + marks.get(i).text() + "\" and \"" + marks.get(j).text() + "\"");
                    }
                }
            }
            all.addAll(rs);
        }
        return List.copyOf(all);
    }

    static String firstPhrase(String key) {
        return PH.stream().filter(x -> x.key().equals(key) && x.role() != Role.EXTERNAL).map(Ph::text).findFirst().orElse("");
    }

    static List<Ph> units(String provision) {
        return PH.stream().filter(x -> x.provision().equals(provision) && x.role() == Role.UNIT)
            .sorted(Comparator.comparingInt(Ph::start)).toList();
    }

    static boolean tiles() {
        return RULE.stream().allMatch(pr -> units(pr.id()).stream().map(Ph::text).collect(Collectors.joining(" ")).equals(pr.text()));
    }

    /** Types that carry no phrase of the rule, and neither do their supertypes or (for a family) all alternatives. */
    static List<String> untyped() {
        var out = new ArrayList<String>();
        for (Class<?> c : TYPES) if (!carries(c)) out.add(c.getSimpleName());
        return out;
    }

    static boolean carries(Class<?> c) { return carries(c, new java.util.HashSet<>()); }

    private static boolean carries(Class<?> c, java.util.Set<Class<?>> seen) {
        if (!seen.add(c)) return false;
        String k = key(c);
        if (RAW.stream().anyMatch(r -> r.key().equals(k) || r.key().startsWith(k + "#") || r.key().startsWith(k + "."))) return true;
        if (Arrays.stream(c.getInterfaces()).anyMatch(i -> carries(i, new java.util.HashSet<>(seen)))) return true;
        return c.isSealed() && Arrays.stream(c.getPermittedSubclasses()).allMatch(x -> carries(x, new java.util.HashSet<>(seen)));
    }

    // ======================================================================================================
    // 6. THE OBJECT GRAPH, AND WHAT IS PRESENT IN IT.
    // ======================================================================================================
    static Object get(RecordComponent rc, Object record) {
        try { return rc.getAccessor().invoke(record); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    static List<Object> graph(Object root) {
        var out = new ArrayList<Object>();
        walk(root, out);
        return out;
    }

    private static void walk(Object v, List<Object> out) {
        if (v == null || v instanceof String) return;
        if (v instanceof List<?> l) { l.forEach(x -> walk(x, out)); return; }
        if (v instanceof Optional<?> o) { o.ifPresent(x -> walk(x, out)); return; }
        out.add(v);
        if (v.getClass().isRecord()) for (RecordComponent rc : v.getClass().getRecordComponents()) walk(get(rc, v), out);
    }

    static boolean present(Object owner, List<Object> graph) {
        return owner instanceof Class<?> c ? graph.stream().anyMatch(c::isInstance) : graph.contains(owner);
    }

    /**
     * Whether the rule has the presenter make this representation about "the" contentions of a kind: the owner of its unit
     * is the element type of a List component. The words of such a unit stand when the list is empty, since the rule's
     * sentence is (1), (2), (3) and (4) whatever the contentions are; only the items under a unit come and go.
     */
    static boolean listed(Object owner) {
        return owner instanceof Class<?> c && TYPES.stream().filter(Class::isRecord).flatMap(t -> Arrays.stream(t.getRecordComponents()))
            .anyMatch(rc -> rc.getGenericType() instanceof ParameterizedType p && p.getRawType() == List.class && p.getActualTypeArguments()[0] == c);
    }

    // ======================================================================================================
    // 7. THE VIEW: the rule's words through a lexicon (UnaryOperator<String>); the PRESENTATION: a Style.
    // ======================================================================================================
    record Style(String heading, String markOn, String markOff, String textOn, String textOff, String bullet) {
        String text(String v) { return textOn + v + textOff; }
    }

    static final Style MARKDOWN = new Style("### ", "**", "**", "_", "_", "- ");
    static final Style PLAIN = new Style("", "[", "]", "", "", "* ");
    static final Style BARE = new Style("", "", "", "", "", "");
    static final UnaryOperator<String> ENGLISH = UnaryOperator.identity();

    /** A paper rendered as the rule's own sentences: marks show the alternatives in use, slots show the author's text.
     *  With p == null this is the blank form: every unit, no marks, no slot values. */
    static String render(Paper<?, ?> p, UnaryOperator<String> lex, Style st) {
        List<Object> g = p == null ? List.of() : graph(p);
        var out = new ArrayList<String>();
        for (Provision pr : RULE) {
            for (Ph u : units(pr.id())) {
                if (p != null && !listed(u.owner()) && !present(u.owner(), g)) continue;
                String t = lex.apply(u.text());
                for (Ph m : PH) {
                    if (p == null || !m.provision().equals(pr.id()) || m.role() != Role.MARK
                        || m.start() < u.start() || m.end() > u.end() || !present(m.owner(), g)) continue;
                    String w = lex.apply(m.text());
                    int i = t.indexOf(w);
                    if (i < 0) throw new Refusal(Problem.INCONSISTENT, "lexicon: \"" + w + "\" is not in \"" + t + "\"");
                    t = t.substring(0, i) + st.markOn() + w + st.markOff() + t.substring(i + w.length());
                }
                for (Ph s : PH) {
                    if (p != null && s.owner() == Recipient.class && s.provision().equals(pr.id())
                        && s.start() >= u.start() && s.end() <= u.end()) {
                        t = t.replace(lex.apply(s.text()), st.text(p.to().name()));
                    }
                }
                out.add(u.heading() ? st.heading() + t : t);
                if (p != null) {
                    var items = items(u, p, lex, st);
                    if (!items.isEmpty()) out.add(String.join("\n", items));
                }
            }
        }
        return String.join("\n\n", out);
    }

    static String label(UnaryOperator<String> lex, String key) {
        String phrase = firstPhrase(key);
        if (phrase.isEmpty()) throw new IllegalStateException("no phrase of the rule for " + key);
        return lex.apply(phrase);
    }

    /** What the author supplied, under the unit that asks for it. Every word is the rule's (through lex) or the author's. */
    static List<String> items(Ph unit, Paper<?, ?> p, UnaryOperator<String> lex, Style st) {
        var out = new ArrayList<String>();
        Class<?> owner = (Class<?>) unit.owner();
        String dash = " — ";
        if (owner == Contact.class) {
            for (Signer s : ((Signed) p.signing()).signers()) {
                out.add(st.bullet() + label(lex, key(s.capacity())) + ": " + st.text(s.name()));
                for (RecordComponent rc : Contact.class.getRecordComponents()) {
                    out.add("  " + st.bullet() + label(lex, key(Contact.class, rc.getName())) + ": " + st.text((String) get(rc, s.contact())));
                }
            }
        } else if (owner == Verification.class) {
            Verification v = p.verification().orElseThrow();
            out.add(st.bullet() + label(lex, key(Verification.class, "requiredBy")) + ": " + st.text(v.requiredBy()));
        } else if (owner == Legal.class) {
            for (Legal l : p.representations().legal()) {
                String warrant = switch (l.warrant()) {
                    case ExistingLaw e -> label(lex, key(ExistingLaw.class)) + ": " + st.text(e.authority());
                    case Argument a -> label(lex, key(Argument.class)) + " (" + label(lex, key(a.aim())) + "): " + st.text(a.argument());
                };
                out.add(st.bullet() + label(lex, key(l.kind())) + ": " + st.text(l.statement()) + dash + warrant);
            }
        } else if (owner == Factual.class) {
            for (Factual f : p.representations().factual()) {
                String support = switch (f.support()) {
                    case Evidenced e -> label(lex, key(Evidenced.class)) + ": " + st.text(e.evidence());
                    case Anticipated a -> label(lex, key(Anticipated.class)) + ": " + st.text(a.identification());
                };
                out.add(st.bullet() + st.text(f.statement()) + dash + support);
            }
        } else if (owner == Denial.class) {
            for (Denial d : p.representations().denials()) {
                String basis = switch (d.basis()) {
                    case OnEvidence e -> label(lex, key(OnEvidence.class)) + ": " + st.text(e.evidence());
                    case Belief b -> label(lex, key(Belief.class)) + " (" + label(lex, key(b.ground())) + "): " + st.text(b.identification());
                };
                out.add(st.bullet() + st.text(d.denied()) + dash + basis);
            }
        }
        return out;
    }

    // ======================================================================================================
    // 8. THE FORM: the same types, read as slots. Keys are the keys of the data an author or an LLM supplies.
    // ======================================================================================================
    /** One slot of the form: a key, what may stand there, the rule's words for it, and when it applies. */
    record Slot(String path, String value, String label, String cond) {
        String line() { return String.format("%-58s # %s%s", path + " = " + value, label, cond.isEmpty() ? "" : "   [" + cond + "]"); }
    }

    static List<Slot> slots() {
        var out = new ArrayList<Slot>();
        slot(Paper.class, "", "", "", out);
        return out;
    }

    static String mark(String key) {
        return PH.stream().filter(x -> x.key().equals(key) && x.role() == Role.MARK).map(Ph::text).findFirst().orElse("");
    }

    static String join(String a, String b) { return a.isEmpty() ? b : b.isEmpty() ? a : a + "; " + b; }

    static void slot(Type t, String path, String label, String cond, List<Slot> out) {
        if (t instanceof TypeVariable<?> v) { slot(v.getBounds()[0], path, label, cond, out); return; }
        if (t instanceof ParameterizedType p) {
            boolean list = p.getRawType() == List.class;
            slot(p.getActualTypeArguments()[0], list ? path + "[i]" : path, label, list ? cond : join(cond, "optional " + path), out);
            return;
        }
        Class<?> c = (Class<?>) t;
        if (c == String.class) {
            out.add(new Slot(path, "<text>", label, cond));
        } else if (c.isEnum()) {
            String words = Arrays.stream(c.getEnumConstants()).map(e -> mark(key((Enum<?>) e))).filter(w -> !w.isEmpty()).collect(Collectors.joining(" | "));
            out.add(new Slot(path, Arrays.stream(c.getEnumConstants()).map(e -> ((Enum<?>) e).name()).collect(Collectors.joining(" | ")),
                words.isEmpty() ? label : words, cond));
        } else if (c.isSealed()) {
            var alternatives = List.of(c.getPermittedSubclasses());
            if (label.isEmpty()) label = firstPhrase(key(c));
            String words = alternatives.stream().map(a -> mark(key(a))).filter(w -> !w.isEmpty()).collect(Collectors.joining(" | "));
            out.add(new Slot(path + ".type", alternatives.stream().map(Class::getSimpleName).collect(Collectors.joining(" | ")),
                words.isEmpty() ? label : words, cond));
            var each = new ArrayList<List<Slot>>();
            for (Class<?> a : alternatives) {
                var sub = new ArrayList<Slot>();
                slot(a, path, mark(key(a)).isEmpty() ? label : mark(key(a)), "", sub);
                each.add(sub);
            }
            if (each.stream().allMatch(sub -> sub.equals(each.get(0)))) {            // alternatives of one shape: one set of slots
                each.get(0).forEach(sl -> out.add(new Slot(sl.path(), sl.value(), sl.label(), join(cond, sl.cond()))));
            } else {
                for (int i = 0; i < alternatives.size(); i++) {
                    String when = "when " + path + ".type = " + alternatives.get(i).getSimpleName();
                    each.get(i).forEach(sl -> out.add(new Slot(sl.path(), sl.value(), sl.label(), join(cond, join(when, sl.cond())))));
                }
            }
        } else if (c.isRecord()) {
            for (RecordComponent rc : c.getRecordComponents()) {
                String own = firstPhrase(key(c, rc.getName()));
                slot(rc.getGenericType(), path.isEmpty() ? rc.getName() : path + "." + rc.getName(), own.isEmpty() ? label : own, cond, out);
            }
        }
    }

    // ---- the same slots as a relational schema: one table per list, one column per slot --------------------
    static String table(String path) {
        int i = path.lastIndexOf("[i]");
        return i < 0 ? "paper" : "paper_" + path.substring(0, i).replace('.', '_');
    }

    static String column(String path) {
        int i = path.lastIndexOf("[i].");
        return (i < 0 ? path : path.substring(i + 4)).replace('.', '_');
    }

    /** Enums and alternatives become CHECKs, unconditional slots NOT NULL, alternatives and options all-or-none. */
    static String ddl(List<Slot> slots) {
        var tables = slots.stream().collect(Collectors.groupingBy(sl -> table(sl.path()), java.util.LinkedHashMap::new, Collectors.toList()));
        var sql = new StringBuilder();
        tables.forEach((name, cols) -> {
            sql.append("CREATE TABLE ").append(name).append(" (\n  ").append(name.equals("paper") ? "id INTEGER PRIMARY KEY"
                : "paper_id INTEGER NOT NULL REFERENCES paper(id),\n  idx INTEGER NOT NULL");
            var groups = new java.util.LinkedHashMap<String, List<String>>();
            for (Slot sl : cols) {
                String c = column(sl.path());
                boolean local = sl.cond().startsWith("optional ") || sl.cond().startsWith("when ")
                    && table(sl.cond().substring(5, sl.cond().indexOf(" = "))).equals(name);
                String check = sl.value().equals("<text>") ? "length(trim(" + c + ")) > 0"
                    : c + " IN (" + Arrays.stream(sl.value().split(" \\| ")).map(v -> "'" + v + "'").collect(Collectors.joining(", ")) + ")";
                sql.append(",\n  ").append(c).append(" TEXT").append(local ? "" : " NOT NULL").append(" CHECK (").append(check).append(")");
                if (local) groups.computeIfAbsent(sl.cond(), k -> new ArrayList<>()).add(c);
            }
            if (!name.equals("paper")) sql.append(",\n  PRIMARY KEY (paper_id, idx)");
            groups.forEach((cond, cs) -> {
                String all = cs.stream().map(c -> c + " IS NOT NULL").collect(Collectors.joining(" AND "));
                String none = cs.stream().map(c -> c + " IS NULL").collect(Collectors.joining(" AND "));
                if (cond.startsWith("when ")) {
                    String disc = column(cond.substring(5, cond.indexOf(" = "))), alt = cond.substring(cond.indexOf(" = ") + 3);
                    sql.append(",\n  CHECK ((").append(disc).append(" = '").append(alt).append("') = (").append(all).append("))");
                } else {
                    sql.append(",\n  CHECK ((").append(all).append(") OR (").append(none).append("))");
                }
            });
            sql.append("\n);\n");
            cols.stream().filter(sl -> sl.label().contains("at least one")).findFirst().ifPresent(sl ->
                sql.append("-- \"").append(sl.label()).append("\": a signed paper has one or more rows here; the Signed constructor refuses fewer\n"));
        });
        return sql.toString();
    }

    // ======================================================================================================
    // 9. INGESTION: slot data (java.util.Properties) -> a Paper, through the constructors, or a Refusal.
    // ======================================================================================================
    static Properties data(String text) {
        try {
            var p = new Properties();
            p.load(new StringReader(text));
            return p;
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    static Properties overlay(Properties base, Properties more) {
        var p = new Properties();
        p.putAll(base);
        p.putAll(more);
        return p;
    }

    static Paper<?, ?> ingest(Properties d) { return (Paper<?, ?>) build(Paper.class, "", d, Paper.class, null); }

    static boolean has(Properties d, String path) {
        return d.stringPropertyNames().stream().anyMatch(k -> k.equals(path) || k.startsWith(path + ".") || k.startsWith(path + "["));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object build(Type t, String path, Properties d, Class<?> owner, String component) {
        if (t instanceof TypeVariable<?> v) return build(v.getBounds()[0], path, d, owner, component);
        if (t instanceof ParameterizedType p) {
            Type arg = p.getActualTypeArguments()[0];
            if (p.getRawType() == List.class) {
                var items = new ArrayList<Object>();
                for (int i = 0; has(d, path + "[" + i + "]"); i++) items.add(build(arg, path + "[" + i + "]", d, owner, component));
                return items;
            }
            return has(d, path) ? Optional.of(build(arg, path, d, owner, component)) : Optional.empty();
        }
        Class<?> c = (Class<?>) t;
        if (c == String.class) return d.getProperty(path);
        if (c.isEnum()) {
            String v = d.getProperty(path);
            if (v == null) return null;
            try { return Enum.valueOf((Class) c, v.strip()); }
            catch (IllegalArgumentException e) { throw new Refusal(Problem.UNKNOWN, owner, component).at(path); }
        }
        if (c.isSealed()) {
            String name = d.getProperty(path + ".type");
            for (Class<?> alt : c.getPermittedSubclasses()) if (alt.getSimpleName().equals(name)) return build(alt, path, d, owner, component);
            throw new Refusal(name == null ? Problem.MISSING : Problem.UNKNOWN, owner, component).at(path + ".type");
        }
        RecordComponent[] rcs = c.getRecordComponents();
        Object[] args = new Object[rcs.length];
        Class<?>[] types = new Class<?>[rcs.length];
        for (int i = 0; i < rcs.length; i++) {
            types[i] = rcs[i].getType();
            args[i] = build(rcs[i].getGenericType(), path.isEmpty() ? rcs[i].getName() : path + "." + rcs[i].getName(), d, c, rcs[i].getName());
        }
        try { return c.getDeclaredConstructor(types).newInstance(args); }
        catch (InvocationTargetException e) {
            throw e.getCause() instanceof Refusal r ? r.at(path) : (RuntimeException) e.getCause();
        }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    // ======================================================================================================
    // 10. VIEWS FOR THE GALLERY: a pseudo-locale (every ASCII letter replaced), a glossary regime (data), a bad lexicon.
    // ======================================================================================================
    static final String LETTERS = "abcdefghijklmnopqrstuvwxyz";
    static final String PSEUDO = "áƀçđéƒğħíĵķłɱñóþɋŕšťúṿŵẋýž";

    static String pseudo(String s) {
        var b = new StringBuilder();
        for (char c : s.toCharArray()) {
            int i = c < 128 ? LETTERS.indexOf(Character.toLowerCase(c)) : -1;
            b.append(i < 0 ? c : Character.isUpperCase(c) ? Character.toUpperCase(PSEUDO.charAt(i)) : PSEUDO.charAt(i));
        }
        return b.toString();
    }

    static UnaryOperator<String> glossary(Properties words) {
        var keys = words.stringPropertyNames().stream().sorted(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder())).toList();
        return s -> { for (String k : keys) s = s.replace(k, words.getProperty(k)); return s; };
    }

    // ======================================================================================================
    // 11. THE GALLERY: new papers, as data. Nothing below is a rendering of an existing essay.
    // ======================================================================================================
    static final String MOTION = """
        # a written motion to a court, signed by an attorney, accompanied by an affidavit
        kind = WRITTEN_MOTION
        signing.type = Signed
        signing.signers[0].capacity = ATTORNEY
        signing.signers[0].name = Alex Rivera
        signing.signers[0].contact.address = 100 Example Plaza, Suite 4, Example City
        signing.signers[0].contact.email = arivera@example.org
        signing.signers[0].contact.telephone = 555-0100
        verification.means = AFFIDAVIT
        verification.requiredBy = Example Local Rule 7 (motions concerning security deposits)
        to.type = Court
        to.name = the Superior Court of Example County
        representations.legal[0].kind = CLAIM
        representations.legal[0].statement = The tenant is entitled to the return of the security deposit within the statutory period.
        representations.legal[0].warrant.type = ExistingLaw
        representations.legal[0].warrant.authority = Example Civil Code section 1950.5
        representations.factual[0].statement = The landlord received the keys on 1 March.
        representations.factual[0].support.type = Evidenced
        representations.factual[0].support.evidence = Exhibit A, the signed key-return receipt
        representations.factual[1].statement = The deposit was not returned by 31 March.
        representations.factual[1].support.type = Anticipated
        representations.factual[1].support.identification = The landlord's bank records, to be sought in discovery
        representations.denials[0].denied = The landlord's assertion that the keys were never returned.
        representations.denials[0].basis.type = OnEvidence
        representations.denials[0].basis.evidence = Exhibit A
        """;

    static final String PETITION = """
        # a petition to a governor, by a party without a lawyer: still unsigned
        kind = OTHER_PAPER
        signing.type = Unsigned
        to.type = Executive
        to.name = the Governor of the State of Example
        representations.legal[0].kind = OTHER
        representations.legal[0].statement = Every emergency spending order should be posted publicly within five days of its signing.
        representations.legal[0].warrant.type = Argument
        representations.legal[0].warrant.aim = ESTABLISHING_NEW_LAW
        representations.legal[0].warrant.argument = No statute requires posting, and the emergency powers act leaves the form of publication to executive order, so an executive order can create the rule.
        representations.factual[0].statement = Eleven of the last fourteen emergency spending orders were published more than thirty days after signing.
        representations.factual[0].support.type = Evidenced
        representations.factual[0].support.evidence = The Register of Executive Orders, entries 2024-07 through 2024-20
        representations.factual[1].statement = Late publication has kept counties from budgeting for the transfers.
        representations.factual[1].support.type = Anticipated
        representations.factual[1].support.identification = Budget-office correspondence, to be collected from the counties
        """;

    static final String SIGNERS = """
        signing.type = Signed
        signing.signers[0].capacity = UNREPRESENTED_PARTY
        signing.signers[0].name = Robin Doe
        signing.signers[0].contact.address = 7 Example Lane, Example City
        signing.signers[0].contact.email = rdoe@example.org
        signing.signers[0].contact.telephone = 555-0111
        """;

    static final String COMMENT = """
        # a scholarly comment to an agency, signed by an attorney: two kinds of warrant, a denial for want of information
        kind = OTHER_PAPER
        signing.type = Signed
        signing.signers[0].capacity = ATTORNEY
        signing.signers[0].name = Sam Okafor
        signing.signers[0].contact.address = 12 Example Row, Example City
        signing.signers[0].contact.email = sokafor@example.org
        signing.signers[0].contact.telephone = 555-0122
        to.type = Agency
        to.name = the Example State Water Board
        representations.legal[0].kind = OTHER
        representations.legal[0].statement = The proposed rule on diversions should be read to cover groundwater recharge basins.
        representations.legal[0].warrant.type = Argument
        representations.legal[0].warrant.aim = EXTENDING
        representations.legal[0].warrant.argument = The rule's definition of diversion turns on the capture of water, which a recharge basin also performs.
        representations.legal[1].kind = OTHER
        representations.legal[1].statement = The Board may not exempt a diversion by guidance alone.
        representations.legal[1].warrant.type = ExistingLaw
        representations.legal[1].warrant.authority = Example Water Code section 1200
        representations.factual[0].statement = Recharge basins in the Example Valley captured 14,000 acre-feet in 2023.
        representations.factual[0].support.type = Evidenced
        representations.factual[0].support.evidence = County Water Agency annual report, table 4
        representations.denials[0].denied = The Board's finding that recharge basins lose no water to evaporation.
        representations.denials[0].basis.type = Belief
        representations.denials[0].basis.ground = LACK_OF_INFORMATION
        representations.denials[0].basis.identification = The technical memorandum behind the finding is not in the public docket.
        """;

    static final String GOVERNOR_WORDS = """
        court = Governor
        Court = Governor
        """;

    record Failure(String what, Problem expected, String provision, Properties data) {}

    static List<Failure> failures() {
        Properties ok = overlay(data(PETITION), data(SIGNERS));
        return List.of(
            new Failure("signed with no signer", Problem.EMPTY, "a", without(overlay(ok, data("signing.type = Signed")), "signing.signers")),
            new Failure("a recipient that is not named", Problem.MISSING, "b", without(ok, "to.name")),
            new Failure("a signer with no e-mail address", Problem.MISSING, "a", without(ok, "signing.signers[0].contact.email")),
            new Failure("a kind the rule does not list", Problem.UNKNOWN, "a", overlay(ok, data("kind = MEMORANDUM"))),
            new Failure("a verification that names no rule or statute", Problem.MISSING, "a", overlay(ok, data("verification.means = VERIFIED"))),
            new Failure("a warrant that is neither law nor argument", Problem.UNKNOWN, "b2", overlay(ok, data("representations.legal[0].warrant.type = Hunch"))),
            new Failure("a factual contention with a blank statement", Problem.BLANK, "b3", overlay(ok, data("representations.factual[0].statement = "))));
    }

    static Properties without(Properties d, String prefix) {
        var p = new Properties();
        for (String k : d.stringPropertyNames()) if (!k.startsWith(prefix)) p.setProperty(k, d.getProperty(k));
        return p;
    }

    /** Compiles one statement against this very file (as classes on disk, or as the source the launcher is running). */
    static Optional<Boolean> compiles(String statement) throws Exception {
        var where = Rule11.class.getProtectionDomain().getCodeSource();
        if (where == null || !where.getLocation().getProtocol().equals("file")) return Optional.empty();
        var probe = new SimpleJavaFileObject(URI.create("string:///Probe.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return "class Probe { void f(Rule11.Paper<Rule11.Court, Rule11.Signed> signed, Rule11.Paper<Rule11.Court, Rule11.Unsigned> unsigned) { " + statement + " } }";
            }
        };
        Path location = Path.of(where.getLocation().toURI());
        var compiler = ToolProvider.getSystemJavaCompiler();
        var files = compiler.getStandardFileManager(null, null, null);
        var sources = new ArrayList<JavaFileObject>(List.of(probe));
        var options = new ArrayList<>(List.of("-proc:none", "-d", Files.createTempDirectory("probe").toString()));
        if (Files.isRegularFile(location)) files.getJavaFileObjects(location).forEach(sources::add);
        else options.addAll(List.of("-cp", location.toString()));
        return Optional.of(compiler.getTask(null, files, new DiagnosticCollector<JavaFileObject>(), options, null, sources).call());
    }

    /**
     * What javac reports about deprecated elements when it compiles this very source against the oldest release the form
     * supports (21) and against the running one: deprecated elements, elements planned for removal, preview features, and
     * the language's own retired constructs. Empty when the form runs from classes: there is no source to compile.
     */
    static Optional<List<String>> deprecations() throws Exception {
        var where = Rule11.class.getProtectionDomain().getCodeSource();
        if (where == null || !where.getLocation().getProtocol().equals("file")) return Optional.empty();
        Path location = Path.of(where.getLocation().toURI());
        if (!location.toString().endsWith(".java")) return Optional.empty();
        var compiler = ToolProvider.getSystemJavaCompiler();
        var found = new ArrayList<String>();
        for (int release : new java.util.TreeSet<>(List.of(21, Runtime.version().feature()))) {
            var files = compiler.getStandardFileManager(null, null, null);
            var diagnostics = new DiagnosticCollector<JavaFileObject>();
            Path classes = Files.createTempDirectory("lint");
            try {
                compiler.getTask(null, files, diagnostics, List.of("-proc:none", "-d", classes.toString(),
                    "--release", Integer.toString(release), "-Xlint:deprecation,removal,dep-ann,strictfp,synchronization,preview"),
                    null, files.getJavaFileObjects(location)).call();
            } finally {
                try (var tree = Files.walk(classes)) { tree.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
            }
            for (var d : diagnostics.getDiagnostics()) {
                if (d.getKind() != Diagnostic.Kind.NOTE) found.add("release " + release + ", line " + d.getLineNumber() + ": " + d.getMessage(null));
            }
        }
        return Optional.of(found);
    }

    // ======================================================================================================
    // 12. MAIN: the mapping, the blank form, the essays, the refusals, the checks.
    // ======================================================================================================
    static int failed = 0;

    static void check(PrintStream o, String name, boolean ok) {
        o.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) failed++;
    }

    static void essay(PrintStream o, String title, String shows, String raw, Paper<?, ?> p, UnaryOperator<String> lex, Style st) {
        o.println("\n==================== " + title + "\nshows: " + shows);
        if (raw != null) o.println("data:\n" + raw.lines().map(s -> "    " + s).collect(Collectors.joining("\n")));
        o.println("\n" + render(p, lex, st));
    }

    public static void main(String[] args) throws Exception {
        PrintStream o = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);

        o.println("==================== THE MAPPING IS CHECKED AGAINST THE RULE FIRST; a mapping that fails stops the run");
        check(o, "the rule: the embedded text is the text of " + SOURCE + " (SHA-256 " + DIGEST.substring(0, 12) + "...)", digest().equals(DIGEST));
        check(o, "the rule: every phrase is found exactly once in its provision; no partial overlaps; no two marks overlap", PROBLEMS.isEmpty());
        PROBLEMS.forEach(s -> o.println("      " + s));
        check(o, "the rule: the units tile every provision exactly (nothing of the rule is left over, nothing is added)", tiles());
        check(o, "the types: every type reachable from Paper carries, or inherits, a phrase of the rule" + (untyped().isEmpty() ? "" : " " + untyped()), untyped().isEmpty());
        check(o, "the types: every external act is declared with a reason", PH.stream().filter(x -> x.role() == Role.EXTERNAL).allMatch(x -> !x.external().isBlank()));
        if (failed > 0) System.exit(1);

        o.println("\n==================== THE MAPPING: phrase of Rule 11 -> Java element (derived from the @Of on the types)");
        o.println("legend: UNIT tiles the provision; MARK is an alternative the rule lists; LABEL is a nested phrase; EXTERNAL is the court's act (not modelled)");
        for (Ph x : PH) {
            o.printf("%-5s %-8s %-16s %-28s \"%s\"%s%n", "(" + x.provision() + ")", x.role(), x.kind(), x.key(), x.text(),
                x.external().isEmpty() ? "" : "   -- " + x.external());
        }
        var byKind = TYPES.stream().collect(Collectors.groupingBy(Rule11::kindOf, java.util.TreeMap::new, Collectors.counting()));
        o.println("types reachable from Paper (plus Refusal): " + byKind + "; objects are the instances built from them");

        o.println("\n==================== THE BLANK FORM: the rule's units, then the slots (the keys an author or an LLM fills)");
        o.println(render(null, ENGLISH, MARKDOWN) + "\n");
        var slots = slots();
        slots.forEach(sl -> o.println(sl.line()));

        o.println("\n==================== THE SAME SLOTS AS A RELATIONAL SCHEMA (derived; SQL standard types and CHECKs)");
        o.println(ddl(slots));
        o.println("(the schema enforces enums, required slots and all-or-none alternatives; the facts across tables, such as at least one signer, are enforced by the constructors that write)");

        Paper<?, ?> motion = ingest(data(MOTION));
        essay(o, "ESSAY 1: motion to a court", "signed state, attorney capacity, verification, all four representations, both warrants, both supports, a denial", MOTION, motion, ENGLISH, MARKDOWN);

        Paper<?, ?> petition = ingest(data(PETITION));
        UnaryOperator<String> governor = glossary(data(GOVERNOR_WORDS));
        essay(o, "ESSAY 2: petition to a governor, unsigned, in the governor's vocabulary", "unsigned state (the strike sentence appears; no signer block), another recipient, an argument warrant, one lexicon swap", PETITION + "\n" + GOVERNOR_WORDS, petition, governor, MARKDOWN);

        o.println("\nthe object behind essay 2: " + petition);

        Paper<?, ?> signedPetition = ingest(overlay(data(PETITION), data(SIGNERS)));
        essay(o, "ESSAY 3: the same petition after the omission is corrected", "the state change: signer block appears, the strike sentence goes", SIGNERS, signedPetition, governor, MARKDOWN);

        Paper<?, ?> comment = ingest(data(COMMENT));
        essay(o, "ESSAY 4: scholarly comment to an agency", "two warrants, an extending argument, a denial for lack of information, plain-text presentation", COMMENT, comment, ENGLISH, PLAIN);

        var leakStyle = new Style("", "«", "»", "⟦", "⟧", "* ");
        String pseudoText = render(motion, Rule11::pseudo, leakStyle);
        essay(o, "ESSAY 5: ESSAY 1 in a pseudo-locale", "the words come from the lexicon: every ASCII letter that remains is the author's", null, motion, Rule11::pseudo, leakStyle);

        o.println("\n==================== REFUSALS: what a form that is not structured as the rule says does");
        var refused = new ArrayList<Boolean>();
        for (Failure f : failures()) {
            try {
                ingest(f.data());
                o.println("not refused: " + f.what());
                refused.add(false);
            } catch (Refusal r) {
                o.println(f.what() + ":\n    " + r.getMessage());
                refused.add(r.problem() == f.expected() && r.provision().equals(f.provision()));
            }
        }
        boolean badLexicon;
        try {
            render(motion, s -> s.length() > 40 ? s.replace("written motion", "motion") : s, MARKDOWN);
            badLexicon = false;
        } catch (Refusal r) {
            o.println("a lexicon that changes a unit but not the alternative it contains:\n    " + r.getMessage());
            badLexicon = r.problem() == Problem.INCONSISTENT;
        }

        o.println("\n==================== CHECKS");
        String strike = RULE.get(0).text().substring(units("a").get(4).start(), units("a").get(4).end());
        check(o, "state: the unsigned petition shows the strike sentence and no signer block", render(petition, ENGLISH, BARE).contains(strike) && !render(petition, ENGLISH, BARE).contains("e-mail address"));
        check(o, "state: the signed petition shows the signer and the three contact details, and not the strike sentence",
            !render(signedPetition, ENGLISH, BARE).contains(strike) && render(signedPetition, ENGLISH, MARKDOWN).contains("e-mail address: _rdoe@example.org_"));
        Paper<Executive, Signed> typed = Paper.sign(
            Paper.draft(petition.kind(), petition.verification(), (Executive) petition.to(), petition.representations()),
            ((Signed) signedPetition.signing()).signers());
        check(o, "typestate: sign(draft, signers) is exactly the paper built from the signed data", typed.equals(signedPetition));
        var sign = "Rule11.Paper.sign(%s, java.util.List.of());";
        var ok = compiles(sign.formatted("unsigned")); var bad = compiles(sign.formatted("signed"));
        check(o, "typestate: the compiler accepts sign(unsigned paper, ...) and rejects sign(signed paper, ...)", ok.isPresent() && ok.get() && !bad.get());
        check(o, "regime: the governor's vocabulary changes words, not structure (same paragraphs as the same paper in English)",
            render(petition, governor, MARKDOWN).split("\n\n").length == render(petition, ENGLISH, MARKDOWN).split("\n\n").length
                && render(petition, governor, MARKDOWN).contains("The Governor must strike"));
        String leaked = pseudoText.replaceAll("⟦[^⟧]*⟧", "");
        check(o, "no hard-coding: in the pseudo-locale no ASCII letter remains outside the author's text", leaked.chars().noneMatch(c -> c < 128 && Character.isLetter(c)));
        check(o, "refusals: each malformed paper is refused, with the problem and the provision the rule gives", refused.stream().allMatch(b -> b));
        check(o, "refusals: a lexicon that does not carry its alternatives is refused", badLexicon);
        UnaryOperator<String> rule = id -> RULE.stream().filter(pr -> pr.id().equals(id)).findFirst().orElseThrow().text();
        String noDenials = render(ingest(without(data(MOTION), "representations.denials")), ENGLISH, BARE);
        check(o, "lists: a paper with no denials still states (4), after (3), and the rule's sentence is not left open at \"; and\"",
            noDenials.contains(rule.apply("b4")) && noDenials.indexOf(rule.apply("b3")) < noDenials.indexOf(rule.apply("b4")) && !noDenials.stripTrailing().endsWith("; and"));
        String where;
        try { ingest(overlay(data(MOTION), data("representations.factual[0].support.evidence = "))); where = ""; }
        catch (Refusal r) { where = r.getMessage(); }
        check(o, "refusals: a refusal from the data says where in the data it arose", where.contains("[data: representations.factual[0].support]"));
        var keys = new java.util.TreeSet<String>();
        for (String d : List.of(MOTION, PETITION, SIGNERS, COMMENT)) data(d).stringPropertyNames().forEach(k -> keys.add(k.replaceAll("\\[\\d+\\]", "[i]")));
        var known = slots.stream().map(Slot::path).collect(Collectors.toSet());
        keys.removeAll(known);
        check(o, "forms: every key of every paper above is a slot of the blank form" + (keys.isEmpty() ? "" : " " + keys), keys.isEmpty());
        var lint = deprecations();
        if (lint.isPresent()) {
            check(o, "no deprecated element: javac reports none (deprecated, planned for removal, preview) against release 21 and the running release", lint.get().isEmpty());
            lint.get().forEach(s -> o.println("      " + s));
        } else {
            o.println("SKIP  no deprecated element: needs the source (java Rule11.java), or compile with the -Xlint options in the header and -Werror");
        }

        o.println(failed == 0 ? "\nall checks passed" : "\n" + failed + " check(s) FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }
}
