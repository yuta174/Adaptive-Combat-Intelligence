package dev.tensura.aci;

import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Modifier;

/** Resolve the optional public surface without loading a world or invoking a cast. */
public final class RestraintLinkageTest {
    static final String ROOT="com.github.hvnbael.trnightmare.";
    static Class<?> load(String name)throws Exception {
        var c=Class.forName(ROOT+name,false,RestraintLinkageTest.class.getClassLoader());
        if(!Modifier.isPublic(c.getModifiers()))throw new AssertionError(name);
        return c;
    }
    static void method(Class<?> c,String m,Class<?> result,Class<?>... args)throws Exception{
        var t=c.getMethod(m,args);
        if(!Modifier.isStatic(t.getModifiers()) || t.getReturnType()!=result)throw new AssertionError(m);
    }
    public static void main(String[] args)throws Exception {
        for(String[] row:new String[][]{
            {"Time","ChronoLock","lockTicks","gravity.GravityMagic","aimedEnemy","time."},
            {"Bubble","BubblePrison","durationTicks","earth.wood.WoodMagic","aimTarget","water.bubble."},
            {"Crystal","CrystalPrison","durationTicks","crystal.CrystalMagic","aimedEnemy","crystal."}}){
            String prefix="ability.magic.";
            load(prefix+row[5]+row[1]+"Magic");
            method(load(prefix+row[3]),row[4],LivingEntity.class,LivingEntity.class,double.class);
            var config=load("config.ability.magic.Nightmare"+row[0]+"MagicConfig");
            method(config,"get",config);
            var fields=config.getField(row[1]).getType();
            for(String f:new String[]{row[2],"castTicks","cooldown","range"})
                if(fields.getField(f).getType()!=(f.equals("range")?double.class:int.class))throw new AssertionError(f);
        }
        for(String helper:new String[]{"crystal.CrystalMagic","water.bubble.BubbleMagic"})
            method(load("ability.magic."+helper),"imprisoned",boolean.class,LivingEntity.class);
        var cfg=load("config.ability.skill.NightmareExtraSkillConfig").getField("SpacetimeManipulation").getType();
        cfg.getField("magiculeCostCleansePerSeverance");
        cfg.getField("cleanseCooldown");
        System.out.println("Three selector/config contracts, two prison queries and Spacetime config resolved");
    }
}
