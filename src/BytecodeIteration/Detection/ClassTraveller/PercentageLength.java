package BytecodeIteration.Detection.ClassTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;

public class PercentageLength extends Abstract{

    private final int LENGTH_THRESHOLD;
    public int total=0;
    public int positive=0;

    public PercentageLength(int api, ClassVisitor classVisitor, JarEntryData jarEntryData, InitiateMethodTraveller methodTraveller, int threshold) {
        super(api, classVisitor, jarEntryData, methodTraveller, threshold);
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
            total++;
            if (name.length() < LENGTH_THRESHOLD) {
                positive++;
                this.detectionData.addPayload(detectionData.entryName,name,"Percent_Length_Class_Visitor-ClassName");
            }
        }
        if (!superName.isBlank()) {
            total++;
            if (superName.length() < LENGTH_THRESHOLD) {
                positive++;
                this.detectionData.addPayload(detectionData.entryName,superName,"Percent_Length_Class_Visitor-ClassSuperName");

            }
        }
        for(String nameInterface: interfaces){
            if (!nameInterface.isBlank()) {
                total++;
                if (nameInterface.length() < LENGTH_THRESHOLD ) {
                    positive++;
                    this.detectionData.addPayload(detectionData.entryName,nameInterface,"Percent_Length_Class_Visitor-ClassInterfacerName");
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
            total++;
            if(name.length()<LENGTH_THRESHOLD){
                positive++;
                this.detectionData.addPayload(detectionData.entryName,name,"Percent_Length_Class_Visitor-ClassField");
            }
        }
        return super.visitField(access,name,descriptor,signature,value);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions){
        MethodVisitor base=super.visitMethod(access,name,descriptor,signature,exceptions);
        if (!name.isBlank()) {
            total++;
            if (name.length() < LENGTH_THRESHOLD) {
                positive++;
                this.detectionData.addPayload(detectionData.entryName,name,"Length_Class_Visitor-MethodName");

            }
        }
        BytecodeIteration.Detection.MethodTraveller.Abstract method=methodTraveller.create(this.api,base,this.detectionData, name+"-"+descriptor, threshold);
        //this was reading 0oes
        if(method instanceof BytecodeIteration.Detection.MethodTraveller.PercentageLength){
            ((BytecodeIteration.Detection.MethodTraveller.PercentageLength) method).updateVar=(t,p)->{
                this.positive+=p;
                this.total+=t;
            };
//            total+=((BytecodeIteration.Detection.MethodTraveller.PercentageLength) method).total;
//            positive+=((BytecodeIteration.Detection.MethodTraveller.PercentageLength) method).positive;
        }
        return method;
    }

    @Override
    public void visitEnd(){
        if(total!=0) detectionData.score= Math.round((float)positive*100/total);
        else detectionData.score=0;
        detectionData.source="Percentage";
        super.visitEnd();
    }

}
