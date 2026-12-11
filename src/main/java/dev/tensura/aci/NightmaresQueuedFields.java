package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig.SteelThornField;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmarePoisonMagicConfig;
import dev.tensura.aci.mixin.NightmaresMiasmaQueue;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import dev.tensura.aci.mixin.NightmaresSteelConfig;
import dev.tensura.aci.mixin.NightmaresSteelQueue;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Adapter for an exact, transient native queue record, not a general AoE caster. */
public final class NightmaresQueuedFields {
    public static final String STEEL="com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic";
    public static final String SPELL="com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelThornFieldMagic";
    public static final String POISON="com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonMagic";
    public static final String MIASMA="com.github.hvnbael.trnightmare.ability.magic.water.poison.MiasmaCloudMagic";
    public static final String SCALE="com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonDragonScaleMagic";
    static final ResourceLocation SCALE_ID=ResourceLocation.parse("trnightmare:poison_dragon_scale");
    static final ResourceLocation MIASMA_ID=ResourceLocation.parse("trnightmare:miasma_cloud");
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:steel_thorn_field");
    private static final WeakHashMap<Mob,WeakReference<Commit>> CASTERS=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity,WeakReference<Commit>> TARGETS=new WeakHashMap<>();
    private static final ThreadLocal<Launch> LAUNCH=new ThreadLocal<>();
    private static final ThreadLocal<Commit> HIT=new ThreadLocal<>();
    private static final ThreadLocal<Commit> POISON_EFFECT=new ThreadLocal<>();
    private record Split(Commit field,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final int MAX_PENDING=32;
    private static final Set<Commit> ACTIVE=new HashSet<>();
    public enum Family {
        STEEL(ID,SPELL,0,8,6,2.5,1),
        MIASMA(MIASMA_ID,NightmaresQueuedFields.MIASMA,1,10,6,3,1.5),
        SCALE(SCALE_ID,NightmaresQueuedFields.SCALE,0,10,7,3,1.5);
        final ResourceLocation id;
        final String type;
        final int kind,maxSeconds;
        final double maxRadius,above,below;
        Family(ResourceLocation id,String type,int kind,int maxSeconds,double maxRadius,double above,double below){
            this.id=id;this.type=type;this.kind=kind;this.maxSeconds=maxSeconds;this.maxRadius=maxRadius;this.above=above;this.below=below;
        }
        boolean poisonQueue(){return this!=STEEL;}
    }
    private record Tuning(int cast,double cost,int cooldown,double aim,double radius,int seconds,float damage,int weakness,int slow,
                          int poisonSeconds,int poisonAmplifier) {
        boolean bounded(Family family){
            return cast>=0&&cast<=100&&cost>0&&cost<=100_000&&cooldown>=0&&cooldown<=1200
                &&aim>0&&aim<=32&&radius>0&&radius<=family.maxRadius&&seconds>=1&&seconds<=family.maxSeconds
                &&damage>0&&damage<=100&&weakness>=-1&&weakness<=2&&slow>=-1&&slow<=2
                &&(family!=Family.MIASMA||poisonSeconds>=1&&poisonSeconds<=30&&poisonAmplifier>=0&&poisonAmplifier<=3);
        }
        double reach(){return Math.min(24,aim);}
    }
    private static Tuning tuning(Family family){
        Tuning t;
        if(family==Family.STEEL){
            SteelThornField c=NightmaresSteelConfig.aci$config();
            if(c==null)return null;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,-1,c.slownessAmplifier,0,0);
        }else if(family==Family.MIASMA){
            var root=NightmarePoisonMagicConfig.get();
            if(root==null||root.MiasmaCloud==null||root.Toxins==null)return null;
            var c=root.MiasmaCloud;var toxin=root.Toxins;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,c.weaknessAmplifier,
                -1,toxin.poisonSeconds,toxin.maxPoisonAmplifier);
        }else{
            var root=NightmarePoisonMagicConfig.get();
            if(root==null||root.PoisonDragonScale==null)return null;
            var c=root.PoisonDragonScale;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,
                c.weaknessAmplifier,c.slownessAmplifier,0,0);
        }
        return t.bounded(family)?t:null;
    }
    private static StandardCast.Profile profile(Family family,int priority){
        return new StandardCast.Profile(AciApi.Role.CONTROL,0,priority,false,false,
            (actor,skill)->{var c=tuning(family);return c==null?0:c.reach();},
            (actor,skill,range)->{var c=tuning(family);return c==null?null:ray(actor,c.aim);},
            (actor,target,skill)->{
                var c=tuning(family);
                return c!=null&&available(actor,target)&&valid(family,actor,target,c);
            },ignored->null);
    }
    private static final StandardCast.Profile STEEL_PROFILE=profile(Family.STEEL,66), MIASMA_PROFILE=profile(Family.MIASMA,65), SCALE_PROFILE=profile(Family.SCALE,64);
    private static Family family(ManasSkillInstance skill){
        var id=skill.getSkillId(); var f=ID.equals(id)?Family.STEEL:MIASMA_ID.equals(id)?Family.MIASMA:SCALE_ID.equals(id)?Family.SCALE:null;
        return f!=null&&f.type.equals(skill.getSkill().getClass().getName())?f:null;
    }
    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var f=family(skill);
        if(f==null||!NightmaresSupport.matched()||!ScopedFields.baseVersion())return List.of();
        return List.of(switch(f){case STEEL->STEEL_PROFILE;case MIASMA->MIASMA_PROFILE;case SCALE->SCALE_PROFILE;});
    }
    static boolean tracked(AciApi.Adapter adapter){return adapter==STEEL_PROFILE||adapter==MIASMA_PROFILE||adapter==SCALE_PROFILE;}
    private static boolean available(Mob caster,LivingEntity target){
        return ACTIVE.size()<MAX_PENDING&&vacant(CASTERS.get(caster))&&vacant(TARGETS.get(target));
    }
    private static boolean vacant(WeakReference<Commit> ref){
        var field=ref==null?null:ref.get();
        return field==null||field.closed||field.level.getGameTime()>=field.until;
    }
    private static boolean valid(Family family,Mob actor,LivingEntity target,Tuning c){
        if(!Settings.nightmaresMagic||actor==null||target==null||!(actor.level() instanceof ServerLevel level)
            ||target.level()!=level||!level.getServer().isSameThread()||actor.distanceToSqr(target)>c.reach()*c.reach()
            ||!loaded(level,actor.getEyePosition(),target.getEyePosition(),0))return false;
        return ScopedFields.allowed(family.id,actor,target,c.reach())
            &&SteelMagic.enemy(actor,target);
    }
    private static boolean loaded(ServerLevel level,Vec3 a,Vec3 b,double margin){
        int minX=BlockPos.containing(Math.min(a.x,b.x)-margin,0,0).getX()>>4;
        int maxX=BlockPos.containing(Math.max(a.x,b.x)+margin,0,0).getX()>>4;
        int minZ=BlockPos.containing(0,0,Math.min(a.z,b.z)-margin).getZ()>>4;
        int maxZ=BlockPos.containing(0,0,Math.max(a.z,b.z)+margin).getZ()>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static LivingEntity ray(Mob actor,double range){
        if(!(actor.level() instanceof ServerLevel level))return null;
        var eye=actor.getEyePosition();
        if(!loaded(level,eye,eye.add(actor.getLookAngle().scale(range)),2))return null;
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,actor,range,1.5,true,true,true);
    }
    public static boolean scoped(LivingEntity caster,ManasSkillInstance skill,int mode){
        return Combat.activeQueuedField(caster,skill,mode)!=null;
    }
    public static LivingEntity lockedRay(LivingEntity caster,ManasSkillInstance skill,int mode,double aim){
        var input=Combat.activeQueuedField(caster,skill,mode);
        if(input==null)return null;
        var f=family(skill);
        var c=f==null?null:tuning(f);
        return c!=null&&aim==c.aim&&available(input.actor(),input.target())&&valid(f,input.actor(),input.target(),c)
            &&Objects.equals(input.owner(),Combat.owner(input.actor()))&&Combat.stillTargets(input.actor(),input.target())
            &&ray(input.actor(),aim)==input.target()?input.target():null;
    }
    public static boolean beforeDebit(LivingEntity caster,ManasSkillInstance skill,int mode){
        var input=Combat.activeQueuedField(caster,skill,mode);
        if(input==null)return true;
        var f=family(skill);
        var c=f==null?null:tuning(f);
        return c!=null&&lockedRay(caster,skill,mode,c.aim)!=null;
    }
    private static boolean inside(Family family,LivingEntity target,Vec3 center,double radius){
        var p=target.position();
        double x=p.x-center.x,z=p.z-center.z,r=radius+target.getBbWidth()*.5;
        return x*x+z*z<=r*r&&p.y<=center.y+family.above&&p.y+target.getBbHeight()>=center.y-family.below;
    }

    private static final class Launch {
        final Commit commit;
        boolean admitted;
        Launch(Commit commit){this.commit=commit;}
    }
    public interface FieldAccess {
        Commit aci$commit();
        void aci$commit(Commit commit);
    }
    public static final class Commit {
        private final Combat.FieldInput input;
        private final ServerLevel level;
        private final DamageSource source;
        private final Vec3 center;
        private final Tuning config;
        private final Family family;
        private final long until;
        private boolean credited, sounded, closed;
        private Commit(Combat.FieldInput input,ServerLevel level,DamageSource source,Vec3 center,Tuning config,long until,Family family){
            this.input=input;this.level=level;this.source=source;this.center=center;this.config=config;this.until=until;this.family=family;
        }
        public LivingEntity target(){return input.target();}
        public boolean alive(){
            if(closed)return false;
            var actor=input.actor();
            // Fast, no ray on the nine intervening ticks; native removes us on the next pulse.
            boolean good=level.getGameTime()<until&&actor.isAlive()&&input.target().isAlive()&&actor.level()==level
                &&input.target().level()==level&&Settings.nightmaresMagic&&Settings.areaFields&&Settings.enabled;
            if(good&&level.getGameTime()%10==0)good=authorized();
            if(!good)closed=true;
            return good;
        }
        private boolean authorized(){
            var actor=input.actor();
            return level.getServer().isSameThread()&&level.hasChunkAt(BlockPos.containing(center))
                &&Objects.equals(input.owner(),Combat.owner(actor))&&config.equals(tuning(family))&&valid(family,actor,input.target(),config)
                &&SkillAPI.getSkillsFrom(actor).getSkill(family.id).orElse(null)==input.skill()&&!input.skill().shouldRemove();
        }
        public boolean allows(LivingEntity target){
            return !closed&&target==input.target()&&level.getGameTime()<until&&inside(family,target,center,config.radius)&&authorized();
        }
        public boolean sound(){
            if(sounded||!allows(input.target()))return false;
            sounded=true;return true;
        }
        public boolean damage(LivingEntity target,DamageSource actual,BooleanSupplier call){
            if(actual!=source||!allows(target))return false;
            var previous=HIT.get();HIT.set(this);
            float hp=target.getHealth();
            double spirit=NightmaresLances.spiritual(target);
            try {
                boolean result=call.getAsBoolean();
                if(target.getHealth()<hp||NightmaresLances.spiritual(target)<spirit||!target.isAlive())credit();
                return result;
            } finally {
                if(previous==null)HIT.remove();else HIT.set(previous);
            }
        }
        public boolean status(LivingEntity target,MobEffectInstance effect,LivingEntity caster){
            if(caster!=input.actor()||effect.getDuration()!=30)return false;
            int expected=effect.is(MobEffects.WEAKNESS)?config.weakness:
                effect.is(MobEffects.MOVEMENT_SLOWDOWN)?config.slow:-1;
            return expected>=0&&effect.getAmplifier()==expected&&allows(target);

        }
        public boolean poison(LivingEntity target,LivingEntity caster,Runnable call){
            if(family!=Family.MIASMA||caster!=input.actor()||!allows(target))return false;
            var old=target.getEffect(MobEffects.POISON);
            int duration=old==null?0:old.getDuration(),amp=old==null?-1:old.getAmplifier();
            // Native refresh retains the larger incoming duration and can upgrade the existing amplifier.
            if(duration<0||duration>config.poisonSeconds*20||amp>config.poisonAmplifier)return false;
            var previous=POISON_EFFECT.get();
            POISON_EFFECT.set(this);
            try{call.run();}
            finally{if(previous==null)POISON_EFFECT.remove();else POISON_EFFECT.set(previous);}
            var current=target.getEffect(MobEffects.POISON);
            if(current!=null&&(current.getDuration()>duration||current.getAmplifier()>amp))credit();
            return true;
        }
        public void credit(){
            if(!credited){credited=true;Combat.fieldOutcome(input.actor(),input.target(),family.id);}
        }
    }
    /** Verify what the native helper actually constructed before calling the effect API. */
    public static boolean nativePoisonEffect(LivingEntity target,MobEffectInstance effect,
                                             net.minecraft.world.entity.Entity caster,BooleanSupplier call){
        var c=POISON_EFFECT.get();
        if(c==null)return call.getAsBoolean();
        if(c.target()!=target||caster!=c.input.actor()||!effect.is(MobEffects.POISON)
            ||effect.getDuration()<1||effect.getDuration()>c.config.poisonSeconds*20
            ||effect.getAmplifier()<0||effect.getAmplifier()>c.config.poisonAmplifier||!c.allows(target))return false;
        POISON_EFFECT.remove(); // Do not capture unrelated effects triggered by callbacks.
        try{return call.getAsBoolean();}
        finally{POISON_EFFECT.set(c);}
    }
    public static boolean split(net.minecraft.world.entity.Entity target,DamageSource first,DamageSource second,BooleanSupplier call){
        var c=HIT.get();
        if(c==null||c.family!=Family.STEEL||c.target()!=target||!sourceMatches(first,c)||!sourceMatches(second,c))return call.getAsBoolean();
        if(!c.allows(c.target()))return false;
        var old=SPLIT.get();
        SPLIT.set(new Split(c,first,second));
        try{return call.getAsBoolean();}
        finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean allowSplitFollowup(net.minecraft.world.entity.Entity target,DamageSource first,DamageSource second){
        var s=SPLIT.get();
        return s==null||s.field.target()!=target||s.first!=first||s.second!=second||s.field.allows(s.field.target());
    }
    public static void retire(Commit commit){
        if(commit!=null){commit.closed=true;ACTIVE.remove(commit);}
    }
    static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        if(ACTIVE.isEmpty())return;
        var server=e.getServer();
        if(ACTIVE.stream().anyMatch(c->c.family==Family.STEEL))retireServer(server,NightmaresSteelQueue.aci$fields());
        if(ACTIVE.stream().anyMatch(c->c.family.poisonQueue()))retireServer(server,NightmaresMiasmaQueue.aci$fields());
    }
    private static void retireServer(net.minecraft.server.MinecraftServer server,List<?> fields){
        fields.removeIf(field->{
            var c=((FieldAccess)field).aci$commit();
            if(c==null||c.level.getServer()!=server)return false;
            retire(c);return true;
        });
    }
    private static boolean sourceMatches(DamageSource source,Commit c){
        return source.getEntity()==c.input.actor()&&((TensuraDamageSource)source).tensura$getAbilityInstance()==c.input.skill()
            &&((TensuraDamageSource)source).tensura$getAbilityMode()==0;
    }
    public static boolean launchPoison(int kind,double radius,LivingEntity caster,ManasSkillInstance skill,int mode,ServerLevel level,
                                       DamageSource source,Vec3 center,int duration,Runnable call){
        if(!scoped(caster,skill,mode)){call.run();return true;}
        var f=family(skill);
        return f!=null&&f.poisonQueue()&&launch(f,kind,radius,caster,skill,mode,level,source,center,duration,call);
    }
    public static boolean launch(Family family,int kind,double radius,LivingEntity caster,ManasSkillInstance skill,int mode,ServerLevel level,DamageSource source,
                                 Vec3 center,int duration,Runnable call){
        var input=Combat.activeQueuedField(caster,skill,mode);
        if(input==null){call.run();return true;}
        if(family(skill)!=family||kind!=family.kind)return false;
        var c=tuning(family);
        if(c==null||source==null||(family.poisonQueue()&&(radius!=c.radius||!source.is(TensuraDamageTypes.POISONOUS_BREATH)))
            ||center==null||caster.level()!=level||duration!=c.seconds*20||LAUNCH.get()!=null
            ||!inside(family,input.target(),center,c.radius)||Math.abs(center.x-input.target().getX())>.001
            ||Math.abs(center.z-input.target().getZ())>.001||!available(input.actor(),input.target())||!valid(family,input.actor(),input.target(),c))return false;
        var commit=new Commit(input,level,source,center,c,level.getGameTime()+duration,family);
        if(!sourceMatches(source,commit)||!commit.authorized())return false;
        var token=new Launch(commit);
        LAUNCH.set(token);
        try{call.run();return token.admitted;}
        finally{LAUNCH.remove();}
    }
    public static boolean queue(boolean poisonQueue,int kind,double radius,FieldAccess field,ServerLevel level,LivingEntity caster,DamageSource source,Vec3 center,int duration,
                                BooleanSupplier insert){
        var token=LAUNCH.get();
        if(token==null)return insert.getAsBoolean();
        var c=token.commit;
        if(c.family.poisonQueue()!=poisonQueue)return insert.getAsBoolean();
        if(kind!=c.family.kind||poisonQueue&&radius!=c.config.radius||token.admitted||c.source!=source||c.level!=level||c.input.actor()!=caster||!c.center.equals(center)
            ||ACTIVE.size()>=MAX_PENDING||c.until!=level.getGameTime()+duration||!c.authorized())return false;
        field.aci$commit(c);
        if(!insert.getAsBoolean())return false;
        token.admitted=true;ACTIVE.add(c);
        var reference=new WeakReference<>(c);
        CASTERS.put(c.input.actor(),reference);TARGETS.put(c.target(),reference);
        return true;
    }
    private NightmaresQueuedFields(){}
}
