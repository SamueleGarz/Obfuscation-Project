package JarTools;

import Main.Helper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class DetectionData extends JarDataAbstract{
    public Path filePath;

    DetectionData(){
        this.filePath=null;
    }

    public DetectionData(Path filePath){
        this.filePath=filePath;
    }

    private record resultData(String result, int score, String source) {
        public String returnValues() {
            return "{\"result\":\"" + result + "\", \"score\":\"" + String.valueOf(score) + "\", \"source\":\"" + source + "\"}";
        }
    }
    List<DetectionData.resultData> results =new ArrayList<>();

    public void addResult(String location, int value, String type){
        if(results ==null || location.isBlank() || value<0 || type.isBlank()) return;
        try{
            results.add(new resultData(location, value, type));
        }catch (Exception e){
            Helper.printRed("Error (JarFile): Unable to add to the payload list the payload from: "+location+": "+e);
        }
    }

    public String getJson(){
        String ret="{\"filePath\":\""+filePath+"\",\"entryList\":[";
        boolean notSingle=false;
        for(JarEntryData a: entryList){
            if(notSingle) ret=ret.concat(",");
            ret=ret.concat(a.payloadsToJson());
            notSingle=true;
        }
        ret=ret.concat("],\"resultList\":[");

        if(results.isEmpty()) return ret.concat("]}");

        notSingle=false;

        for(resultData a: results){
            if(notSingle) ret=ret.concat(",");
            ret=ret.concat(a.returnValues());
            notSingle=true;
        }
        return ret.concat("]}");
    }

    @Override
    public void printNonEmpty(String prefix) {
        Helper.print(Helper.replaceAndHighlight(prefix+"- "+this.filePath.toString(),new String[]{"- "+this.filePath.toString()},new Helper.TextColors[]{Helper.TextColors.PURPLE_BG}));
        super.printNonEmpty(prefix);
    }

        @Override
    public void printAllEntries(String prefix){
        Helper.print(Helper.replaceAndHighlight(prefix+"- "+this.filePath.toString(),new String[]{"- "+this.filePath.toString()},new Helper.TextColors[]{Helper.TextColors.PURPLE_BG}));
        super.printAllEntries(prefix);
    }

}
