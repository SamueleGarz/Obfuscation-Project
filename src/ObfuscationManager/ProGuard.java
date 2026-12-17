package ObfuscationManager;

import JarTools.InjectionData;
import JarTools.JarEntryData;
import Main.Helper;
import Main.commandExecute;
import org.apache.maven.artifact.versioning.ComparableVersion;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class ProGuard implements Interface {

    private final String prefix;
    private final String settings;

    private final boolean willObfuscate;

    private HashMap<String, List<GenericStorageStringBool>> dependencies;
    private HashMap<String, GenericStorageStringBool> versionControl;
    private List<String> visited;

    /// Generates jars using ProGuard
    ///
    /// @param prefix the prefix for the output jar
    /// @param settings the extra settings to pass to ProGuard for the creation of jars
    /// @param willObfuscate true if the method will produce an obfuscated / partially obfuscated result
    /// @param folder folder in which to place the results under /Jars
    public ProGuard(String prefix, String settings, boolean willObfuscate, String folder){
        this.prefix = folderExists(folder)+prefix;
        this.settings=settings;
        this.willObfuscate=willObfuscate;
    }


    private void recursiveRead(String key, List<String> list){
        if(dependencies.containsKey(key) && !visited.contains(key)){
            for(GenericStorageStringBool val: dependencies.get(key)){
                if(val.check){
                    list.add(val.value);
                }else{
                    recursiveRead(val.value,list);
                }
            }
        }
    }

    public String folderExists(String folder){
        String temp="";
        if(!folder.isBlank()){
            try {
                Files.createDirectories(Path.of(System.getProperty("data.dir","data")+"/Jars/"+folder));
                temp=folder+"/";
            } catch (Exception e){
                Helper.printRed("Exception arose while creating the Folder \""+folder+"\" for the jars repositories in injection Proguard:\n"+e);
                temp="";
            }
        }
        return temp;
    }

    public void writeToConfig(JarFile jar, InjectionData data, String configName){
        try(FileWriter writer=new FileWriter(configName)){
            if(this.settings.startsWith("-")) writer.write(settings+"\n");
            writer.write("-injars "+Path.of(jar.getName()).toAbsolutePath()+"\n-outjars "+Path.of("data/Jars/"+ prefix +"---"+data.source.toString().replace("/","_")+"---"+Path.of(jar.getName()).getFileName()).toAbsolutePath()+"\n");
            for(String entry: data.main){
                writer.write("-keep class "+entry.strip().replace(".class","").replace("/",".")+"\n");
            }
//            writer.write("-dontwarn\n-dontnote\n");

            int version=-44;
            try(ZipFile zip= new ZipFile(Path.of(jar.getName()).toFile())){
                for(String entry: data.main){
                    ZipEntry e = zip.getEntry(entry);
                    if(e!=null){
                        try(DataInputStream in = new DataInputStream(zip.getInputStream(e))){
                            in.skipBytes(4);
                            in.readUnsignedShort();
                            int temp=in.readUnsignedShort();
                            if(temp>0){
                                version+=temp;
                                break;
                            }
                        }
                    }

                }
            }catch (Exception e){
                Helper.printRed("Error in ProGuard ZipFile reading for jar "+jar.getName()+":\n"+e);
            }

            String libPath=System.getProperty("user.dir");
            String jdkPath=null;
            if(version>0){
                if (version<=17) {
                    if(Files.exists(Path.of(libPath+"/lib/JDKs/jdk-17.0.2"))){
                        jdkPath=libPath+"/lib/JDKs/jdk-17.0.2";
                    }else{
                        Helper.printRed("ProGuard: Could not find lib/jdk-17.0.2");
                    }
                }else if (version<=20){
                    if(Files.exists(Path.of(libPath+"/lib/JDKs/jdk-20.0.2"))){
                        jdkPath=libPath+"/lib/JDKs/jdk-20.0.2";
                    }else{
                        Helper.printRed("ProGuard: Could not find lib/jdk-20.0.2");
                    }
                }else if(version<=25){
                    if(Files.exists(Path.of(libPath+"/lib/JDKs/jdk-25.0.2"))){
                        jdkPath=libPath+"/lib/JDKs/jdk-25.0.2";
                    }else{
                        Helper.printRed("ProGuard: Could not find lib/jdk-25.0.2");
                    }
                }else{
                    Helper.printRed("Error ProGuard: missing jdk for major version: "+version);
                    return;
                }
                Path jmods = Path.of(jdkPath+"/jmods");
                File[] jmodFiles=new File(jmods.toUri()).listFiles();
                if(jmodFiles!=null){
                    for(File jmodFile: jmodFiles){
                        if(jmodFile.toString().endsWith(".jmod")){
                            writer.write("-libraryjars "+jmodFile.toString().concat("(!**.jar;!module-info.class)")+"\n");
                        }
                    }
                }
            }


            if(!data.dependencies.isEmpty()){
                //escape from name/build/lib/
                Path name=Path.of(jar.getName()).toAbsolutePath().getParent().getParent().getParent();
                String obj=":";
                //this should just leave in temp the value that are also used in Gradle, matching the ProjectPath that follows CP
                String temp=data.source.toAbsolutePath().relativize(name).toString();
                if(!temp.isEmpty()) obj+=temp.replace(File.separatorChar,':');

                //In this case, check is used with false=DEP, true=CP
                this.dependencies=new HashMap<>();
                this.versionControl=new HashMap<>();

                //avoid duplicates
                for(String a: data.dependencies.stream().distinct().toList()){

                    if(a.startsWith("CP") || a.startsWith("DEP")){
                        String[] parts=a.split("\t",3);
                        //something was wrong with the format / it's not a valid entry considering the fact that it should be CP\tProjectPath\tJarPath
                        if(parts.length<3) continue;
                        if(!parts[2].endsWith(".jar") && parts[0].startsWith("CP")){
                            if(!Files.exists(Path.of(parts[2]))){
                                continue;
                            }
                        }

                        String projectPath=parts[1];

                        if(parts[0].startsWith("CP") && parts[2].endsWith(".jar") && parts[2].substring(parts[2].lastIndexOf("/")).contains("-")){
                            String depName=parts[2].substring(parts[2].lastIndexOf("/"), parts[2].lastIndexOf("-"));

                            if(versionControl.containsKey(depName)){
                                GenericStorageStringBool old=versionControl.get(depName);
                                try{
                                    ComparableVersion newV=new ComparableVersion(parts[2].substring(parts[2].indexOf("-", parts[2].lastIndexOf("/"))+1,parts[2].lastIndexOf(".")));
                                    ComparableVersion oldV=new ComparableVersion(old.value.substring(old.value.indexOf("-", old.value.lastIndexOf("/"))+1,old.value.lastIndexOf(".")));

                                    if(old.value.contains("-all.jar") && !parts[2].contains("-all.jar") && newV.compareTo(oldV)==0){
                                        old.value=parts[2];
                                    }
                                    if(newV.compareTo(oldV)>0){
                                        //new is newer
                                        old.value=parts[2];
                                    }
                                } catch (Exception e) {
                                    Helper.printRed("Error on proguard Maven Version comparison on old: "+
                                            old.value.substring(old.value.lastIndexOf("/"),old.value.indexOf("-", old.value.lastIndexOf("/")))+
                                            " \nnew: "+
                                            old.value.substring(old.value.lastIndexOf("/"),old.value.indexOf("-", old.value.lastIndexOf("/")))+
                                            "\n Log: "+e);
                                }
                            }else{
                                versionControl.put(depName,new GenericStorageStringBool(parts[2],true));
                            }

                            if(dependencies.containsKey(projectPath)){
                                dependencies.get(projectPath).add(versionControl.get(depName));
                            }else{
                                dependencies.put(projectPath,new ArrayList<>());
                                dependencies.get(projectPath).add(versionControl.get(depName));
                            }

                        }else{
                            if(dependencies.containsKey(projectPath)){
                                dependencies.get(projectPath).add(new GenericStorageStringBool(parts[2],parts[0].startsWith("CP")));
                            }else{
                                dependencies.put(projectPath,new ArrayList<>());
                                dependencies.get(projectPath).add(new GenericStorageStringBool(parts[2],parts[0].startsWith("CP")));
                            }
                        }


                    } else if(a.startsWith("DIR")){
                        String[] parts=a.split("\t",3);
                        //something was wrong with the format / it's not a valid entry considering the fact that it should be CP\tProjectPath\tJarPath
                        if(parts.length<3) continue;
                        String key=":"+Path.of(parts[2]).toAbsolutePath().relativize(name).toString().replace(File.separatorChar,':');
                        if(dependencies.containsKey(key)){
                            dependencies.get(key).add(new GenericStorageStringBool(parts[1],false));
                        }else{
                            dependencies.put(key,new ArrayList<>());
                            dependencies.get(key).add(new GenericStorageStringBool(parts[1],false));
                        }
                    }
                    else{
                        writer.write("-libraryjars "+a+"\n");
                    }
                }

                List<String> toWrite=new ArrayList<>();
                this.visited=new ArrayList<>();

                for(String key:dependencies.keySet()){
                    if(key.equals(obj) || key.equals(":")){
                        visited.add(key);
                        for(GenericStorageStringBool val: dependencies.get(key)){
                            if(val.check){
                                toWrite.add(val.value);
                            }else{
                                recursiveRead(val.value,toWrite);
                            }
                        }
                    }
                }

                for(String a:toWrite.stream().distinct().toList()){
                    writer.write("-libraryjars "+a+"\n");
                }
            }
        }catch (Exception e){
            Helper.printRed("Error during ProGuard injection into "+jar.getName()+":\n"+e);
        }
    }

    @Override
    public void inject(JarFile jar, InjectionData data) {
        //if there is no entry point there is no reason to inject since it's either an unsupported plugin type or a jar that was not build by me.
        //for the same reason,
        if(data.main.isEmpty()) return;

        //First, build the config.pro file
        String configName="data/Outputs/Injection/Proguard/config"+jar.toString().replace(".","").replace("@","")+".pro";
        writeToConfig(jar,data,configName);
        int res=commandExecute.runComm(new File(System.getProperty("user.dir")),new String[]{"java", "-Xmx2g", "-jar","lib/proguard-7.10.0/lib/proguard.jar","@"+configName},null);
        if ( res== 0) {
//            Helper.printResultCyan("\t\tOutput: ","worked");
            JarEntryData entryData=new JarEntryData();
            entryData.result="data/Jars/"+prefix+Path.of(jar.getName()).getFileName();
            entryData.score=willObfuscate ? 1 : 0;

            data.addEntry(entryData);
        }
    }
}
