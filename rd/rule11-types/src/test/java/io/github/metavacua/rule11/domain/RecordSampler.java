package io.github.metavacua.rule11.domain;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.net.URI;
import java.time.LocalDate;
import java.time.Period;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.paper.ContentionRef;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Sha256;

/**
 * Builds a valid instance of a type of the model by reflection: for a record, from valid instances of its components, and for a sealed interface, from
 * its first alternative. A valid instance of every record is what lets one test try every record, so that a record added to the model is tried
 * without anyone remembering to list it.
 *
 * <p>Every identifier and every text is {@code X1}, which every identifier check and every non-blank check accepts; the few types with a stricter form
 * (a label of a subdivision, a digest, a link) and the open interfaces (a regime) are given by hand. An id names one thing in a paper, so the ids of a fact and of a denial are
 * {@code F1} and {@code D1}, the id of a paper is {@code P1}, and a body made of samples does not use one id for two kinds of thing, or the id of its paper; a link that is a sample refers to the legal contention {@code X1} and the fact {@code F1},
 * and so does a reference, which is from the legal contention to the fact because a contention does not name itself.
 */
public final class RecordSampler {

  /** The text and the identifier of every sample. */
  public static final String X1 = "X1";

  private static final Map<Class<?>, Object> BY_HAND = Map.of(
      URI.class, URI.create("https://example.invalid/x1"),
      Sha256.class, Sha256.of("x"),
      LocalDate.class, LocalDate.of(2000, 1, 1),
      Period.class, Period.ofDays(21),
      Frcp11.class, new Frcp11());

  /** A valid instance of a type: a class, a parameterised type, a type variable (by its bound) or a wildcard (by its upper bound). */
  public Object sample(Type type) {
    if (type instanceof Class<?> c) return sampleClass(c);
    if (type instanceof ParameterizedType p) {
      Class<?> raw = (Class<?>) p.getRawType();
      Type first = p.getActualTypeArguments()[0];
      if (raw == Optional.class) return Optional.of(sample(first));
      if (raw == List.class) return List.of(sample(first));
      if (raw == Set.class) return Set.of(sample(first));
      return sampleClass(raw);
    }
    if (type instanceof TypeVariable<?> v) return sample(v.getBounds()[0]);
    if (type instanceof WildcardType w) return sample(w.getUpperBounds()[0]);
    throw new IllegalArgumentException("cannot sample the type " + type);
  }

  private Object sampleClass(Class<?> c) {
    if (c == String.class || c == Object.class || c == CharSequence.class) return X1;
    if (c == int.class || c == Integer.class) return 1;
    if (c == boolean.class || c == Boolean.class) return true;
    Object byHand = BY_HAND.get(c);
    if (byHand != null) return byHand;
    if (c.isEnum()) return c.getEnumConstants()[0];
    if (c == Document.class) return composedDocument();
    if (c.isRecord()) return construct(c, samplesOfComponents(c));
    if (c.isInterface() && c.isSealed()) return sampleClass(c.getPermittedSubclasses()[0]);
    if (c.isInterface() && c.isAssignableFrom(Frcp11.class)) return BY_HAND.get(Frcp11.class);
    throw new IllegalArgumentException("cannot sample the class " + c.getName());
  }

  /** The components whose form is stricter than an identifier or a text, or whose value must differ from another component's, and a valid value for each. */
  private static final Map<String, Object> OF_A_STRICT_FORM = Map.of(
      "Label.text", "(a)",
      "Sha256.hex", "0".repeat(64),
      "FactId.value", "F1",
      "DenialId.value", "D1",
      "PaperId.value", "P1",
      "Reference.to", new ContentionRef.Factual(new FactId("F1")));   // the first alternative of a contention is the legal contention X1, and a contention does not name itself

  /**
   * A document has unique node ids, which a sample made of samples cannot have (every identifier of a sample is {@code X1}), so the sample of a
   * document is one that the composer made from a paper.
   */
  private static Document<?> composedDocument() { return new Rule11Composer().compose(Samples.pleading(Samples.emptyBody())); }

  /** A valid instance of each component of a record, in order. */
  public Object[] samplesOfComponents(Class<?> record) {
    if (record == Document.class) {
      Document<?> document = composedDocument();
      return Arrays.stream(record.getRecordComponents()).map(rc -> read(document, rc)).toArray();
    }
    return Arrays.stream(record.getRecordComponents())
        .map(rc -> OF_A_STRICT_FORM.containsKey(record.getSimpleName() + "." + rc.getName())
            ? OF_A_STRICT_FORM.get(record.getSimpleName() + "." + rc.getName())
            : sample(rc.getGenericType()))
        .toArray();
  }

  /** The component types of a record, as the canonical constructor takes them. */
  public static Class<?>[] componentTypes(Class<?> record) {
    return Arrays.stream(record.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new);
  }

  /** Calls the canonical constructor; an exception that the constructor throws is thrown as it is. */
  public Object construct(Class<?> record, Object[] arguments) {
    try {
      Constructor<?> constructor = record.getDeclaredConstructor(componentTypes(record));
      constructor.setAccessible(true);
      return constructor.newInstance(arguments);
    } catch (InvocationTargetException e) {
      if (e.getCause() instanceof RuntimeException r) throw r;
      if (e.getCause() instanceof Error err) throw err;
      throw new IllegalStateException(e.getCause());
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("cannot construct " + record.getName(), e);
    }
  }

  /** A valid instance of the record. */
  public Object sampleRecord(Class<?> record) { return construct(record, samplesOfComponents(record)); }

  /** A valid instance of the record, except that component {@code index} is {@code value}. */
  public Object sampleRecordWith(Class<?> record, int index, Object value) {
    Object[] arguments = samplesOfComponents(record);
    arguments[index] = value;
    return construct(record, arguments);
  }

  /** The value of a component of a record instance, through its accessor. */
  public static Object read(Object record, RecordComponent component) {
    try {
      return component.getAccessor().invoke(record);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("cannot read " + component.getName(), e);
    }
  }
}
