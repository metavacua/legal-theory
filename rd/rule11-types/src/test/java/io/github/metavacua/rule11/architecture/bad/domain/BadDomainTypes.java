package io.github.metavacua.rule11.architecture.bad.domain;

import io.github.metavacua.rule11.architecture.bad.render.BadRenderTypes;

/** Deliberately bad classes of the {@code domain} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadDomainTypes {

  private BadDomainTypes() { }

  /** A fine domain type, for the others to point at. */
  public record Marker() { }

  /** domain must not import a renderer. */
  public record ImportsRender(BadRenderTypes.Marker renderer) { }

  /** Only persistence may use java.sql. */
  public record UsesSql(java.sql.Connection connection) { }

  /** Only render may use the JDK's XML: the DOM... */
  public record UsesDom(org.w3c.dom.Node node) { }

  /** ...javax.xml... */
  public record UsesJaxp(javax.xml.parsers.DocumentBuilder builder) { }

  /** ...and SAX. */
  public record UsesSax(org.xml.sax.InputSource source) { }

  /** domain must not import a renderer, however the reference is written: in the body of a method (a new)... */
  public record NewInBody() {
    Object make() { return new BadRenderTypes.Marker(); }
  }

  /** ...a cast... */
  public record CastInBody() {
    Object cast(Object o) { return (BadRenderTypes.Marker) o; }
  }

  /** ...a type argument... */
  public record GenericArgument() {
    java.util.List<BadRenderTypes.Marker> none() { return java.util.List.of(); }
  }

  /** ...a lambda... */
  public record LambdaInBody() {
    Runnable run() { return () -> new BadRenderTypes.Marker(); }
  }

  /** ...a throws clause... */
  public record ThrowsClause() {
    void run() throws BadRenderTypes.Failure { }
  }

  /** ...a class literal... */
  public record ClassLiteral() {
    Class<?> type() { return BadRenderTypes.Marker.class; }
  }

  /** ...and an annotation. */
  @BadRenderTypes.Mark
  public record Annotated() { }

  /** A public mutable field. */
  public static final class PublicMutableField {
    public int count;
  }

  /** A plain class in domain, where records, enums and interfaces belong. */
  public static final class PlainClass {
    public String name() { return "plain"; }
  }

  /** Mutable static state. */
  public static final class MutableStatic {
    static int counter;

    int next() { return counter++; }
  }

  /** A namespace of static methods. */
  public static final class Statics {
    private Statics() { }

    public static int one() { return 1; }
  }

  /** A name that ends in Util. */
  public record StringUtil() { }

  /** A name that ends in Helper. */
  public record JobHelper() { }

  /** A name that ends in Manager. */
  public record TaskManager() { }

  /** A name that ends in Impl. */
  public record PaperRepositoryImpl() { }

  /** A sealed interface whose alternative is a class and not a record. */
  public sealed interface Shape permits Circle { }

  /** The alternative of {@link Shape}: a class. */
  public static final class Circle implements Shape { }
}
