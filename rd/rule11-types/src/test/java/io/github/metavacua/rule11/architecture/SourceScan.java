package io.github.metavacua.rule11.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.DefaultCaseLabelTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.ThrowTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

/**
 * What javac's own parser finds in Java sources: the {@code default} labels of switches, the {@code null} literals, and the defensive copies of a collection that a
 * statement before them did not name a null check for. A comment, a string, a text block or a character literal that says "default ->" or "null" is not a label and not
 * a literal to the parser, so nothing here reads text. The sources are only
 * parsed ({@code JavacTask.parse()}), never attributed, so a scan needs no class path.
 */
final class SourceScan {

  /** A label {@code default} of a switch (in {@code default ->}, {@code default:} and {@code case null, default}), and whether its branch is {@code throw new IllegalArgumentException(...)}. */
  record Default(Path file, long line, boolean throwsIllegalArgumentException) { }

  /** A {@code null} literal. */
  record Null(Path file, long line) { }

  /**
   * A defensive copy of a collection that is given, {@code x = List.copyOf(x)} (or {@code Set}, {@code Map}), with no statement before it in its block that says
   * {@code Objects.requireNonNull(x, "x")}: a null reaches the JDK's own check and says "Cannot invoke ... because coll is null", which names no component.
   */
  record UnnamedCopy(Path file, long line, String variable) { }

  /** What the scan found, in the order of the files and of the text. */
  record Result(List<Default> defaults, List<Null> nulls, List<UnnamedCopy> unnamedCopies) { }

  private SourceScan() { }

  /** Every {@code .java} file under the directory, in the order of their paths; none if the directory does not exist. */
  static List<Path> javaFilesUnder(Path directory) {
    if (!Files.isDirectory(directory)) return List.of();
    try (Stream<Path> files = Files.walk(directory)) {
      return files.filter(f -> f.toString().endsWith(".java")).sorted().toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Parses the files with javac and reports the {@code default} labels and the {@code null} literals in them. A file that does not parse is an error. */
  static Result of(List<Path> files) {
    JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    List<Default> defaults = new ArrayList<>();
    List<Null> nulls = new ArrayList<>();
    List<UnnamedCopy> unnamedCopies = new ArrayList<>();
    try (StandardJavaFileManager manager = javac.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
      JavacTask task = (JavacTask) javac.getTask(null, manager, diagnostics, List.of("-proc:none"), null, manager.getJavaFileObjectsFromPaths(files));
      SourcePositions positions = Trees.instance(task).getSourcePositions();
      for (CompilationUnitTree unit : task.parse()) {
        Path file = Path.of(unit.getSourceFile().toUri());
        new TreeScanner<Void, Void>() {
          @Override public Void visitCase(CaseTree tree, Void unused) {
            for (Tree label : tree.getLabels()) {
              if (label instanceof DefaultCaseLabelTree) defaults.add(new Default(file, line(unit, positions, label), throwsIllegalArgument(tree)));
            }
            return super.visitCase(tree, unused);
          }

          @Override public Void visitLiteral(LiteralTree tree, Void unused) {
            if (tree.getKind() == Tree.Kind.NULL_LITERAL) nulls.add(new Null(file, line(unit, positions, tree)));
            return super.visitLiteral(tree, unused);
          }

          @Override public Void visitBlock(BlockTree block, Void unused) {
            Set<String> named = new HashSet<>();
            for (StatementTree statement : block.getStatements()) {
              if (!(statement instanceof ExpressionStatementTree expressionStatement)) continue;
              ExpressionTree expression = expressionStatement.getExpression();
              if (expression instanceof MethodInvocationTree call && namedNullCheckOf(call) != null) {
                named.add(namedNullCheckOf(call));
              } else if (expression instanceof AssignmentTree assignment && assignment.getVariable() instanceof IdentifierTree variable
                  && assignment.getExpression() instanceof MethodInvocationTree copy && isCopyOf(copy, variable.getName().toString()) && !named.contains(variable.getName().toString())) {
                unnamedCopies.add(new UnnamedCopy(file, line(unit, positions, statement), variable.getName().toString()));
              }
            }
            return super.visitBlock(block, unused);
          }
        }.scan(unit, null);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    List<String> errors = diagnostics.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR).map(d -> d.getSource() + ":" + d.getLineNumber() + " " + d.getMessage(Locale.ROOT)).toList();
    if (!errors.isEmpty()) throw new AssertionError("a source does not parse, so the scan cannot be trusted: " + errors);
    return new Result(defaults, nulls, unnamedCopies);
  }

  /** The name of the variable that {@code Objects.requireNonNull(x, "x")} checks, if the call is that and the text is the variable's name; otherwise nothing. */
  private static String namedNullCheckOf(MethodInvocationTree call) {
    if (call.getMethodSelect() instanceof MemberSelectTree select && select.getIdentifier().contentEquals("requireNonNull") && select.getExpression().toString().equals("Objects")
        && call.getArguments().size() == 2 && call.getArguments().get(0) instanceof IdentifierTree variable && call.getArguments().get(1) instanceof LiteralTree text
        && text.getValue() instanceof String name && name.equals(variable.getName().toString())) {
      return name;
    }
    return null;
  }

  /** Whether the call is {@code List.copyOf(x)}, {@code Set.copyOf(x)} or {@code Map.copyOf(x)} of the variable of that name. */
  private static boolean isCopyOf(MethodInvocationTree call, String variable) {
    return call.getMethodSelect() instanceof MemberSelectTree select && select.getIdentifier().contentEquals("copyOf") && Set.of("List", "Set", "Map").contains(select.getExpression().toString())
        && call.getArguments().size() == 1 && call.getArguments().get(0) instanceof IdentifierTree argument && argument.getName().contentEquals(variable);
  }

  private static long line(CompilationUnitTree unit, SourcePositions positions, Tree tree) {
    return unit.getLineMap().getLineNumber(positions.getStartPosition(unit, tree));
  }

  /** Whether the branch of the case is a {@code throw} of a new {@code IllegalArgumentException}, as a rule ({@code ->}) or as the first statement of a group ({@code :}). */
  private static boolean throwsIllegalArgument(CaseTree tree) {
    Tree branch = tree.getCaseKind() == CaseTree.CaseKind.RULE ? tree.getBody() : tree.getStatements() == null || tree.getStatements().isEmpty() ? null : tree.getStatements().get(0);
    return branch instanceof ThrowTree thrown && thrown.getExpression() instanceof NewClassTree created && created.getIdentifier().toString().equals("IllegalArgumentException");
  }
}
