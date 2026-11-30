package io.github.metavacua.rule11.shared;

/**
 * The characters that XML 1.0 allows: tab, line feed, carriage return, U+0020 to U+D7FF, U+E000 to U+FFFD, and U+10000 and above. The documents of the
 * model are written as XML, and a writer will write a character that XML forbids without complaint, so text is checked when it enters the model.
 */
public final class XmlChars {

  private XmlChars() { }

  /** Returns {@code text} if every character is one that XML 1.0 allows, and throws otherwise. */
  public static String requireLegal(String text) {
    int i = 0;
    while (i < text.length()) {
      int cp = text.codePointAt(i);
      boolean legal = cp == 0x9 || cp == 0xA || cp == 0xD || (cp >= 0x20 && cp <= 0xD7FF) || (cp >= 0xE000 && cp <= 0xFFFD) || (cp >= 0x10000 && cp <= 0x10FFFF);
      if (!legal) throw new IllegalArgumentException(String.format("U+%04X at index %d is not a character that XML 1.0 allows", cp, i));
      i += Character.charCount(cp);
    }
    return text;
  }
}
