package BytecodeIteration.Detection.ClassTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;

public class SimpleLength extends Abstract{
    private final int LENGTH_THRESHOLD;

    /// Used to detect the presence of identifiers (Method / handlers / Classes) names that are longer than threshold
    /// @param threshold Here, the SimpleLength Threshold for the detection of identifiers
    public SimpleLength(int api, ClassVisitor classVisitor, JarEntryData jarEntryData, InitiateMethodTraveller methodTraveller, int threshold) {
        super(api, classVisitor, jarEntryData, methodTraveller,threshold);
        this.LENGTH_THRESHOLD=threshold;
    }

    @Override
    public void visit(int version,
                      int access,
                      String name,
                      String signature,
                      String superName,
                      String[] interfaces){
        if (!name.isBlank()) {
            if (name.length() < LENGTH_THRESHOLD) {
                this.detectionData.addPayload(detectionData.entryName,name,"Length_Class_Visitor-ClassName");
            }
        }
        if (!superName.isBlank()) {
            if (superName.length() < LENGTH_THRESHOLD) {
                this.detectionData.addPayload(detectionData.entryName,superName,"Length_Class_Visitor-ClassSuperName");

            }
        }
        for(String nameInterface: interfaces){
            if (!nameInterface.isBlank()) {
                if (nameInterface.length() < LENGTH_THRESHOLD ) {
                    this.detectionData.addPayload(detectionData.entryName,nameInterface,"Length_Class_Visitor-ClassInterfacerName");
                }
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
        if(!name.isBlank()){
            if(name.length()<LENGTH_THRESHOLD){
                this.detectionData.addPayload(detectionData.entryName,name,"Length_Class_Visitor-ClassField");
            }
        }
        return super.visitField(access,name,descriptor,signature,value);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions){
        MethodVisitor base=super.visitMethod(access,name,descriptor,signature,exceptions);
        if (!name.isBlank()) {
            if (name.length() < LENGTH_THRESHOLD) {
                this.detectionData.addPayload(detectionData.entryName,name,"Length_Class_Visitor-MethodName");

            }
        }
        return methodTraveller.create(this.api,base,this.detectionData, name+"-"+descriptor, threshold);
    }

}
