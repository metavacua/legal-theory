package io.github.metavacua.rule11.persistence.sqlite;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import io.github.metavacua.rule11.persistence.PersistenceFixtures;

/**
 * A database with the schema and three papers that the adapter stored, made once and copied for each test that wants to break something in it: {@code U1},
 * an unsigned pleading that is verified and has every kind of support and denial; {@code S1}, a signed one that states that it denies nothing; and
 * {@code N1}, the smallest paper. A copy of the file is a new database with the same rows, so a test cannot disturb another.
 */
final class BaseStore {

  static final String UNSIGNED = "U1";
  static final String SIGNED = "S1";
  static final String SMALLEST = "N1";

  private final Path file;

  /** Makes the base database in a directory that the caller owns. */
  BaseStore(Path directory) {
    TestStore store = TestStore.in(directory);
    SqlitePaperRepository repository = store.repository();
    repository.save(PersistenceFixtures.unsigned(UNSIGNED));
    repository.save(PersistenceFixtures.signed(SIGNED));
    repository.save(PersistenceFixtures.smallest(SMALLEST));
    this.file = store.file();
  }

  /** A new database in the directory, with the rows of the base database. */
  TestStore copyIn(Path directory) {
    try {
      Path copy = directory.resolve("copy-" + System.nanoTime() + ".sqlite");
      Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
      return TestStore.at(copy);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
