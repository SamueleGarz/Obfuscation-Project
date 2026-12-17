package BuildTools;

import Main.Helper;
import Main.commandExecute;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class BuildMaven implements BuilderInterface{
    ///Maven presence indicators
    public static final List<String> INDICATOR_FILEs =List.of("pom.xml");

    private Path builderLocation=null;


    @Override
    public BuildData apply(File target) {
        if(!Helper.isValidDir(target)) return new BuildData();
        if(isApplicable(target)){
            if(wrapperExists(target)){
                return buildWithWrapper(target);
            }else{
                if (isBuildToolPresent()){
                    return buildWithoutWrapper(target);
                }
            }
        }
        return new BuildData(target.toPath(),false, BuildType.OTHER);
    }

    @Override
    public boolean isApplicable(File target) {
        if(!Helper.isValidDir(target)) return false;
        return INDICATOR_FILEs.stream().anyMatch(n -> Files.exists(Paths.get(target + "/" + n)));
    }

    @Override
    public boolean wrapperExists(File target) {
        if(!Helper.isValidDir(target)) return false;
        return Files.exists(Paths.get(target.getPath().concat("/mvnw")));
    }

    @Override
    public BuildData buildWithWrapper(File target) {
        if (commandExecute.runComm(target,new String[]{"./mvnw","clean","package"},null) == 0) {
            return new BuildData(target.toPath(),true, BuildType.MAVEN);
        }else{
            return new BuildData(target.toPath(),false, BuildType.MAVEN);
        }
    }

    @Override
    public boolean isBuildToolPresent() {
        boolean found=false;
        try(Stream<Path> paths=Files.walk(Path.of("tools/Maven"))){
            java.util.Optional<Path> result =paths.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().equals("mvn")).findFirst();
            found=result.isPresent();
            if(found){
                this.builderLocation=result.get().toAbsolutePath();
            }
        }catch (Exception e){
            Helper.printRed("Error: an issue occurred during the check for the presence of Gradle in tools");
        }
        return found;
    }

    @Override
    public BuildData buildWithoutWrapper(File target) {
        BuildData ret=new BuildData(target.toPath(),false, BuildType.MAVEN);

        String outpFile="/tmp/cp"+target.getName().replace("/","").replace(".","")+".txt";

        if (commandExecute.runComm(target,new String[]{builderLocation.toString(),"-B", "package", "-DskipTests"},null) == 0) {
            if(commandExecute.runComm(target,new String[]{builderLocation.toString(),"-B", "dependency:build-classpath", "-Dmdep.outputFile="+outpFile, "-DincludeScope=compile"},"")==0){
                ret.builds=true;

                if(Files.exists(Path.of(outpFile))){
                    try{
                        String cp=Files.readString(Path.of(outpFile)).trim();
                        for(String entry: cp.split(Pattern.quote(File.pathSeparator))){
                            if(entry.isBlank()) continue;
                            ret.dependenciesData.add(entry);
                        }
                    } catch (Exception e) {
                        Helper.printRed("Error Maven builder: cannot read outp file "+outpFile+":\n"+e);
                    }
                }

            }
        }
        try{
            Files.deleteIfExists(Path.of(outpFile));
        }catch (Exception e){
            Helper.printRed("Error Maven builder: cannot read delete file "+outpFile+":\n"+e);
        }
        return ret;
    }

    public BuildMaven(){
        try {
            Files.createDirectories(Path.of(System.getProperty("tools.dir","tools")+"/Maven"));}
        catch (Exception e){
            Helper.printRed("Exception arose while creating the Maven tool repository:\n"+e);
        }
    }
}
