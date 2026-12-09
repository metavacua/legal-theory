package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * The ISO Schematron stylesheets in {@code spec/iso-schematron} are the reference implementation, copied unchanged from lxml and used as data: nobody edits them,
 * and their licence asks that an altered copy say so. Each file has the checksum that {@code SHA256SUMS} records, and the four stylesheets of the pipeline are there.
 */
class IsoSchematronStylesheetsTest {

  private static final Path DIRECTORY = Path.of("spec", "iso-schematron");

  private static String sha256(Path file) throws IOException, NoSuchAlgorithmException {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
  }

  @Test
  void theFourStylesheetsAreThereAndEachIsWhatTheChecksumFileSays() throws Exception {
    List<String> lines = Files.readAllLines(DIRECTORY.resolve("SHA256SUMS"));
    Set<String> names = new java.util.TreeSet<>();
    for (String line : lines) {
      String[] columns = line.split("  ", 2);
      assertEquals(sha256(DIRECTORY.resolve(columns[1])), columns[0], columns[1] + " is not what it was when it was copied from lxml");
      names.add(columns[1]);
    }
    assertTrue(names.containsAll(Set.of("iso_dsdl_include.xsl", "iso_abstract_expand.xsl", "iso_schematron_skeleton_for_xslt1.xsl", "iso_svrl_for_xslt1.xsl")), names.toString());
  }

  @Test
  void theLicenceOfEachStylesheetIsKeptWithThem() throws IOException {
    String licence = Files.readString(DIRECTORY.resolve("LICENSE.txt"));
    for (String name : List.of("iso_dsdl_include.xsl", "iso_abstract_expand.xsl", "iso_schematron_skeleton_for_xslt1.xsl", "iso_svrl_for_xslt1.xsl")) {
      assertTrue(licence.contains("From " + name), name + " has no licence text in LICENSE.txt");
    }
    assertTrue(Files.readString(DIRECTORY.resolve("README.md")).contains("reference implementation"), "the README says what these files are");
  }
}
