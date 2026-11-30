package io.github.metavacua.rule11.render.akn;

import java.util.regex.Pattern;

import io.github.metavacua.rule11.shared.Checks;

/**
 * Links relative to the directory of a matter. A link that is a path within the repository and starts with the matter's directory loses that prefix, so
 * that it resolves from the file that sits in the matter's directory ({@code docs/court-record/matters/m/evidence/e.md} becomes {@code evidence/e.md}).
 * An absolute URI ({@code http:}, {@code https:}, {@code ni:}, {@code mailto:}, any scheme) is kept unchanged, and so is a path that does not start with the
 * matter's directory.
 *
 * @param matterDirectory the matter's directory within the repository, such as {@code docs/court-record/matters/platform-tos-constitutional-limits}; a
 *                        final slash is added if there is none
 */
public record MatterRelativeLinks(String matterDirectory) implements LinkPolicy {

  /** A URI with a scheme: letters, digits, '+', '-' and '.' up to a colon, as RFC 3986 has it. */
  private static final Pattern ABSOLUTE = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*:.*", Pattern.DOTALL);

  public MatterRelativeLinks {
    Checks.nonBlank(matterDirectory, "the matter's directory");
    if (!matterDirectory.endsWith("/")) matterDirectory = matterDirectory + "/";
  }

  @Override public String href(String link) {
    Checks.nonBlank(link, "a link");
    if (ABSOLUTE.matcher(link).matches()) return link;
    return link.startsWith(matterDirectory) && link.length() > matterDirectory.length() ? link.substring(matterDirectory.length()) : link;
  }
}
