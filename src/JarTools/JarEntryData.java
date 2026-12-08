package JarTools;

import Main.Helper;

import java.util.ArrayList;
import java.util.List;

public class JarEntryData {
    public String entryName;

    ///The result of the operation
    ///In the case of Detection, whether obfuscation is present or not for example
    public String result="";

    public int score=0;

    public String source="";

    private record payloadData(String location, String value, String type) {
        public String returnValues() {
                return "{\"location\":\"" + location + "\", \"value\":\"" + value + "\", \"type\":\"" + type + "\"}";
        }
    }
    List<payloadData> payload =new ArrayList<>();

    public int payloadSize(){return this.payload.size();}

    public void addPayload(String location, String value, String type){
        if(payload ==null || location.isBlank() || value.isBlank() || type.isBlank()) return;
        try{
            payload.add(new payloadData(location, value, type));
        }catch (Exception e){
            Helper.printRed("Error (JarFile): Unable to add to the payload list the payload from: "+location+": "+e);
        }
    }

    public JarEntryData(){
        entryName ="";
        payload =null;
    }

    public JarEntryData(String name){
        this.entryName=name;
    }


    /// Should return something like:
    ///
    ///  {
    ///
    /// "name": "\<name\>",
    /// "result": "\<result\>",
    /// "score": "\<score\>",
    ///
    /// "payloads": [
    ///
    ///     { payload }, ..., {payload}
    ///
    /// ]}
    public String payloadsToJson(){
        String ret="{\"name\":\""+this.entryName+"\"";
        //only together they mean anything
        if(!result.isBlank()){
            ret=ret.concat(",\"result\":\""+this.result+"\",\"score\":\""+this.score+"\"");
        }
        ret=ret.concat(",\"payloads\":[");
        if(payload==null || payload.isEmpty()) return ret.concat("]}");

        boolean notSingle=false;

        for(payloadData a: payload){
            if(notSingle) ret=ret.concat(",");
            ret=ret.concat(a.returnValues());
            notSingle=true;
        }

        return ret.concat("]}");
    }
}
