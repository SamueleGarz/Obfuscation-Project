package BytecodeIteration.Detection.ClassTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;

import java.util.HashMap;

public class Count extends Abstract{

    private final int REPETITION_THRESHOLD;

    public Count(int api, ClassVisitor classVisitor, JarEntryData jarEntryData, InitiateMethodTraveller methodTraveller, int threshold) {
        super(api, classVisitor, jarEntryData, methodTraveller, threshold);
        this.REPETITION_THRESHOLD=threshold;
    }

    HashMap<String,Integer> wordCount=new HashMap<>();

    @Override
    public void visit(int version,
                      int access,
                      String name,
                      String signature,
                      String superName,
                      String[] interfaces){
        if (!name.isBlank()) {
            wordCount.merge(name, 1, Integer::sum);
        }
        if (!superName.isBlank()) {
            wordCount.merge(superName, 1, Integer::sum);
        }
        for(String nameInterface: interfaces){
            if (!nameInterface.isBlank()) {
                wordCount.merge(nameInterface, 1, Integer::sum);
            }
        }
        super.visit(version,access,name,signature,superName,interfaces);
    }

    @Override
    public FieldVisitor visitField(int access,
                                   String name,
                                   String descriptor,
                                   String signature,
                                   Object value){
        //this threshold is set in accordance with the paper "Detection of Obfuscation in Java Malware" by "Renuka Kumara, Anand Raj Essar Vaishakh"
        if(!name.isBlank()){
            wordCount.merge(name,1,Integer::sum);
        }
        return super.visitField(access,name,descriptor,signature,value);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions){
        MethodVisitor base=super.visitMethod(access,name,descriptor,signature,exceptions);
        if (!name.isBlank()) {
            wordCount.merge(name, 1, Integer::sum);
        }

        return methodTraveller.create(this.api,base,this.detectionData, name+"-"+descriptor, threshold);
    }

    @Override
    public void visitEnd(){
        if(!wordCount.isEmpty()){
            for(String key: wordCount.keySet()){
                if(wordCount.get(key)>REPETITION_THRESHOLD){
                    this.detectionData.addPayload(detectionData.entryName,wordCount.get(key).toString(),"Count_Class_Visitor");
                }
            }
        }
        super.visitEnd();
    }
}
