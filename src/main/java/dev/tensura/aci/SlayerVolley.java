package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.Skeleton;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.*;
import static dev.tensura.aci.SlayerArms.*;

/** Keep provider pulse timing, damage and geometry. Limit only our releases to the original opponent. */
public enum SlayerVolley implements AciApi.Adapter {
    LINE, CONE;
    static final Set<String> LINES=Set.of("sand_devil_spears","space_devil_rift","wood_dragon_root_spear","crystal_devil_fault","arcane_dragon_wing");
    static final Set<String> CONES=Set.of("blood_devil_rage","sand_devil_rage","gold_devil_rage","space_devil_rage","wood_dragon_roar","arcane_dragon_roar");
    private record Api(Method spell,Method id,Method art,Method ready,Method aim,Class<?> line,Class<?> cone){
        static final Api API=bind();
        static Api bind(){
            try{
                var s=type(PREFIX+"ArcaneSpell");
                var f=type(PREFIX+"SlayerForms");
                String cfg=ROOT+"config.ability.magic.NightmareSlayerArtsMagicConfig$";
                return new Api(type(PREFIX+"ArcaneSlayerSpellMagic").getMethod("spell"),s.getMethod("location"),
                    f.getMethod("art",s),f.getMethod("canStart",LivingEntity.class,s),
                    type(ROOT+"ability.magic.DragonSlayerKit").getMethod("lookTarget",LivingEntity.class,double.class),
                    type(cfg+"LineArt"),type(cfg+"ConeArt"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return null;}
        }
    }
    static SlayerVolley adapter(ManasSkillInstance i){
        if(!Settings.slayerVolley||!Settings.nightmaresMagic||Settings.legacyNativeAdapters)return null;
        var id=i.getSkillId();
        if(id==null||!"trnightmare".equals(id.getNamespace())||!(i.getSkill() instanceof Magic)
            ||!i.getSkill().getClass().getName().equals(PREFIX+"ArcaneSlayerSpellMagic")||i.getModes()!=1
            ||!StockCastOwnership.pinnedPair()||Api.API==null)return null;
        return LINES.contains(id.getPath())?LINE:CONES.contains(id.getPath())?CONE:null;
    }
    public double range(Mob a,ManasSkillInstance i){
        try{
            var api=Api.API;var spell=api.spell.invoke(i.getSkill());var art=api.art.invoke(null,spell);
            var c=this==LINE?api.line:api.cone;
            if(!i.getSkillId().equals(api.id.invoke(spell))||art==null||art.getClass()!=c
               ||!Boolean.TRUE.equals(api.ready.invoke(null,a,spell))||c.getField("cooldown").getInt(art)<=0)return 0;
            double length=c.getField("length").getDouble(art);
            int pulses=this==LINE?1:c.getField("pulses").getInt(art);
            int interval=c.getField(this==LINE?"travelTicks":"pulseTicks").getInt(art);
            return length>0&&length<=32&&interval>0&&pulses>0&&(long)pulses*interval<=80?length:0;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return 0;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var v=adapter(i);if(v==null||!VerifiedLanes.extendedActor(a,i))return false;
        var t=a.getTarget();
        if(t==null||(t.getClass()!=Zombie.class&&t.getClass()!=Skeleton.class)||t.isBaby()||!t.onGround()
            ||!NativeOwnership.confirmedUnowned(t)||Math.abs(a.getY()-t.getY())>0.75)return false;
        double d=a.distanceToSqr(t),r=v.range(a,i),cost=((Magic)i.getSkill()).getMagiculeCost(a,i,0);
        return cost>0&&Double.isFinite(cost)&&d>16&&d<=r*r
            &&a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().minmax(t.getBoundingBox()).inflate(2),e->e!=a&&e!=t).isEmpty();
    }
    public int mode(){return 0;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 66;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,a);}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&adapter(i)==this&&candidate(a,i);}
    public LivingEntity select(Mob a,ManasSkillInstance i){
        try{return candidate(a,i)?(LivingEntity)Api.API.aim.invoke(null,a,range(a,i)):null;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    private record Launch(Mob actor,LivingEntity target,ManasSkillInstance skill,UUID owner){}
    private static final ThreadLocal<Launch> ACTIVE=new ThreadLocal<>();
    private record Tag(WeakReference<Object> identity,WeakReference<Mob> actor,WeakReference<LivingEntity> target,
                       WeakReference<ManasSkillInstance> skill,UUID owner,long until){}
    private static final List<Tag> TAGS=new ArrayList<>();
    static void release(Mob a,LivingEntity t,ManasSkillInstance i,Runnable nativeRelease){
        if(ACTIVE.get()!=null||t!=a.getTarget()||!candidate(a,i)||adapter(i).select(a,i)!=t)return;
        ACTIVE.set(new Launch(a,t,i,Combat.owner(a)));
        try{nativeRelease.run();}finally{ACTIVE.remove();}
    }
    public static void track(Object key,LivingEntity a,ManasSkillInstance i,int mode){
        var l=ACTIVE.get();
        if(l==null||a!=l.actor||i!=l.skill||mode!=0)return;
        TAGS.removeIf(tag->tag.identity.get()==null);
        TAGS.add(new Tag(new WeakReference<>(key),new WeakReference<>(l.actor),new WeakReference<>(l.target),
            new WeakReference<>(i),l.owner,a.level().getGameTime()+82));
    }
    public static List<LivingEntity> restrict(Object key,List<LivingEntity> original){
        for(var tag:TAGS){
            if(tag.identity.get()!=key||key==null)continue;
            var a=tag.actor.get();var t=tag.target.get();var i=tag.skill.get();
            if(a==null||t==null||i==null||!Settings.enabled||adapter(i)==null||a.level()!=t.level()
                ||a.level().getGameTime()>tag.until||!original.contains(t)||a.getTarget()!=t
                ||!Objects.equals(tag.owner,Combat.owner(a))||!NativeOwnership.confirmedUnowned(t)
                ||!VerifiedLanes.extendedActor(a,i))return List.of();
            var book=SkillAPI.getSkillsFrom(a);
            return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i?List.of(t):List.of();
        }
        return original;
    }
}
