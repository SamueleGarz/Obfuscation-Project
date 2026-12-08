package BytecodeIteration.Detection.MethodTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;

public class PercentageLength extends Abstract{

    private final int LENGTH_THRESHOLD;

    public int total=0;
    public int positive=0;

    public java.util.function.BiConsumer<Integer,Integer> updateVar;

    public PercentageLength(int api, MethodVisitor methodVisitor, JarEntryData jarEntryData, String methodName, int threshold) {
        super(api, methodVisitor, jarEntryData, methodName, threshold);
        this.LENGTH_THRESHOLD=threshold;
    }

    @Override
    public void visitFieldInsn(int opcode,
                               String owner,
                               String name,
                               String descriptor){
        if(!name.isBlank()){
            total++;
            if(name.length()<LENGTH_THRESHOLD){
                this.detectionData.addPayload(methodName,name,"Percent_Length_Method_Visitor-Field_"+owner);
                positive++;
            }
        }
        super.visitFieldInsn(opcode,owner,name,descriptor);
    }

    @Override
    public void visitMethodInsn(int opcode,
                                String owner,
                                String name,
                                String descriptor,
                                boolean isInterface){
        if(!name.isBlank()){
            total++;
            if(name.length()<LENGTH_THRESHOLD ){
                positive++;
                this.detectionData.addPayload(methodName,name,"Percent_Length_Method_Visitor-Method_"+owner);

            }
        }
        super.visitMethodInsn(opcode,owner,name,descriptor,isInterface);
    }

    @Override
    public void visitInvokeDynamicInsn(String name,
                                       String descriptor,
                                       Handle bootstrapMethodHandle,
                                       Object... bootstrapMethodArguments){
        if(!name.isBlank()){
            total++;
            if(name.length()<LENGTH_THRESHOLD ){
                positive++;
                this.detectionData.addPayload(methodName,name,"Percent_Length_Method_Visitor-Dynamic");

            }
        }
        String handleName=bootstrapMethodHandle.getName();
        if(!handleName.isBlank()){
            total++;
            if(handleName.length()<LENGTH_THRESHOLD ){
                positive++;
                this.detectionData.addPayload(methodName,name,"Percent_Length_Method_Visitor-Handle");

            }
        }
        super.visitInvokeDynamicInsn(name,descriptor,bootstrapMethodHandle,bootstrapMethodArguments);
    }

    @Override
    public void visitLdcInsn(Object value){
        if(value instanceof Handle){
            String name=((Handle) value).getName();
            if(!name.isBlank()){
                total++;
                if(name.length()<LENGTH_THRESHOLD ){
                    positive++;
                    this.detectionData.addPayload(methodName,name,"Percent_Length_Method_Visitor-HandleLdc");
                }
            }
        }
        super.visitLdcInsn(value);
    }

    @Override
    public void visitEnd(){
        if(updateVar!=null) updateVar.accept(total,positive);
        super.visitEnd();
    }
}
