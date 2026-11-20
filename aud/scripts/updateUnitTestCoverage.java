import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/// Updates existing unit-test coverage properties from fresh, module-level JaCoCo totals.
///
/// Usage: `java scripts/updateUnitTestCoverage.java`
///
/// Must be run from the `aud/` directory. Aggregator defaults are left unchanged.
static final Pattern XML_COMMENTS =
    Pattern.compile("<!--.*?-->|<!\\[CDATA\\[.*?\\]\\]>|<\\?.*?\\?>", Pattern.DOTALL);

static final Pattern PROPERTIES =
    Pattern.compile("<properties(?:\\s[^>]*)?>(.*?)</properties\\s*>", Pattern.DOTALL);

static final Pattern COVERAGE_PROPERTY =
    Pattern.compile(
        "<(unittests\\.(instruction|branch)\\.coverage)\\s*>(\\s*)([^<]*?)(\\s*)</\\1\\s*>");

void main(String[] args) {
  ScriptSupport.runMain(() -> {
    if (args.length != 0) {
      throw new IllegalStateException("Usage: java scripts/updateUnitTestCoverage.java");
    }
    Path root = Path.of(".").toRealPath();
    if (!Files.isRegularFile(root.resolve("pom.xml"))
        || !Files.isDirectory(root.resolve("scripts"))) {
      throw new IllegalStateException("Run this script from the right directory.");
    }

    Printer.printBlue("Running unit tests and generating fresh JaCoCo reports...");
    Instant reportsSince = Instant.now();
    ScriptSupport.run(
        "mvnd",
        "--define",
        "maven.build.cache.enabled=false",
        "--define",
        "unittests.instruction.coverage=0",
        "--define",
        "unittests.branch.coverage=0",
        "clean",
        "test",
        "jacoco:report");
    updateCoverage(root, reportsSince);
  });
}

void updateCoverage(Path root, Instant reportsSince) throws IOException {
  List<PomUpdate> updates = new ArrayList<>();
  for (Path pom : findPoms(root)) {
    PomUpdate update = planUpdate(root, pom, reportsSince);
    if (update != null) {
      updates.add(update);
    }
  }

  for (PomUpdate update : updates) {
    Files.writeString(update.pom(), update.content());
    for (String change : update.changes()) {
      Printer.printBlue(change);
    }
  }
  Printer.printGreen("Updated unit-test coverage in " + updates.size() + " POM(s).");
}

List<Path> findPoms(Path root) throws IOException {
  List<Path> poms = new ArrayList<>();
  Files.walkFileTree(
      root,
      new SimpleFileVisitor<>() {
        @Override
        public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
          String name = directory.getFileName().toString();
          return name.equals("target") || name.equals(".git")
              ? FileVisitResult.SKIP_SUBTREE
              : FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
          if (attributes.isRegularFile() && file.getFileName().toString().equals("pom.xml")) {
            poms.add(file);
          }
          return FileVisitResult.CONTINUE;
        }
      });
  poms.sort(Comparator.comparing(Path::toString));
  return poms;
}

PomUpdate planUpdate(Path root, Path pom, Instant reportsSince) throws IOException {
  String original = Files.readString(pom);
  String searchable =
      XML_COMMENTS.matcher(original).replaceAll(match -> " ".repeat(match.group().length()));
  Matcher properties = PROPERTIES.matcher(searchable);
  if (!properties.find()) {
    return null;
  }
  Element project = parseXml(pom);
  String displayPom = root.relativize(pom).toString();
  NodeList packaging = project.getElementsByTagName("packaging");
  for (int index = 0; index < packaging.getLength(); index++) {
    Node element = packaging.item(index);
    if (element.getParentNode() == project && element.getTextContent().trim().equals("pom")) {
      Printer.printBlue("Skipping aggregator defaults: " + displayPom);
      return null;
    }
  }

  List<PropertyValue> values = new ArrayList<>();
  do {
    Matcher property = COVERAGE_PROPERTY.matcher(searchable);
    property.region(properties.start(1), properties.end(1));
    while (property.find()) {
      values.add(
          new PropertyValue(
              property.group(1), property.group(2), property.start(4), property.end(4)));
    }
  } while (properties.find());
  if (values.isEmpty()) {
    return null;
  }

  Path report = pom.getParent().resolve("target/site/jacoco/jacoco.xml");
  if (!Files.isRegularFile(report)) {
    Printer.printBlue(
        "[WARNING] " + displayPom + ": no JaCoCo report; leaving properties unchanged.");
    return null;
  }
  if (Files.getLastModifiedTime(report).toInstant().isBefore(reportsSince)) {
    Printer.printBlue(
        "[WARNING] "
            + displayPom
            + ": JaCoCo report was not refreshed; leaving properties unchanged.");
    return null;
  }
  Map<String, String> coverage = readCoverage(report);
  StringBuilder updated = new StringBuilder(original);
  List<String> changes = new ArrayList<>();
  for (int index = values.size() - 1; index >= 0; index--) {
    PropertyValue property = values.get(index);
    String actual = coverage.get(property.counter());
    if (actual == null) {
      Printer.printBlue(
          "[WARNING] "
              + displayPom
              + ": no "
              + property.counter()
              + " coverage data; leaving "
              + property.name()
              + " unchanged.");
      continue;
    }
    String previous = original.substring(property.start(), property.end());
    if (!previous.equals(actual)) {
      updated.replace(property.start(), property.end(), actual);
      changes.add(displayPom + ": " + property.name() + " " + previous + " -> " + actual);
    }
  }
  return changes.isEmpty() ? null : new PomUpdate(pom, updated.toString(), changes);
}

Map<String, String> readCoverage(Path report) throws IOException {
  Element root = parseXml(report);
  if (!root.getTagName().equals("report")) {
    throw new IOException(report + ": expected a JaCoCo report");
  }
  Map<String, String> coverage = new LinkedHashMap<>();
  NodeList children = root.getChildNodes();
  for (int index = 0; index < children.getLength(); index++) {
    Node child = children.item(index);
    if (!(child instanceof Element counter) || !counter.getTagName().equals("counter")) {
      continue;
    }
    String type = counter.getAttribute("type");
    if (!type.equals("INSTRUCTION") && !type.equals("BRANCH")) {
      continue;
    }
    try {
      BigDecimal missed = new BigDecimal(counter.getAttribute("missed"));
      BigDecimal covered = new BigDecimal(counter.getAttribute("covered"));
      if (missed.signum() < 0
          || covered.signum() < 0
          || missed.scale() > 0
          || covered.scale() > 0) {
        throw new IOException(report + ": invalid " + type + " counter");
      }
      BigDecimal total = missed.add(covered);
      if (total.signum() > 0) {
        coverage.put(
            type.equals("INSTRUCTION") ? "instruction" : "branch",
            covered.divide(total, 2, RoundingMode.FLOOR).toPlainString());
      }
    } catch (NumberFormatException exception) {
      throw new IOException(report + ": invalid " + type + " counter", exception);
    }
  }
  return coverage;
}

Element parseXml(Path path) throws IOException {
  try {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
    factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
    factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    return factory.newDocumentBuilder().parse(path.toFile()).getDocumentElement();
  } catch (ParserConfigurationException | SAXException exception) {
    throw new IOException(
        "Failed to parse XML file " + path + ": " + exception.getMessage(), exception);
  }
}

record PropertyValue(String name, String counter, int start, int end) {}

record PomUpdate(Path pom, String content, List<String> changes) {}
