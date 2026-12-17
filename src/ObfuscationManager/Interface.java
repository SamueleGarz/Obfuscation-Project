package ObfuscationManager;

import JarTools.InjectionData;

import java.util.jar.JarFile;

public interface Interface {
    /// Pass a jarEntry to iterate and inject based on some criteria
    /// @param jar The JarFile to target for inject
    /// @param data The InjectionData to take data for injection from
    void inject(JarFile jar, InjectionData data);

    /// A call to check for the existence of a directory. If present, return the folder var, otherwise and empty string
    /// @param folder the folder that should exist under /Jars
    /// @return either folder or an empty string
    String folderExists(String folder);
}
