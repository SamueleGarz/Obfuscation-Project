package DetectionManager;

import BytecodeIteration.Detection.ClassTraveller.Abstract;
import JarTools.DetectionData;
import JarTools.JarEntryData;
import Main.Helper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class Bytecode extends BytecodeAbstract {

    public Bytecode(InitiateClassTraveller ict, Abstract.InitiateMethodTraveller methodTraveller, String identifier, int detectionThreshold, int visitorThreshold) {
        super(ict, methodTraveller, identifier, detectionThreshold,visitorThreshold);
    }

    @Override
    public void detect(JarFile jar, DetectionData data) {
        String type="";
        Enumeration<JarEntry> entries= jar.entries();
        List<JarEntryData> dummy=new ArrayList<>();
        while(entries.hasMoreElements()){
            JarEntry entry=entries.nextElement();
            if(entry.getRealName().endsWith(".class")){
                try(InputStream classStream= jar.getInputStream(entry)){
                    byte[] classBytes = classStream.readAllBytes();
                    dummy.add(explore(classBytes,entry.getRealName()));
                    if(type.isBlank()){
                        type=dummy.getFirst().source;
                    }
                }catch (Exception e){
                    Helper.printRed("\tError (Detection): Exception arose on the inputStream of "+entry.getRealName()+":\n"+e);
                }
            }
        }
        if(Objects.equals(type, "Percentage")){
            int tot=dummy.size();
            int sum=0;
            for(JarEntryData entry: dummy){
                sum+=entry.score;
                data.addEntry(entry);
            }
            //no need to check for tot because if type is percentage then at least one entry was seen
            if(sum>0){
                double median=(double) sum / tot;
                double pow=Math.pow(median-50,2);
                int res= Math.toIntExact(Math.round(pow / 25));
//                Helper.printResultCyan(this.identifier+"_res:", String.valueOf(res));
//                Helper.printResultCyan(this.identifier+"_sum:", String.valueOf(sum));
//                Helper.printResultCyan(this.identifier+"_tot:", String.valueOf(tot));
//                Helper.printResultCyan(this.identifier+"_size:", String.valueOf(dummy.size()));
//                Helper.printResultCyan(this.identifier+"_name",jar.getName());
                data.addResult( res > detectionThreshold ? "Positive" : "Negative", res, this.identifier);
            }else{
                data.addResult( "Negative", 0, this.identifier);

            }

        }else{
            //this works on the assumption that payloads are only added on positive matches

            int totalSize=0;

            for(JarEntryData entry: dummy){
                data.addEntry(entry);
                totalSize+=entry.payloadSize();
            }

            data.addResult( totalSize> detectionThreshold ? "Positive" : "Negative", totalSize, this.identifier);

        }
//        switch (type){
//            case "Percentage":
//
//                break;
//            default:
        //        //this works on the assumption that payloads are only added on positive matches

//                int totalSize=0;
//
//                for(JarEntryData entry: dummy){
//                    data.addEntry(entry);
//                    totalSize+=entry.payloadSize();
//                }
//
//                data.addResult( totalSize> detectionThreshold ? "Positive" : "Negative", totalSize, this.identifier);
//                break;
//        }
//
    }
}
