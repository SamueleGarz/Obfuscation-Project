package BytecodeIteration.Injection.MethodTraveller;

import JarTools.JarEntryData;
import Main.Helper;
import PayloadGenerators.PayloadData;
import org.objectweb.asm.MethodVisitor;

import java.util.List;
import java.util.function.Consumer;

public class Simple extends Abstract {

    public Simple(int api, MethodVisitor methodVisitor, String name, List<PayloadData<Consumer<MethodVisitor>>> consumers, JarEntryData data) {
        super(api,methodVisitor,name,consumers,data);
    }

    @Override
    public void visitCode(){
        super.visitCode();
        if(payloads==null){
            return;
        }
        try{
            if (!payloads.isEmpty()){
                StringBuilder value= new StringBuilder();
                for(PayloadData<Consumer<MethodVisitor>> data:payloads){
                    value.append(data.value).append(";");
                    for (Consumer<MethodVisitor> payload: data.payload){
                        payload.accept(this);
                    }
                }
                injectionData.addPayload(methodName, value.toString(),"visitCode");
            }
        }catch (Exception e){
            Helper.printRed("Exception arose while injecting payload into"+methodName+":\n"+e);
        }
    }

}
