package JarTools;

import InjectionMethods.Everywhere;
import InjectionMethods.FirstMain;
import Main.commandExecute;
import ObfuscationManager.Aidsfuscator;
import ObfuscationManager.Bytecode;
import ObfuscationManager.Interface;
import ObfuscationManager.ProGuard;
import PayloadGenerators.PrintB64;
import BytecodeIteration.Injection.MethodTraveller.Simple;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;

import java.io.BufferedOutputStream;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.ALOAD;
import static org.objectweb.asm.Opcodes.ARETURN;
import static org.objectweb.asm.Opcodes.ICONST_0;
import static org.objectweb.asm.Opcodes.IF_ICMPLE;
import static org.objectweb.asm.Opcodes.ILOAD;
import static org.objectweb.asm.Opcodes.IMUL;
import static org.objectweb.asm.Opcodes.INVOKESPECIAL;
import static org.objectweb.asm.Opcodes.IRETURN;
import static org.objectweb.asm.Opcodes.LDC;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.SIPUSH;
import static org.objectweb.asm.Opcodes.V17;

/// Contract tests for implementations of {@link ObfuscationManager.Interface}.
///
/// Declared in package JarTools so it can use the package-private InjectionData()
/// constructor and read the package-private entryList to verify results.
///
/// Output jars are written under data/Jars/ relative to the working directory, which
/// during `mvn test` is the project root.
///
/// NOTE: this suite does NOT auto-run on every implementor — constructors differ, so
/// inputs can't be inferred. everyInterfaceImplementorIsCovered() fails the build if a
/// concrete implementor is added without being registered here.
class ObfuscatorInterfaceTest {

    private static final Path AIDS_JAR = Path.of("lib/aidsfuscator/aidsfuscator.jar");

    // ---------------------------------------------------------------------
    // Fixtures
    // ---------------------------------------------------------------------

    /// A minimal one-class jar plus a non-class resource (exercises the pass-through branch).
    private static Path writeTinyJar() throws Exception {
        Path jarPath = Files.createTempDirectory("obf-in").resolve("input.jar");
        try (JarOutputStream jos =
                     new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(jarPath)))) {
            jos.putNextEntry(new JarEntry("TestTarget.class"));
            jos.write(tinyClass());
            jos.closeEntry();

            jos.putNextEntry(new JarEntry("meta/info.txt"));
            jos.write("hello".getBytes(StandardCharsets.UTF_8));
            jos.closeEntry();
        }
        return jarPath;
    }

    /// Trivial `public class TestTarget {}` (default constructor only).
    private static byte[] tinyClass() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(V17, ACC_PUBLIC, "TestTarget", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    /// A one-class jar whose class has real material (a branch, int arithmetic, a string
    /// constant) so string/integer/control-flow transformers have something to transform.
    /// Internal name: payload/Target.
    private static Path writeObfuscatableJar() throws Exception {
        Path jarPath = Files.createTempDirectory("obf-in").resolve("plugin.jar");
        try (JarOutputStream jos =
                     new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(jarPath)))) {
            jos.putNextEntry(new JarEntry("payload/Target.class"));
            jos.write(obfuscatableClass());
            jos.closeEntry();
        }
        return jarPath;
    }

    private static byte[] obfuscatableClass() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        cw.visit(V17, ACC_PUBLIC, "payload/Target", null, "java/lang/Object", null);

        MethodVisitor init = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(ALOAD, 0);
        init.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();

        // static int run(int x) { if (x > 10) return 42; return x * 7; }
        MethodVisitor run = cw.visitMethod(ACC_PUBLIC | ACC_STATIC, "run", "(I)I", null, null);
        run.visitCode();
        run.visitVarInsn(ILOAD, 0);
        run.visitIntInsn(SIPUSH, 10);
        org.objectweb.asm.Label notGreater = new org.objectweb.asm.Label();
        run.visitJumpInsn(IF_ICMPLE, notGreater);
        run.visitIntInsn(SIPUSH, 42);
        run.visitInsn(IRETURN);
        run.visitLabel(notGreater);
        run.visitVarInsn(ILOAD, 0);
        run.visitIntInsn(SIPUSH, 7);
        run.visitInsn(IMUL);
        run.visitInsn(IRETURN);
        run.visitMaxs(0, 0);
        run.visitEnd();

        // static String tag() { return "secret-value"; }
        MethodVisitor tag = cw.visitMethod(ACC_PUBLIC | ACC_STATIC, "tag", "()Ljava/lang/String;", null, null);
        tag.visitCode();
        tag.visitLdcInsn("secret-value");
        tag.visitInsn(ARETURN);
        tag.visitMaxs(0, 0);
        tag.visitEnd();

        cw.visitEnd();
        return cw.toByteArray();
    }

    // ---------------------------------------------------------------------
    // Self-contained (ASM-only) obfuscators: Bytecode
    // ---------------------------------------------------------------------

    static Stream<Arguments> bytecodeObfuscators() {
        Interface noInjection = new Bytecode(
                BytecodeIteration.Injection.ClassTraveller.Simple::new,
                Simple::new,
                List.of(), List.of(), List.of(),
                "noInj_", false);

        Interface simpleInjection = new Bytecode(
                BytecodeIteration.Injection.ClassTraveller.Simple::new,
                Simple::new,
                List.of(new PrintB64()),
                List.of(new FirstMain(), new Everywhere()),
                List.of("testPayload", "https://testLink.dsv.su.se"),
                "simpleInj_", true);

        return Stream.of(
                Arguments.of("noInjection", "noInj_", noInjection),
                Arguments.of("simpleInjection", "simpleInj_", simpleInjection));
    }

    @ParameterizedTest(name = "{0}: inject() records the class and writes an output jar")
    @MethodSource("bytecodeObfuscators")
    void injectProducesEntryAndOutputJar(String name, String prefix, Interface obf) throws Exception {
        Path inJar = writeTinyJar();
        Files.createDirectories(Path.of("data/Jars"));
        Path outJar = Path.of("data/Jars/" + prefix + "input.jar");
        Files.deleteIfExists(outJar);

        InjectionData data = new InjectionData();
        try (JarFile jar = new JarFile(inJar.toString())) {
            obf.inject(jar, data);
        }

        assertEquals(1, data.entryList.size(), name + " should record exactly one processed class");
        assertTrue(Files.exists(outJar), name + " should create " + outJar);
        try (JarFile produced = new JarFile(outJar.toString())) {
            assertNotNull(produced.getJarEntry("TestTarget.class"),
                    name + " output should still contain TestTarget.class");
            assertNotNull(produced.getJarEntry("meta/info.txt"),
                    name + " output should pass through non-class resources");
        }
        Files.deleteIfExists(outJar);
    }

    // ---------------------------------------------------------------------
    // External-tool obfuscators: contract guard (no external jar needed)
    // ---------------------------------------------------------------------

    /// Shared, dependency-free contract: with no entrypoint they must do nothing
    /// (no external invocation, no recorded entry).
    static Stream<Arguments> externalObfuscators() {
        return Stream.of(
                Arguments.of("ProGuard", new ProGuard("pg_", "-dontobfuscate", false)),
                Arguments.of("Aidsfuscator", new Aidsfuscator("aids_", false)));
    }

    @ParameterizedTest(name = "{0}: no-op when there is no entrypoint")
    @MethodSource("externalObfuscators")
    void externalObfuscatorIsNoOpWithoutEntrypoint(String name, Interface obf) throws Exception {
        Path inJar = writeTinyJar();
        InjectionData data = new InjectionData(); // data.main is empty
        try (JarFile jar = new JarFile(inJar.toString())) {
            obf.inject(jar, data);
        }
        assertTrue(data.entryList.isEmpty(), name + " must skip jars with no detected entrypoint");
    }

    // ---------------------------------------------------------------------
    // Aidsfuscator end-to-end (requires the real jar + Java 25 on PATH)
    // ---------------------------------------------------------------------

    /// Actually runs Aidsfuscator and checks it transformed the jar. Self-skips (not fails)
    /// when lib/aidsfuscator/aidsfuscator.jar is absent, so CI without the tool stays green.
    /// If it runs, it only passes when obfuscation genuinely happened.
    @Test
    void aidsfuscatorActuallyObfuscates() throws Exception {
        Assumptions.assumeTrue(Files.exists(AIDS_JAR),
                "Aidsfuscator jar not found at " + AIDS_JAR + " — skipping end-to-end test. "
                        + "Download it from the releases page and place it there to enable this test.");

        Path inJar = writeObfuscatableJar();
        Files.createDirectories(Path.of("data/Jars"));
        Path outJar = Path.of("data/Jars/aids_plugin.jar");
        Files.deleteIfExists(outJar);

        InjectionData data = new InjectionData();
        data.main.add("payload/Target.class"); // non-empty => passes the entrypoint guard
        try (JarFile jar = new JarFile(inJar.toString())) {
            new Aidsfuscator("aids_", true).inject(jar, data);
        }

        // Snapshot what the obfuscator printed (stdout holds Aidsfuscator's own Logger output,
        // including its error lines; stderr holds JVM-level failures and stack traces). This is
        // appended to every assertion message so a failure shows WHY the tool failed.
        String toolLog = capturedToolOutput();

        // The tool ran and the wrapper recorded the result.
        assertEquals(1, data.entryList.size(),
                "Aidsfuscator should record one produced jar" + toolLog);
        assertTrue(Files.exists(outJar),
                "Aidsfuscator should produce " + outJar + toolLog);

        // The output is a readable jar that still has a class...
        try (JarFile produced = new JarFile(outJar.toString())) {
            assertTrue(hasClassEntry(produced),
                    "output jar should contain at least one .class" + toolLog);
            // ...and obfuscation really happened: with renameClasses enabled, the original
            // internal name no longer exists in the output.
            assertNull(produced.getJarEntry("payload/Target.class"),
                    "renameClasses should have renamed payload/Target — obfuscation did not run" + toolLog);
        }
        Files.deleteIfExists(outJar);
    }

    private static boolean hasClassEntry(JarFile jf) {
        for (Enumeration<JarEntry> e = jf.entries(); e.hasMoreElements(); ) {
            if (e.nextElement().getName().endsWith(".class")) return true;
        }
        return false;
    }

    /// Builds a readable dump of what the last external command printed, for failure messages.
    /// stdout comes from the public commandExecute.outpStorage; stderr lives in the
    /// package-private commandExecute.errStorage, read reflectively so no production change is
    /// needed. ANSI color codes (Aidsfuscator colorizes its logs) are stripped.
    private static String capturedToolOutput() {
        StringBuilder sb = new StringBuilder("\n\n----- Aidsfuscator output -----");
        sb.append("\n[stdout]\n").append(joinStripped(commandExecute.outpStorage));
        sb.append("\n[stderr]\n").append(joinStripped(readErrStorage()));
        sb.append("\n-------------------------------");
        return sb.toString();
    }

    private static String joinStripped(List<String> lines) {
        if (lines == null || lines.isEmpty()) return "(none)";
        StringBuilder sb = new StringBuilder();
        for (String l : lines) {
            sb.append(l.replaceAll("\u001B\\[[;\\d]*m", "")).append('\n'); // strip ANSI codes
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static List<String> readErrStorage() {
        try {
            java.lang.reflect.Field f = commandExecute.class.getDeclaredField("errStorage");
            f.setAccessible(true);
            return (List<String>) f.get(null);
        } catch (Exception e) {
            return List.of("(could not read commandExecute.errStorage: " + e + ")");
        }
    }

    // ---------------------------------------------------------------------
    // Coverage guard
    // ---------------------------------------------------------------------

    /// Fails if a concrete Interface implementor exists that isn't registered above,
    /// so new obfuscators can't be added without a test.
    @Test
    void everyInterfaceImplementorIsCovered() throws Exception {
        Set<Class<?>> covered = Set.of(Bytecode.class, ProGuard.class, Aidsfuscator.class);

        Set<Class<?>> found = new HashSet<>();
        Path dir = Path.of("target/classes/ObfuscationManager");
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".class"))::iterator) {
                Class<?> c = Class.forName(
                        "ObfuscationManager." + p.getFileName().toString().replace(".class", ""));
                if (Interface.class.isAssignableFrom(c)
                        && c != Interface.class
                        && !c.isInterface()
                        && !Modifier.isAbstract(c.getModifiers())) {
                    found.add(c);
                }
            }
        }

        assertEquals(found, covered,
                "Every concrete ObfuscationManager.Interface implementor must be registered in this "
                        + "suite (bytecodeObfuscators/externalObfuscators/end-to-end). Found: " + found);
    }
}