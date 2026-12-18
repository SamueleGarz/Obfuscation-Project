import BytecodeIteration.Injection.MethodTraveller.Simple;
import InjectionMethods.FirstMain;
import JarTools.InjectionData;
import JarTools.JarEntryData;
import JarTools.JarInjector;
import ObfuscationManager.Bytecode;
import ObfuscationManager.Interface;
import ObfuscationManager.ProGuard;
import PayloadGenerators.PrintB64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Contract tests for the {@code inject} method of every {@link ObfuscationManager.Interface}
 * implementation.
 *
 * <p>Nothing here is tied to a specific manager. Each test is a {@code @ParameterizedTest} fed by
 * {@link #implementations()}, so it runs once per implementation. {@code implementations()} is the
 * single place to extend when a new manager is written — and the meta-test
 * {@link #everyInterfaceImplementationIsRegistered()} fails if a new implementation is added to the
 * {@code ObfuscationManager} package but forgotten here, so present and future managers are all held
 * to the same contract.
 *
 * <p>The input is the data a manager receives at the injection step, produced the same way the live
 * pipeline produces it: {@link JarInjector#generateData(JarFile)} reads the plugin descriptor to set
 * the entry points, and the Gradle/Maven dependency lines and source path are attached on top.
 *
 * <p>These tests run the managers for real. {@link Bytecode} is pure ASM and runs anywhere;
 * {@link ProGuard} shells out to the ProGuard jar, so where that toolchain is absent its {@code inject}
 * is a safe no-op and the assertions below hold vacuously for it (they check "nothing broke" and
 * "whatever was produced is valid", never "something was produced"). Managers write under
 * {@code data/Jars/}; each test removes only the files it created and leaves pre-existing output alone.
 */
public class ObfuscationManagersTest {

    // =====================================================================
    // Registry of implementations under test — built exactly as JarInjector builds them.
    // ADD A NEW MANAGER HERE (and nowhere else) to bring it under every contract test.
    // =====================================================================
    static Stream<Interface> implementations() {
        return Stream.of(
                new Bytecode(
                        BytecodeIteration.Injection.ClassTraveller.Simple::new,
                        Simple::new,
                        List.of(new PrintB64()),
                        List.of(new FirstMain()),
                        List.of("https://testLink.dsv.su.se"),
                        "simpleInjection", true, "simple"),
                new Bytecode(
                        BytecodeIteration.Injection.ClassTraveller.Simple::new,
                        Simple::new,
                        List.of(), List.of(), List.of(),
                        "noInjection", false, "original"),
                new ProGuard("proguard", "", true, "fullProGuard"));
    }

    // =====================================================================
    // The three required scenarios
    // =====================================================================

    /** Scenario 1 — an empty jar. No classes means no entry point, so inject must do nothing. */
    @ParameterizedTest
    @MethodSource("implementations")
    void inject_emptyJar(Interface manager) throws Exception {
        Path jar = writeJar(new LinkedHashMap<>());
        InjectionData data = runInjectContract(manager, jar, List.of());
        assertTrue(data.entryList.isEmpty(),
                "an empty jar has no entry point, so " + name(manager) + " must record no results");
    }

    /** Scenario 2 — a small plugin jar with a couple of classes and a descriptor. */
    @ParameterizedTest
    @MethodSource("implementations")
    void inject_simpleJar(Interface manager) throws Exception {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("pkg/Main.class", pluginClass("pkg/Main"));
        entries.put("pkg/Helper.class", pluginClass("pkg/Helper"));
        entries.put("plugin.yml", "name: Simple\nmain: pkg.Main\nversion: 1.0\n".getBytes());
        Path jar = writeJar(entries);

        runInjectContract(manager, jar, List.of());
    }

    /**
     * Scenario 3 — a larger jar whose {@link InjectionData} carries the classpath Gradle prints for a
     * multi-module build: resolved library jars ({@code CP}), project-dependency edges ({@code DEP}),
     * project directories ({@code DIR}), and a non-cache path passed through verbatim.
     */
    @ParameterizedTest
    @MethodSource("implementations")
    void inject_complexJarWithGradleClasspath(Interface manager) throws Exception {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("pkg/Main.class", pluginClass("pkg/Main"));
        entries.put("pkg/Helper.class", pluginClass("pkg/Helper"));
        entries.put("pkg/sub/Thing.class", pluginClass("pkg/sub/Thing"));
        entries.put("pkg/sub/Other.class", pluginClass("pkg/sub/Other"));
        entries.put("plugin.yml", "name: Complex\nmain: pkg.Main\nversion: 1.0\n".getBytes());
        Path jar = writeJar(entries);

        List<String> gradleClasspath = List.of(
                "CP\t:\t/cache/guava-31.0.jar",
                "CP\t:\t/cache/guava-30.0.jar",
                "DEP\t:\t:core",
                "CP\t:core\t/cache/corelib-1.0.jar",
                "DIR\t:core\t" + jar.getParent().resolve("core"),
                "/minecraft/patched.jar");

        runInjectContract(manager, jar, gradleClasspath);
    }

    // =====================================================================
    // Additional non-regression tests (generic; apply to every implementation)
    // =====================================================================

    /**
     * Why: every manager documents that a jar with no entry point is skipped (it is either an
     * unsupported plugin type or not one of our own builds). This pins that guard, so a future change
     * that starts processing entry-point-less jars — doing work, or worse writing a bad sample into
     * the dataset — fails here. Distinct from {@link #inject_emptyJar}: the jar DOES contain classes,
     * it just has no recognised plugin descriptor, which is the realistic "not my jar" case.
     */
    @ParameterizedTest
    @MethodSource("implementations")
    void inject_jarWithClassesButNoDescriptor_isNoOp(Interface manager) throws Exception {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("pkg/Main.class", pluginClass("pkg/Main"));   // classes, but no plugin.yml/mod.json
        Path jar = writeJar(entries);

        InjectionData data = runInjectContract(manager, jar, List.of());
        assertTrue(data.entryList.isEmpty(),
                name(manager) + " must not inject a jar that has no recognised entry point");
    }

    /**
     * Why: the pipeline treats the source jars as read-only inputs and writes every result under
     * {@code data/Jars/}. A manager that accidentally opened its input for writing, or wrote output
     * back over the source, would silently corrupt the sample set. This freezes the input jar's bytes
     * across an inject call and fails if any manager mutates them in place.
     */
    @ParameterizedTest
    @MethodSource("implementations")
    void inject_doesNotModifyTheInputJar(Interface manager) throws Exception {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("pkg/Main.class", pluginClass("pkg/Main"));
        entries.put("plugin.yml", "name: Frozen\nmain: pkg.Main\n".getBytes());
        Path jar = writeJar(entries);
        byte[] before = Files.readAllBytes(jar);

        runInjectContract(manager, jar, List.of());

        assertEquals(before.length, Files.readAllBytes(jar).length,
                name(manager) + " must not modify the input jar on disk");
        assertArrayEquals(before, Files.readAllBytes(jar), name(manager) + " must leave the input jar's bytes untouched");
    }

    /**
     * Why: the whole point of these contract tests is that they cover EVERY manager. This scans the
     * {@code ObfuscationManager} package for non-abstract classes implementing {@code Interface} and
     * fails if any is missing from {@link #implementations()}. So when someone adds a new manager and
     * forgets to register it, this test tells them — rather than the new manager silently escaping all
     * the coverage above. (Not parameterized: it is a check about the set of implementations itself.)
     */
    @Test
    void everyInterfaceImplementationIsRegistered() throws Exception {
        Set<Class<?>> registered = new HashSet<>();
        implementations().forEach(i -> registered.add(i.getClass()));

        Set<Class<?>> discovered = discoverImplementations();
        assumeTrue(!discovered.isEmpty(),
                "ObfuscationManager package is not on the filesystem here; skipping discovery");

        for (Class<?> impl : discovered) {
            assertTrue(registered.contains(impl),
                    impl.getName() + " implements ObfuscationManager.Interface but is not in "
                            + "implementations(); add it so the contract tests cover it.");
        }
    }

    // =====================================================================
    // Shared contract: run inject and assert what must hold for ANY implementation
    // =====================================================================

    /**
     * Opens {@code jar}, builds the injection data, runs {@code manager.inject}, and asserts the
     * cross-implementation contract: it never throws; every recorded result lives under
     * {@code data/Jars/} with a 0/1 score; and every jar the manager newly writes contains only valid,
     * loadable classes. Cleans up exactly the files it created. Returns the data for extra assertions.
     */
    private InjectionData runInjectContract(Interface manager, Path jar, List<String> dependencies) throws Exception {
        Path dataDir = Path.of("data");
        Path jarsDir = dataDir.resolve("Jars");
        Set<Path> preexisting = allFiles(dataDir);
        Set<Path> beforeJars = listJars(jarsDir);

        InjectionData data;
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            data = new JarInjector().generateData(jarFile);
        }
        data.dependencies = new ArrayList<>(dependencies);
        data.source = jar.getParent();

        try {
            assertDoesNotThrow(() -> {
                try (JarFile jarFile = new JarFile(jar.toFile())) {
                    manager.inject(jarFile, data);
                }
            }, "inject must not throw for " + name(manager));

            for (JarEntryData entry : data.entryList) {
                assertTrue(entry.result.startsWith("data/Jars/"),
                        name(manager) + " results must live under data/Jars (was: " + entry.result + ")");
                assertTrue(entry.score == 0 || entry.score == 1,
                        name(manager) + " score must be a 0/1 obfuscation flag (was: " + entry.score + ")");
            }

            Set<Path> produced = listJars(jarsDir);
            produced.removeAll(beforeJars);
            for (Path out : produced) {
                assertAllClassesLoadable(out, name(manager) + " produced an invalid jar: " + out);
            }
        } finally {
            Set<Path> created = allFiles(dataDir);
            created.removeAll(preexisting);
            for (Path p : created) Files.deleteIfExists(p);
        }
        return data;
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    private static String name(Interface manager) {
        return manager.getClass().getSimpleName();
    }

    /** A class carrying a real method, so bytecode injectors have a body to work on. */
    private static byte[] pluginClass(String internalName) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
        MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(0, 0);
        ctor.visitEnd();
        MethodVisitor onEnable = cw.visitMethod(Opcodes.ACC_PUBLIC, "onEnable", "()V", null, null);
        onEnable.visitCode();
        onEnable.visitInsn(Opcodes.RETURN);
        onEnable.visitMaxs(0, 0);
        onEnable.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    /** Writes the entries into a fresh jar under a unique temp directory and returns its path. */
    private Path writeJar(Map<String, byte[]> entries) throws Exception {
        Path dir = Files.createTempDirectory("obf-manager-test");
        Path jar = dir.resolve("plugin.jar").toAbsolutePath();
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jar))) {
            for (Map.Entry<String, byte[]> e : entries.entrySet()) {
                jos.putNextEntry(new JarEntry(e.getKey()));
                jos.write(e.getValue());
                jos.closeEntry();
            }
        }
        return jar;
    }

    private static Set<Path> listJars(Path dir) throws IOException {
        if (!Files.exists(dir)) return new HashSet<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(p -> p.toString().endsWith(".jar")).collect(HashSet::new, Set::add, Set::addAll);
        }
    }

    private static Set<Path> allFiles(Path dir) throws IOException {
        if (!Files.exists(dir)) return new HashSet<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile).collect(HashSet::new, Set::add, Set::addAll);
        }
    }

    private static void assertAllClassesLoadable(Path jar, String message) throws IOException {
        try (JarFile jf = new JarFile(jar.toFile())) {
            var entries = jf.entries();
            while (entries.hasMoreElements()) {
                JarEntry e = entries.nextElement();
                if (e.getName().endsWith(".class")) {
                    byte[] bytes = jf.getInputStream(e).readAllBytes();
                    assertDoesNotThrow(() ->
                            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {}, 0), message);
                }
            }
        }
    }

    /** Finds non-abstract classes in the ObfuscationManager package that implement Interface. */
    private Set<Class<?>> discoverImplementations() throws Exception {
        Set<Class<?>> found = new HashSet<>();
        URL url = getClass().getClassLoader().getResource("ObfuscationManager");
        if (url == null || !"file".equals(url.getProtocol())) return found;

        Path dir = Path.of(url.toURI());
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String fileName = f.getFileName().toString();
                if (!fileName.endsWith(".class") || fileName.contains("$")) continue;
                Class<?> c = Class.forName("ObfuscationManager." + fileName.substring(0, fileName.length() - 6));
                if (Interface.class.isAssignableFrom(c) && !c.isInterface() && !Modifier.isAbstract(c.getModifiers())) {
                    found.add(c);
                }
            }
        }
        return found;
    }
}