package ObfuscationManager;

import JarTools.InjectionData;
import JarTools.JarEntryData;
import Main.Helper;
import Main.commandExecute;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

/// Obfuscates jars with the external Aidsfuscator tool (https://github.com/LvStrnggg/aidsfuscator).
///
/// Like ProGuard, this is a wrapper around a third-party jar invoked on the command line.
/// Aidsfuscator reads a config.json / exclusions.json from a `workspace/` folder next to the
/// working directory and takes its input/output jar paths from the config's `in` / `out` keys
/// (those two are plain paths relative to the working directory; only config/exclusions get the
/// automatic `workspace/` prefix). This class writes both files per run, then launches the jar.
///
/// Requirements at runtime:
///   - lib/aidsfuscator/aidsfuscator.jar present
///   - the `java` on PATH is version 25+ (Aidsfuscator requires Java 25)
public class Aidsfuscator implements Interface {

    private static final String JAR_PATH = "lib/aidsfuscator/aidsfuscator.jar";

    private final String prefix;
    private final boolean willObfuscate;

    /// @param prefix        prefix for the produced jar under data/Jars/
    /// @param willObfuscate whether this configuration actually obfuscates (drives the score)
    public Aidsfuscator(String prefix, boolean willObfuscate) {
        this.prefix = prefix;
        this.willObfuscate = willObfuscate;
    }

    @Override
    public void inject(JarFile jar, InjectionData data) {
        // No entrypoint => either an unsupported plugin type or a jar we didn't build: skip,
        // exactly like ProGuard. This is also what keeps the tool from running needlessly.
        if (data.main.isEmpty()) return;

        try {
            Files.createDirectories(Path.of("data/Jars"));   // out's parent must exist
            Files.createDirectories(Path.of("workspace"));    // where config/exclusions live

            String in = normalize(Path.of(jar.getName()).toAbsolutePath());
            String out = normalize(Path.of("data/Jars/" + prefix + Path.of(jar.getName()).getFileName())
                    .toAbsolutePath());

            writeConfig(Path.of("workspace/config.json"), in, out);
            ensureExclusions(Path.of("workspace/exclusions.json"));

            int res = commandExecute.runComm(
                    new File(System.getProperty("user.dir")),
                    new String[]{"java", "-jar", JAR_PATH,
                            "--config=config.json", "--exclusions=exclusions.json"},
                    null);

            if (res == 0) {
                JarEntryData entryData = new JarEntryData();
                entryData.result = "data/Jars/" + prefix + Path.of(jar.getName()).getFileName();
                entryData.score = willObfuscate ? 1 : 0;
                data.addEntry(entryData);
            }
        } catch (Exception e) {
            Helper.printRed("Error during Aidsfuscator injection into " + jar.getName() + ":\n" + e);
        }
    }

    /// JSON needs forward slashes; this keeps the config valid on Windows too.
    private static String normalize(Path p) {
        return p.toString().replace('\\', '/');
    }

    private void ensureExclusions(Path p) throws Exception {
        if (!Files.exists(p)) {
            try (FileWriter w = new FileWriter(p.toFile())) {
                w.write("{}");
            }
        }
    }

    private void writeConfig(Path configPath, String in, String out) throws Exception {
        String config = CONFIG_TEMPLATE
                .replace("__IN__", in)
                .replace("__OUT__", out);
        try (FileWriter w = new FileWriter(configPath.toFile())) {
            w.write(config);
        }
    }

    /// The full config Aidsfuscator's ConfigLoader expects (every key must be present).
    /// Only `in` / `out` change per run; tune the transformer block to taste.
    private static final String CONFIG_TEMPLATE = """
            {
              "in": "__IN__",
              "out": "__OUT__",
              "libs": "libs/",
              "dictionary": "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ",
              "computeFrames": true,
              "watermark": "",
              "aggressiveOverload": true,
              "exclusionPresets": [],
              "transformers": {
                "trim": { "enabled": true, "classes": true, "fields": true, "methods": true },
                "renameFields": { "enabled": true, "preserveRecordNames": true, "keepSerializableNames": false, "prefix": "", "shuffle": true },
                "renameMethods": { "enabled": true, "prefix": "", "shuffle": true },
                "renameClasses": { "enabled": true, "prefix": "a.", "mixinPrefix": "b.", "renameSourceFile": true, "randomize": true },
                "localNames": { "enabled": true },
                "lineNumbers": { "enabled": true, "remove": true },
                "methodSalting": { "enabled": true },
                "classSalting": { "enabled": true, "unifyAccess": true },
                "fixConstants": { "enabled": true },
                "integerEncrypt": { "enabled": true, "excludeLowSignificant": true },
                "encryptStrings": { "enabled": true, "translateConcat": true, "minLength": 2 },
                "flowInts": { "enabled": true, "obfuscateLongs": true, "separateBlocks": true, "confuseFlow": true },
                "controlFlowFlatten": { "enabled": true, "useSalt": true },
                "controlFlowShuffle": { "enabled": true },
                "cleanDeadCode": { "enabled": true },
                "referenceObfuscate": { "enabled": true },
                "hashIntegrity": { "enabled": true }
              }
            }
            """;
}
