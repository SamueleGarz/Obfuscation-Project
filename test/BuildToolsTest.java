
import BuildTools.BuildData;
import BuildTools.BuildGradle;
import BuildTools.BuildMaven;
import BuildTools.BuildType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

//Tests written using claude to check the existence of Gradle and Maven on the system and to ensure that they can build
//These are a bit slower than the rest since they actually have to build the projects
public class BuildToolsTest {

    @Test
    void gradleIsPresentAndCanBuildAProject(@TempDir Path project) throws Exception {
        writeGradleProject(project);
        BuildGradle builder = new BuildGradle();

        // (1) The tool must be present, the way BuildGradle looks for it (tools/Gradle/**/gradle).
        assertTrue(builder.isBuildToolPresent(),
                "Gradle must be available under tools/Gradle for this test to run");

        // (2) The whole apply() chain must actually build the project.
        BuildData result = builder.apply(project.toFile());

        assertTrue(result.builds, "apply() should build the Gradle project (builds=true)");
        assertEquals(BuildType.GRADLE, result.buildType, "a built Gradle project must be typed GRADLE");
        assertEquals(project.normalize(), result.sourcePath.normalize(), "sourcePath should be the target");
        assertFalse(result.dependenciesData.isEmpty(),
                "printCompileClasspath should emit at least a DIR line into dependenciesData");
    }

    /** Minimal buildable Gradle project: Java plugin, one source file, a wrapper-properties file. */
    private void writeGradleProject(Path dir) throws Exception {
        Files.writeString(dir.resolve("settings.gradle"), "rootProject.name = 'fixture'\n");
        Files.writeString(dir.resolve("build.gradle"), "plugins { id 'java' }\n");

        Path src = Files.createDirectories(dir.resolve("src/main/java/app"));
        Files.writeString(src.resolve("App.java"), "package app; public class App { void hello() {} }\n");

        // apply() parses the Gradle version from here to pick the JDK; the regex wants /gradle-<ver>-.
        Path wrapper = Files.createDirectories(dir.resolve("gradle/wrapper"));
        Files.writeString(wrapper.resolve("gradle-wrapper.properties"),
                "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.14.3-bin.zip\n");
    }

    @Test
    void mavenIsPresentAndCanBuildAProject(@TempDir Path project) throws Exception {
        writeMavenProject(project);
        BuildMaven builder = new BuildMaven();

        // (1) The tool must be present, the way BuildMaven looks for it (tools/Maven/**/mvn).
        assertTrue(builder.isBuildToolPresent(),
                "Maven must be available under tools/Maven for this test to run");

        // (2) The whole apply() chain must actually build the project.
        BuildData result = builder.apply(project.toFile());

        assertTrue(result.builds, "apply() should build the Maven project (builds=true)");
        assertEquals(BuildType.MAVEN, result.buildType, "a built Maven project must be typed MAVEN");
        assertEquals(project.normalize(), result.sourcePath.normalize(), "sourcePath should be the target");
        // dependenciesData is intentionally not asserted: a no-dependency project yields an empty classpath.
    }

    /** Minimal buildable Maven project: jar packaging and one source file. */
    private void writeMavenProject(Path dir) throws Exception {
        Files.writeString(dir.resolve("pom.xml"),
                "<project xmlns=\"http://maven.apache.org/POM/4.0.0\">\n" +
                        "  <modelVersion>4.0.0</modelVersion>\n" +
                        "  <groupId>test.fixture</groupId>\n" +
                        "  <artifactId>fixture</artifactId>\n" +
                        "  <version>1.0.0</version>\n" +
                        "  <packaging>jar</packaging>\n" +
                        "  <properties>\n" +
                        "    <maven.compiler.release>17</maven.compiler.release>\n" +
                        "    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n" +
                        "  </properties>\n" +
                        "</project>\n");

        Path src = Files.createDirectories(dir.resolve("src/main/java/app"));
        Files.writeString(src.resolve("App.java"), "package app; public class App { void hello() {} }\n");
    }
}
