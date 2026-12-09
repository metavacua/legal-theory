package io.github.metavacua.rule11.render;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Links as a file holds them: relative to the directory of the file, so that a reader's program resolves them from the file itself, wherever the repository is.
 *
 * <p>A link is a {@link URI}, which refuses what is not one. One with a scheme ({@code https:}, {@code ni:}, {@code mailto:}), a path from the root of a server
 * ({@code /ontology/...}) and a reference to a fragment of the same file ({@code #new-law}) are not files of the repository and are kept. Any other names a path, relative to
 * the base: for the links of the data, the root of the repository, from which every link of the data is a path ({@code docs/court-record/matters/m/evidence/e.md}). The
 * result is that path relative to the directory of the file ({@code ../../../docs/court-record/matters/m/evidence/e.md}), with its query and its fragment as they were.
 *
 * <p>Where a link is relative to something else, the base says so: the references of the metadata that is carried from a file are relative to the directory of that file, and
 * are made relative to the file that is written by a policy whose base is that directory.
 *
 * @param base      the directory that a relative link is relative to
 * @param directory the directory of the file that holds the links
 */
public record FileRelativeLinks(Path base, Path directory) implements LinkPolicy {

  public FileRelativeLinks {
    Objects.requireNonNull(base, "base");
    Objects.requireNonNull(directory, "directory");
    base = base.toAbsolutePath().normalize();
    directory = directory.toAbsolutePath().normalize();
  }

  @Override public URI href(URI link) {
    String path = link.getRawPath();
    if (link.isAbsolute() || path.isEmpty() || path.startsWith("/")) return link;
    return URI.create(directory.relativize(base.resolve(path).normalize()).toString().replace(File.separatorChar, '/')
        + (link.getRawQuery() == null ? "" : "?" + link.getRawQuery()) + (link.getRawFragment() == null ? "" : "#" + link.getRawFragment()));
  }
}
