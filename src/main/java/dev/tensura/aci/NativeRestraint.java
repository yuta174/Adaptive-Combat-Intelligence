package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import java.lang.reflect.Method;

/** Single enemy chants. The addon alone owns payment, the captured target and expiry. */
enum NativeRestraint implements AciApi.Adapter {
    CLOCK("time.ChronoLockMagic","Time","ChronoLock","gravity.GravityMagic","aimedEnemy","lockTicks"),
    CRYSTAL("crystal.CrystalPrisonMagic","Crystal","CrystalPrison","crystal.CrystalMagic","aimedEnemy","durationTicks"),
    BUBBLE("water.bubble.BubblePrisonMagic","Bubble","BubblePrison","earth.wood.WoodMagic","aimTarget","durationTicks"),
    COFFIN("grimoire.GrimoireSpells$GlacialCoffin","Grimoire","GlacialCoffin",null,null,"durationTicks");

    private static final String ROOT="com.github.hvnbael.trnightmare.";
    private static final String MAGIC=ROOT+"ability.magic.";
    private final String type, school, section, selector, method, duration;
    NativeRestraint(String type,String school,String section,String selector,String method,String duration){
        this.type=type;this.school=school;this.section=section;this.selector=selector;this.method=method;this.duration=duration;
    }
    static NativeRestraint adapter(ManasSkillInstance i){
        if(!Settings.nightmaresMagic || Settings.legacyNativeAdapters
            || i.getSkillId()==null || !(i.getSkill() instanceof Magic))return null;
        NativeRestraint route=switch(i.getSkillId().toString()){
            case "trnightmare:chrono_lock" -> CLOCK;
            case "trnightmare:crystal_prison" -> CRYSTAL;
            case "trnightmare:bubble_prison" -> BUBBLE;
            case "trnightmare:glacial_coffin" -> COFFIN;
            default -> null;
        };
        return route!=null && (route==COFFIN?GrimoireCoffin.enabled():Settings.restraints) && i.getModes()==1 && i.getSkill().getClass().getName().equals(MAGIC+route.type)
            && StockCastOwnership.pinnedPair() && NightmaresSupport.matched()?route:null;
    }
    private static Class<?> api(String name)throws ClassNotFoundException {
        return Class.forName(name,false,NativeRestraint.class.getClassLoader());
    }
    private record Access(Method aim,Method config,Method crystal,Method bubble){}
    private volatile Access access;
    private Access binding()throws ReflectiveOperationException {
        if(access==null)access=new Access(
            selector==null?null:api(MAGIC+selector).getMethod(method,LivingEntity.class,double.class),
            api(ROOT+"config.ability.magic.Nightmare"+school+"MagicConfig").getMethod("get"),
            api(MAGIC+"crystal.CrystalMagic").getMethod("imprisoned",LivingEntity.class),
            api(MAGIC+"water.bubble.BubbleMagic").getMethod("imprisoned",LivingEntity.class));
        return access;
    }
    int durationTicks() {
        try {
            Object root=binding().config.invoke(null);
            Object cfg=root.getClass().getField(section).get(root);
            return cfg.getClass().getField(duration).getInt(cfg);
        } catch(ReflectiveOperationException|RuntimeException|LinkageError missing){return 0;}
    }
    public double range(Mob a,ManasSkillInstance i){
        try{
            Object root=binding().config.invoke(null);
            Object cfg=root.getClass().getField(section).get(root);
            Class<?> c=cfg.getClass();
            double reach=c.getField("range").getDouble(cfg);
            return reach>0 && reach<=64 && c.getField("cooldown").getInt(cfg)>0
                && c.getField(duration).getInt(cfg)>0 && c.getField("castTicks").getInt(cfg)>0?reach:0;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError missing){return 0;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var route=adapter(i);
        if(route==null || !VerifiedLanes.extendedActor(a,i))return false;
        var t=a.getTarget();
        if(t==null || (t.getClass()!=Zombie.class && t.getClass()!=Skeleton.class)
            || t.isBaby() || !t.onGround() || t.isInWaterOrBubble() || t.isInLava() || ((Mob)t).isNoAi())return false;
        double d=a.distanceToSqr(t),r=route.range(a,i);
        if(d<=16 || !(d<=r*r))return false;
        try{
            if(route==COFFIN && (GrimoireCoffin.threat(a)!=t || !route.safeCoffinDuration()))return false;
            var api=route.binding();
            if(!Boolean.FALSE.equals(api.crystal.invoke(null,t)) || !Boolean.FALSE.equals(api.bubble.invoke(null,t)))return false;
            var data=TensuraStorages.getExistenceFrom(a);
            double price=((Magic)i.getSkill()).getMagiculeCost(a,i,0);
            return data!=null && RecoveryBudget.affordable(price,data.getMagicule());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError missing){return false;}
    }
    boolean safeCoffinDuration(){int life=durationTicks();return life>0&&life<=120;}
    public AciApi.Role role(){return this==COFFIN?AciApi.Role.BUFF:AciApi.Role.CONTROL;}
    public boolean faceFoeForSelf(){return this==COFFIN;}
    public boolean defensive(){return this==COFFIN;}
    public boolean selfOnly(){return this==COFFIN;}
    public int mode(){return 0;}
    public double priority(){return this==COFFIN?85:62;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,a);}
    public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){
        return target==(this==COFFIN?a:a.getTarget()) && adapter(i)==this && candidate(a,i);
    }
    public LivingEntity select(Mob a,ManasSkillInstance i){
        try{
            double r=range(a,i);
            if(this==COFFIN)return r>0 && GrimoireCoffin.aligned(a,GrimoireCoffin.threat(a),r)?null:a;
            if(!(r>0) || !candidate(a,i))return null;
            var target=binding().aim.invoke(null,a,r);
            return target==a.getTarget()?a.getTarget():null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError missing){return null;}
    }
}
