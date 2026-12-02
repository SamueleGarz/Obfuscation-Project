package BytecodeIteration.Detection.MethodTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;

public class Length extends Abstract{
    private final int LENGTH_THRESHOLD;

    public Length(int api, MethodVisitor methodVisitor, JarEntryData dd, String methodName, int threshold) {
        super(api, methodVisitor, dd, methodName, threshold);
        this.LENGTH_THRESHOLD=threshold;
    }


    @Override
    public void visitFieldInsn(int opcode,
                               String owner,
                               String name,
                               String descriptor){
        if(!name.isBlank()){
            if(name.length()<LENGTH_THRESHOLD){
                this.detectionData.addPayload(methodName,name,"Field_"+owner);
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
            if(name.length()<LENGTH_THRESHOLD ){
                this.detectionData.addPayload(methodName,name,"Method_"+owner);

            }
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
            if(name.length()<LENGTH_THRESHOLD ){
                this.detectionData.addPayload(methodName,name,"Dynamic");

            }
        }
        String handleName=bootstrapMethodHandle.getName();
        if(!handleName.isBlank()){
            if(handleName.length()<LENGTH_THRESHOLD ){
                this.detectionData.addPayload(methodName,name,"Handle");

            }
        }
        super.visitInvokeDynamicInsn(name,descriptor,bootstrapMethodHandle,bootstrapMethodArguments);
    }

    @Override
    public void visitLdcInsn(Object value){
        if(value instanceof Handle){
            String name=((Handle) value).getName();
            if(!name.isBlank()){
                if(name.length()<LENGTH_THRESHOLD ){
                    this.detectionData.addPayload(methodName,name,"HandleLdc");
                }
            }
        }
        super.visitLdcInsn(value);
    }

    //the paper I am basing this on technically does not include local variables, therefore it should be excluded
//    @Override
//    public void visitLocalVariable(String name,
//                                   String descriptor,
//                                   String signature,
//                                   Label start,
//                                   Label end,
//                                   int index) {
//        if (!name.isBlank()) {
//            if (name.length() < LENGTH_THRESHOLD && !wordCount.containsKey(name)) {
//                this.detectionData.addPayload(methodName,name,"LocalVariable");
//
//            }
    ////            fieldCount++;
    ////            totalLengthField += name.length();
//            wordCount.merge(name, 1, Integer::sum);
//        }
//        super.visitLocalVariable(name,descriptor,signature,start,end,index);
//    }


}
