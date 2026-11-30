package io.github.metavacua.rule11.shared;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * A list that cannot be empty: "at least one attorney", "the claims, defenses, and other legal contentions are warranted by ...".
 * A grammar's {@code +} becomes this type, so a structure that needs one-or-more cannot be built with none.
 */
@Provision({ProvisionId.B_2_CONTENTIONS, ProvisionId.A_S1_SIGNED})
public record NonEmpty<T>(T head, List<T> tail) implements Iterable<T> {

  public NonEmpty {
    Objects.requireNonNull(head, "head");
    tail = List.copyOf(tail);
  }

  @SafeVarargs
  @SuppressWarnings("varargs")  // List.of(tail) copies the array: the generic varargs array does not escape
  public static <T> NonEmpty<T> of(T head, T... tail) {
    return new NonEmpty<>(head, List.of(tail));
  }

  /** The checked door from an ordinary collection: empty when the collection is empty. */
  public static <T> Optional<NonEmpty<T>> from(Collection<? extends T> items) {
    Iterator<? extends T> it = items.iterator();
    if (!it.hasNext()) return Optional.empty();
    T head = it.next();
    List<T> rest = new ArrayList<>();
    it.forEachRemaining(rest::add);
    return Optional.of(new NonEmpty<>(head, rest));
  }

  public List<T> toList() {
    List<T> all = new ArrayList<>(tail.size() + 1);
    all.add(head);
    all.addAll(tail);
    return List.copyOf(all);
  }

  public int size() { return 1 + tail.size(); }

  public Stream<T> stream() { return toList().stream(); }

  public <U> NonEmpty<U> map(Function<? super T, ? extends U> f) {
    return new NonEmpty<>(f.apply(head), tail.stream().<U>map(f).toList());
  }

  @Override
  public Iterator<T> iterator() { return toList().iterator(); }
}
