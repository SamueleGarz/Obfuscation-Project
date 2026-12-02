package DetectionManager;

import BytecodeIteration.Detection.ClassTraveller.Abstract;
import JarTools.DetectionData;
import JarTools.JarEntryData;
import Main.Helper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class DetectionManagerBytecode extends DetectionManagerBytecodeAbstract {

    public DetectionManagerBytecode(InitiateClassTraveller ict, Abstract.InitiateMethodTraveller methodTraveller, String identifier, int threshold) {
        super(ict, methodTraveller, identifier, threshold);
    }

    @Override
    public void detect(JarFile jar, DetectionData data) {
        Enumeration<JarEntry> entries= jar.entries();
        List<JarEntryData> dummy=new ArrayList<>();
        while(entries.hasMoreElements()){
            JarEntry entry=entries.nextElement();
            if(entry.getRealName().endsWith(".class")){
                try(InputStream classStream= jar.getInputStream(entry)){
                    byte[] classBytes = classStream.readAllBytes();
                    dummy.add(explore(classBytes,entry.getRealName()));
                }catch (Exception e){
                    Helper.printRed("\tError (Detection): Exception arose on the inputStream of "+entry.getRealName()+":\n"+e);
                }
            }
        }
        //this works on the assumption that payloads are only added on positive matches
        int totalSize=0;

        for(JarEntryData entry: dummy){
            data.addEntry(entry);
            totalSize+=entry.payloadSize();
        }

        data.addResult( totalSize>threshold ? "Positive" : "Negative", dummy.size(), this.identifier);

    }
}
