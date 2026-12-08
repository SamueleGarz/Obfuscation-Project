package JarTools;

import BytecodeIteration.Detection.ClassTraveller.Count;
import BytecodeIteration.Detection.ClassTraveller.PercentageLength;
import BytecodeIteration.Detection.ClassTraveller.SimpleLength;
import DetectionManager.Bytecode;
import DetectionManager.Interface;
import Main.Helper;

import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;

public class JarDetector {

    boolean VERBOSE=false;

    List<Interface> detectionMethods=new ArrayList<>();

    public JarDetector(){
//        detectionMethods.add(
//                new Bytecode(
//                        Simple::new,
//                        B64::new,
//                        "base64Detection"
//                ));
//        detectionMethods.add(
//                new Bytecode(
//                        SimpleLength::new,
//                        BytecodeIteration.Detection.MethodTraveller.SimpleLength::new,
//                        "SimpleLength",
//                        0,
//                        4
//                )
//                //visitor threshold= 3 based on the paper +1 for the <
//        );
//
//        detectionMethods.add(
//                new Bytecode(
//                        Count::new,
//                        BytecodeIteration.Detection.MethodTraveller.Count::new,
//                        "Count",
//                        0,
//                        33
//                )
//                //visitor threshold= 3 based on the paper +1 for the <
//        );
        detectionMethods.add(
                new Bytecode(
                        PercentageLength::new,
                        BytecodeIteration.Detection.MethodTraveller.PercentageLength::new,
                        "Percentage",
                        50,
                        4
                )
                //visitor threshold= 3 based on the paper +1 for the <
        );
    }

    /// Set the variable VERBOSE in the object
    /// @param verbose true or false boolean value
    public void setVERBOSE(boolean verbose){
        this.VERBOSE=verbose;
    }

    ///
    public void jarExplorer(DetectionData data){
        try(JarFile jar=new JarFile(data.filePath.toString())){
            for(Interface detectionManagerInterface :detectionMethods){
                detectionManagerInterface.detect(jar,data);
            }
        }catch (Exception e){
            Helper.printRed("\tError (Detection): Exception arose while opening the jarFile with Path "+data.filePath.toString()+": \n"+e);
        }
    }
}
