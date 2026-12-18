package ObfuscationManager;

import BytecodeIteration.Injection.ClassTraveller.Abstract;
import JarTools.InjectionData;
import JarTools.JarEntryData;
import Main.Helper;
import PayloadGenerators.PayloadData;
import PayloadGenerators.Interface;
import org.objectweb.asm.MethodVisitor;

import java.io.BufferedOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.function.Consumer;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

public class Bytecode extends BytecodeAbstract {

    private final List<Interface<Consumer<MethodVisitor>>> payloadGenerators;
    private final List<InjectionMethods.Interface> injectionMethods;
    private final List<String> bases;
    private final String prefix;
    private final boolean willObfuscate;

    /// This class takes a series of generators to produce a payload to be consumed inside a method traveller's insert code.
    ///
    /// @param ict              the class traveller to be used for the bytecode insertion
    /// @param methodTraveller  the method traveller to be used for the bytecode insertion
    /// @param generators       the list of generators to be used to produce payloads.
    /// @param injectionMethods the list of injection methods. Each generator will be associated with an injectionMethod. If there are fewer methods than generators, the last method will be used for all remaining generators.
    /// @param bases            as above, list of strings to be passed to the generators. If fewer are passed, the last one will be repeated.
    /// @param prefix           The suffix to be used when naming the jars produced by the instance
    public Bytecode(InitiateClassTraveller ict, Abstract.InitiateMethodTraveller methodTraveller, List<Interface<Consumer<MethodVisitor>>> generators, List<InjectionMethods.Interface> injectionMethods, List<String> bases, String prefix, boolean willObfuscate, String folder) {
        super(ict, methodTraveller);
        this.payloadGenerators=generators;
        this.injectionMethods=injectionMethods;
        this.bases=bases;
        this.willObfuscate = willObfuscate;
        this.prefix=folderExists(folder)+prefix;
    }

    public String folderExists(String folder){
        String temp="";
        if(!folder.isBlank()){
            try {
                Files.createDirectories(Path.of(System.getProperty("data.dir","data")+"/Jars/"+folder));
                temp=folder+"/";
            } catch (Exception e){
                Helper.printRed("Exception arose while creating the Folder \""+folder+"\" for the jars repositories in injection Bytecode:\n"+e);
                temp="";
            }
        }
        return temp;
    }

    @Override
    public void inject(JarFile jar, InjectionData data) {
        if(data.main.isEmpty()) return;
        try(JarOutputStream out=new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of("data/Jars/"+ prefix +"---"+data.source.toString().replace("/","_")+"---"+Path.of(jar.getName()).getFileName()))))){
            //reset before a new loop to ensure accuracy
            for (InjectionMethods.Interface injectionMethod:injectionMethods){
                injectionMethod.initiate();
            }
            Enumeration<JarEntry> entries= jar.entries();
            while(entries.hasMoreElements()){
                JarEntry entry=entries.nextElement();
                //ASM loop where the produced payloads are consumed
                if(entry.getRealName().endsWith(".class")){
                    //List of payloads to inject in the entry
                    List<PayloadData<Consumer<MethodVisitor>>> classPayloads=new ArrayList<>();

                    //Check for applicability and if valid add it
                    for(int i=0, j=0, l=0; i<payloadGenerators.size();i++){
                        if(injectionMethods.get(j).isConditionTrue(entry,data)){
                            classPayloads.add(payloadGenerators.get(i).producePayload(bases.get(l)));
                        }
                        if(j+1<injectionMethods.size()) j++;
                        if(l+1<bases.size()) l++;
                    }

                    try(InputStream classStream= jar.getInputStream(entry)){
                        JarEntryData entryData=new JarEntryData(entry.getRealName());
                        byte[] res=explore(classStream.readAllBytes(), classPayloads, entryData);
                        out.putNextEntry(new JarEntry(entry.getName()));
                        out.write(res);
                        out.closeEntry();

                        entryData.result="data/Jars/"+ prefix +"---"+data.source.toString().replace("/","_")+"---"+Path.of(jar.getName());
                        entryData.score=willObfuscate ? 1 : 0;

                        data.addEntry(entryData);
                    }catch (Exception e){
                        Helper.printRed("\tError (Injection): Exception arose on the inputStream of "+entry.getRealName()+":\n"+e);
                    }

                    //Reset all the methods
                    for (InjectionMethods.Interface injectionMethod:injectionMethods){
                        injectionMethod.reset();
                    }

                }else{
                    out.putNextEntry(entry);
                    out.closeEntry();
                }
            }
        } catch (Exception e) {
            Helper.printRed("\tError (Injection): Exception arose while creating the JarOutputStream for "+Path.of(jar.getName()).getFileName()+": \n"+e);
        }
    }

}
