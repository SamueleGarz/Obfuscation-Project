import Main.Helper;
import Main.MainWorker;
import org.junit.jupiter.api.Test;

import Main.commandExecute;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class MainPackageTest {

    private final String commandExecDir="commands";

    //-1 otherwise if run on windows by default
    @EnabledOnOs({OS.LINUX, OS.MAC})
    @Test
    void runComm_Tests(@TempDir Path tmp) throws Exception{
        int retCode=commandExecute.runComm(null,new String[]{},"");

        assertEquals(-1, retCode, "with an empty / null target runCommand should return -1");
        assertTrue(commandExecute.outpStorage.isEmpty(),"with an empty / null target outpStorage should be empty but contains instead "+commandExecute.outpStorage);

        Path execDir=tmp.resolve("commands");
        Files.createDirectories(execDir);

        retCode=commandExecute.runComm(execDir.toFile(),new String[]{"sh", "-c", "echo hello"},"");
        assertEquals(0,retCode,"with a valid command, echo hello, runComm is expected to return 1");
        assertTrue(commandExecute.outpStorage.contains("hello"),"with a valid command, echo hello, the output should contain 'hello' but instead contains "+commandExecute.outpStorage);

        retCode=commandExecute.runComm(execDir.toFile(),new String[]{"sh", "-c", "echo \"$JAVA_HOME\""},"custom-jdk");
        assertEquals(0,retCode,"with a valid string for the jdk, $Java_HOME should have been readable via echo");
        assertTrue(commandExecute.outpStorage.contains("custom-jdk"),"with a valid string for the jdk, echo  $Java_HOME should have contained custom-jdk but instead contains "+commandExecute.outpStorage);
    }

    @Test
    void isValidDir_Test(@TempDir Path tmp){
        assertFalse(Helper.isValidDir(null), "isValidDir should return false when given a null dir");

        assertTrue(Helper.isValidDir(new File(".")), "isValidDir should return true when given a valid dir");
    }

    @Test
    void replaceAndHighlight_Test(){
        String base="this is a test string";
        String res=Helper.replaceAndHighlight(base,new String[]{"test"},new Helper.TextColors[]{Helper.TextColors.BLUE});
        assertTrue(res.contains(Helper.TextColors.BLUE.value+"test"+Helper.TextColors.RESET.value),"the string is expected to contain a word highlighted in blue followed by the RESET value after replacement");
    }

    @Test
    void loadBuilder_Test(){
        Main.MainWorker main=new MainWorker();
        main.loadBuilder();

        assertFalse(main.builders.isEmpty(),"builders should not be empty following a call to loadBuilders() (unless no builder was to be added)");

    }

}
