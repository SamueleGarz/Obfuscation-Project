package BytecodeIteration.Injection.ClassTraveller;

import JarTools.JarEntryData;
import PayloadGenerators.PayloadData;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;

import java.util.List;
import java.util.function.Consumer;

public class Abstract extends ClassVisitor{

    ///Used to create a Abstract
    InitiateMethodTraveller methodTraveller;

    ///Payloads to inject somewhere in the bytecode
    List<PayloadData<Consumer<MethodVisitor>>> payloads;

    /// Used to make it so on creation of an instance of the class the constructor of a generic Abstract can be passed
    /// using Abstract::new
    @FunctionalInterface
    public interface InitiateMethodTraveller{
        BytecodeIteration.Injection.MethodTraveller.Abstract create(int api, MethodVisitor methodVisitor, String methodName, List<PayloadData<Consumer<MethodVisitor>>> payloads, JarEntryData data);
    }

    protected Abstract(int api, ClassVisitor classVisitor, List<PayloadData<Consumer<MethodVisitor>>> payloads, InitiateMethodTraveller methodTraveller, JarEntryData data) {
        super(api, classVisitor);
        this.methodTraveller=methodTraveller;
        this.payloads=payloads;
    }
}
