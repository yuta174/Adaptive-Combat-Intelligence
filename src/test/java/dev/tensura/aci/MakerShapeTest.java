package dev.tensura.aci;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;

/** Pass the path to the catalog skills.tsv. Does not load the game. */
public final class MakerShapeTest {
    static void check(boolean pass){if(!pass)throw new AssertionError();}
    public static void main(String[] args) throws Exception {
        var byShape=new EnumMap<MakerShape,Integer>(MakerShape.class);
        var ids=new HashSet<String>();
        for(String line:Files.readAllLines(Path.of(args[0])).subList(1,1720)){
            String[] row=line.split("\t");
            check(ids.add(row[1]));
            String path=row[1].split(":",2)[1];
            var shape=MakerShape.resolve(path,path,row[3]);
            if(!row[1].startsWith("trnightmare:") || !path.contains("_make_")){
                check(shape==null);
                continue;
            }
            check(shape!=null && path.endsWith("_make_"+shape.name().toLowerCase(Locale.ROOT)));
            check(MakerShape.resolve(path,"wrong",row[3])==null);
            check(MakerShape.resolve(path,path,"not.the.native.Type")==null);
            byShape.merge(shape,1,Integer::sum);
        }
        check(ids.size()==1719 && byShape.size()==13);
        for(var value:byShape.values())check(value==8);
        check(MakerShape.validMultiplier(1.4f));
        for(float v:new float[]{0,-1,Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY})
            check(!MakerShape.validMultiplier(v));
        System.out.println("1719 catalog rows checked, 104 exact ID/type pairs, 13 shapes x 8 elements, negative cases passed");
    }
}
