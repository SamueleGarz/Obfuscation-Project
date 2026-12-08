package BytecodeIteration.Detection.MethodTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;

import java.util.HashMap;

public class Count extends Abstract{

    HashMap<String,Integer> wordCount=new HashMap<>();
    private final int REPETITION_THRESHOLD;


    public Count(int api, MethodVisitor methodVisitor, JarEntryData jarEntryData, String methodName, int threshold) {
        super(api, methodVisitor, jarEntryData, methodName, threshold);
        this.REPETITION_THRESHOLD=threshold;
    }

    @Override
    public void visitFieldInsn(int opcode,
                               String owner,
                               String name,
                               String descriptor){
        if(!name.isBlank()){
            wordCount.merge(name,1,Integer::sum);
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
            wordCount.merge(name,1,Integer::sum);
        }
        super.visitMethodInsn(opcode,owner,name,descriptor,isInterface);
    }

    ///TODO: parse the bootstrap method arguments?
    @Override
    public void visitInvokeDynamicInsn(String name,
                                       String descriptor,
                                       Handle bootstrapMethodHandle,
                                       Object... bootstrapMethodArguments){
        if(!name.isBlank()){
            wordCount.merge(name,1,Integer::sum);
        }
        String handleName=bootstrapMethodHandle.getName();
        if(!handleName.isBlank()){
            wordCount.merge(handleName,1,Integer::sum);
        }
        super.visitInvokeDynamicInsn(name,descriptor,bootstrapMethodHandle,bootstrapMethodArguments);
    }

    @Override
    public void visitLdcInsn(Object value){
        if(value instanceof Handle){
            String name=((Handle) value).getName();
            if(!name.isBlank()){
                wordCount.merge(name,1,Integer::sum);
            }
        }
        super.visitLdcInsn(value);
    }

    @Override
    public void visitEnd(){
        if(!wordCount.isEmpty()){
            for(String key: wordCount.keySet()){
                if(wordCount.get(key)>REPETITION_THRESHOLD){
                    this.detectionData.addPayload(methodName+" key",wordCount.get(key).toString(),"Count_Method_Visitor");
                }
            }
        }
        super.visitEnd();
    }
}
