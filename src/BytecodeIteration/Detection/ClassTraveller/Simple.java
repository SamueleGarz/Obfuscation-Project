package BytecodeIteration.Detection.ClassTraveller;

import JarTools.JarEntryData;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;

public class Simple extends Abstract {

    public Simple(int api, ClassVisitor classVisitor, JarEntryData dd, InitiateMethodTraveller methodTraveller, int threshold) {
        super(api, classVisitor, dd, methodTraveller, threshold);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions){
        MethodVisitor base=super.visitMethod(access,name,descriptor,signature,exceptions);
        return methodTraveller.create(this.api,base,this.detectionData, name+"-"+descriptor, threshold);
    }
}
