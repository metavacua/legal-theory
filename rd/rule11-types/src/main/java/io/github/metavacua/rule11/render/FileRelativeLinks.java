package io.github.metavacua.rule11.render;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.Objects;

import io.github.metavacua.rule11.shared.Checks;

/**
 * Links as a file holds them: relative to the directory of the file, so that a reader's program resolves them from the file itself, wherever the repository is.
 *
 * <p>A link is a URI reference ({@link URI}: one that is not is refused, so a link with a space has to be written with {@code %20}). A URI with a scheme
 * ({@code https:}, {@code ni:}, {@code mailto:}), a path from the root of a server ({@code /ontology/...}) and a reference to a fragment of the same file
 * ({@code #new-law}) are not files of the repository and are kept. Any other names a path, which is either a path from the root of the repository, if it is
 * in the matter's directory ({@code docs/court-record/matters/m/evidence/e.md}), or a path from the matter's directory ({@code evidence/e.md}, as the
 * repository's own certification gives its links). The result is that path relative to the directory of the file ({@code ../../../docs/court-record/matters/m/evidence/e.md}),
 * with its query and its fragment as they were.
 *
 * @param root      the root of the repository
 * @param matter    the matter's directory, in the repository
 * @param directory the directory of the file that holds the links
 */
public record FileRelativeLinks(Path root, Path matter, Path directory) implements LinkPolicy {

  public FileRelativeLinks {
    Objects.requireNonNull(root, "root");
    Objects.requireNonNull(matter, "matter");
    Objects.requireNonNull(directory, "directory");
    root = root.toAbsolutePath().normalize();
    matter = matter.toAbsolutePath().normalize();
    directory = directory.toAbsolutePath().normalize();
    if (!matter.startsWith(root)) throw new IllegalArgumentException("the matter's directory " + matter + " is not in the repository, " + root);
  }

  @Override public String href(String link) {
    URI uri = URI.create(Checks.nonBlank(link, "a link"));
    String path = uri.getRawPath();
    if (uri.isAbsolute() || path.isEmpty() || path.startsWith("/")) return link;
    Path target = root.resolve(path).startsWith(matter) ? root.resolve(path) : matter.resolve(path);
    return directory.relativize(target.normalize()).toString().replace(File.separatorChar, '/')
        + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery()) + (uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment());
  }
}
