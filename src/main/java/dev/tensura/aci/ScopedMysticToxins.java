package dev.tensura.aci;
import java.util.function.BooleanSupplier;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.effect.template.ITransformation;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** One pinned native Corrosion Transform tick. Poison Transform is intentionally not selected. */
public final class ScopedMysticToxins {
    public static final String CORROSION="io.github.Memoires.mysticism.ability.skill.intrinsic.CorrosionTransformSkill";
    static final ResourceLocation ID=ResourceLocation.parse("mysticism:corrosion_transform");
    private static final double COST=30D;
    private static final float DAMAGE=2F;
    private static final int DURATION=160;
    public interface Scoped {}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final Combat.FieldInput input;final int slot;
        boolean entered,attempted,paid,contact,installing,installed,struck;
        Frame(Combat.FieldInput f,int slot){input=f;this.slot=slot;}
        boolean live(boolean fresh){
            var a=input.actor();var t=input.target();var i=input.skill();var slots=TensuraStorages.getAbilityFrom(a);
            return input.owner()==null&&eligible(a,t,i,fresh)&&slots!=null
                &&slots.isAbilityInActivePreset(slot,i.getSkill(),0)&&Combat.ownsMysticInput(a,i);
        }
    }
    static TouchStatusLease.Kind nativeKind(ManasSkill s){
        return s instanceof Scoped&&CORROSION.equals(s.getClass().getName())?TouchStatusLease.Kind.MYSTIC_CORROSION:null;
    }
    static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.mysticToxinPulses&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    static boolean matches(ManasSkillInstance i){return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&nativeKind(i.getSkill())!=null&&enabled();}
    private static boolean config(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).ElementalTransform;
        return c!=null&&c.radius==5D&&c.damage==DAMAGE&&c.effectDuration==DURATION&&c.magiculeCost==COST
            &&i.getSkill() instanceof TensuraSkill k&&k.getMagiculeCost(a,i,0)==COST&&k.getAuraCost(a,i,0)==0D;
    }
    static boolean residue(Mob a,LivingEntity t,ManasSkillInstance i,TouchStatusLease.Kind kind){
        return matches(i)&&kind==nativeKind(i.getSkill())&&a.getClass()==Zombie.class&&t instanceof Mob foe
            &&t.level()==a.level()&&a.getTarget()==foe&&foe.getTarget()==a
            &&BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&AddonPressLanes.opponent(a,i)==t
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(foe)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(foe)&&!RaceUtils.isSpiritual(t)
            &&!t.isInvulnerable()&&!foe.isNoAi()&&!foe.isBaby()&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=64
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(foe,48)==null&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(foe)
            &&i.canInteractSkill(a)&&config(a,i);
    }
    private static boolean budget(Mob a){
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE),mp=ep.getMagicule();
        return Double.isFinite(max)&&max>0&&Double.isFinite(mp)&&mp>=COST+Math.max(1D,max*.1);
    }
    static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i,boolean fresh){
        if(!residue(a,t,i,TouchStatusLease.Kind.MYSTIC_CORROSION)||a.distanceToSqr(t)>16
            ||!a.getBoundingBox().inflate(5D).intersects(t.getBoundingBox())||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
            ||!(i.getSkill() instanceof ITransformation form)||form.isAlreadyTransformed(a,null))return false;
        return !fresh||t.hurtTime==0&&!t.hasEffect(TouchStatusLease.Kind.MYSTIC_CORROSION.type())&&!t.hasEffect(MobEffects.WITHER)&&budget(a);
    }
    static boolean run(Combat.FieldInput f,int key){
        if(ACTIVE.get()!=null)return false;
        var x=new Frame(f,key);if(!x.live(true))return false;
        int max=f.skill().getMaxHeldTime(f.actor());if(max!=-1&&max<1)return false;
        ACTIVE.set(x);
        try{f.skill().onHeld(f.actor(),0,0);return x.installed||x.struck;}
        finally{ACTIVE.remove();}
    }
    private static Frame frame(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.input.actor()==a?x:null;}
    public static boolean held(LivingEntity a,ManasSkillInstance i,int duration,int mode,BooleanSupplier original){
        var x=frame(a);if(x==null)return !Combat.ownsMysticInput(a,i)&&original.getAsBoolean();
        if(x.entered||x.input.skill()!=i||duration!=0||mode!=0||!x.live(true))return false;
        x.entered=true;return original.getAsBoolean();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=frame(a);if(x==null)return original.getAsBoolean();
        if(!x.entered||x.attempted||x.input.skill()!=i||mode!=0||!x.live(true))return true;
        x.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);
        double mp=ep.getMagicule(),ap=ep.getAura();
        if(!Double.isFinite(ap)||original.getAsBoolean())return true;
        x.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !x.paid;
    }
    private static boolean source(Frame x,DamageSource s){
        return s!=null&&s.getEntity()==x.input.actor()&&s.is(TensuraDamageTypes.CORROSION)
            &&s instanceof TensuraDamageSource ts&&ts.tensura$getAbilityInstance()==x.input.skill()&&ts.tensura$getAbilityMode()==0;
    }
    public static boolean contact(LivingEntity a,ManasSkillInstance i,LivingEntity t,DamageSource s){
        var x=frame(a);if(x==null)return !Combat.ownsMysticInput(a,i);
        if(!x.paid||x.contact||t!=x.input.target()||i!=x.input.skill()||!source(x,s)||!x.live(false))return false;
        x.contact=true;return true;
    }
    public static boolean status(LivingEntity t,MobEffectInstance effect,Entity source,ManasSkill ability,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||source!=x.input.actor())return original.getAsBoolean();
        var kind=TouchStatusLease.Kind.MYSTIC_CORROSION;
        if(!x.contact||x.installing||t!=x.input.target()||ability!=x.input.skill().getSkill()||!effect.is(kind.type())
            ||effect.getAmplifier()!=0||effect.getDuration()!=DURATION||t.hasEffect(kind.type())||!x.live(false))return false;
        x.installing=true;
        boolean accepted=TouchStatusLease.install(kind,x.input.actor(),t,x.input.skill(),DURATION,0,null,()->x.live(false),original);
        x.installed=accepted&&t.getEffect(kind.type())==effect&&TouchStatusLease.marked(kind,effect);
        return x.installed;
    }
    public static boolean damage(LivingEntity t,DamageSource source,float amount,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||source.getEntity()!=x.input.actor())return original.getAsBoolean();
        if(!x.contact||!x.installing||x.struck||t!=x.input.target()||amount!=DAMAGE||!source(x,source)||!x.live(false))return false;
        x.struck=true;return original.getAsBoolean();
    }
    private ScopedMysticToxins(){}
}
