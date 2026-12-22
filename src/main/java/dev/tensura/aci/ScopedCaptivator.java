package dev.tensura.aci;

import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.UniqueSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/** Actual Unveil press only. Never change lieMode, engage Performance, charm or transfer ownership. */
public enum ScopedCaptivator implements AciApi.Adapter {
    UNVEIL;
    public static final String TYPE="io.github.Memoires.mysticism.ability.skill.unique.CaptivatorSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:captivator");
    private static final int MODE=2, MP=500, RANGE=15, SECONDS=30;
    public interface Woven {}
    private static final class Profile {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedCaptivatorUnveil&&
            i!=null&&ID.equals(i.getSkillId())&&i.getModes()==4&&i.getSkill() instanceof Woven&&
            TYPE.equals(i.getSkill().getClass().getName())&&Profile.EXACT;
    }
    private static final ClassValue<java.util.Optional<java.lang.reflect.Field>> CONFIG=new ClassValue<>(){
        protected java.util.Optional<java.lang.reflect.Field> computeValue(Class<?> cls){
            try{
                var field=cls.getDeclaredField("CONFIG");
                if(field.trySetAccessible())return java.util.Optional.of(field);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){}
            return java.util.Optional.empty();
        }
    };
    private static boolean pinned(Skill s){
        try{
            var field=CONFIG.get(s.getClass()).orElse(null);if(field==null)return false;
            var cfg=field.get(null);if(cfg==null)return false;
            return field.getType().getField("unveilRange").getInt(cfg)==RANGE&&
                field.getType().getField("unveilCooldown").getInt(cfg)==SECONDS;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static boolean legal(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||!(target instanceof Mob t)||t.getClass()!=Zombie.class||
            !(a.level() instanceof ServerLevel w)||!ScopedNightmareSlotReactions.ordinary(a,t)||
            w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||StockCastOwnership.blocksAci(t)||
            Combat.operatorDisabled(a)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||
            SpellcraftPriority.blocks(a)||a.isBaby()||t.isBaby()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||
            a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||
            a.hasInfiniteMaterials()||a.isInvulnerable()||t.isInvulnerable()||t.hasCustomName()||!t.isPickable()||
            t.isBlocking()||!t.getActiveEffects().isEmpty()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144||
            w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)||
            i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.isToggled()||i.shouldRemove()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.onCoolDown(MODE)||
            !i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)||!(i.getSkill() instanceof Skill s)||
            !s.canLearnSkill(i,a)||s.getMagiculeCost(a,i,MODE)!=MP||s.getAuraCost(a,i,MODE)!=0||!pinned(s))return false;
        // Native nextMode admits mode two only on the truth side. Never create or rewrite the mode tag.
        var tag=i.getTag();
        if(tag!=null&&tag.contains("lieMode")&&(!tag.contains("lieMode",1)||tag.getBoolean("lieMode")))return false;
        var b=SkillAPI.getSkillsFrom(a);var recipient=SkillAPI.getSkillsFrom(t);
        if(b==null||b!=i.getOwningStorage()||b.getOwner()!=a||b.getSkill(ID).orElse(null)!=i||
            !b.getHeldSkills().isEmpty()||recipient==null||recipient.getSkill(UniqueSkills.ANTI_SKILL.get()).isPresent())return false;
        // Unveil uses all other living actors in a box, not a ray. Never narrow or replace its search.
        var box=a.getBoundingBox().inflate(RANGE);
        if(!w.getWorldBorder().isWithinBounds(box)||!w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ)))return false;
        var victims=w.getEntitiesOfClass(LivingEntity.class,box,e->e!=a&&e.isAlive());
        return victims.size()==1&&victims.get(0)==t;
    }
    private static boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);var max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=MP+Math.max(1,max*.1);
    }
    public int mode(){return MODE;}
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public double priority(){return 70;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        return a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&legal(a,t,i)&&budget(a);
    }
    private static final class Frame{
        final Mob a;final LivingEntity t;final ManasSkillInstance i;final int slot;final long tick;final ServerLevel level;
        boolean authorized,entered,paid,attempted,installed;
        Frame(Mob a,LivingEntity t,ManasSkillInstance i,int slot){
            this.a=a;this.t=t;this.i=i;this.slot=slot;level=(ServerLevel)a.level();tick=level.getGameTime();
        }
        boolean valid(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return a.level()==level&&level.getGameTime()==tick&&bar!=null&&bar.isAbilityInActivePreset(slot,i.getSkill(),MODE)&&legal(a,t,i);
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int slot,BooleanSupplier nativeInput){
        if(ACTIVE.get()!=null||!UNVEIL.eligible(a,t,i))return false;
        var f=new Frame(a,t,i,slot);ACTIVE.set(f);
        try{
            return nativeInput.getAsBoolean()&&f.installed&&i.getCoolDown(MODE)==SECONDS&&
                SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty();
        }finally{ACTIVE.remove();}
    }
    static boolean authorize(Mob a,ManasSkillInstance i,int slot,int mode){
        var f=ACTIVE.get();
        if(f==null||f.authorized||a!=f.a||f.i!=i||slot!=f.slot||mode!=MODE||!f.valid()||!budget(a))return false;
        f.authorized=true;return true;
    }
    public static boolean noHold(LivingEntity a,ManasSkill skill,int mode){
        var f=ACTIVE.get();return f!=null&&f.a==a&&f.i.getSkill()==skill&&mode==MODE;
    }
    public static boolean enter(Object skill,LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(!f.authorized||f.entered||f.i!=i||i.getSkill()!=skill||key!=f.slot||mode!=MODE||!f.valid()||!budget(f.a))return false;
        f.entered=true;
        // The pinned provider only bills mode zero itself. Use the same native cost helper once
        // at actual provider entry, after the press event, using the learned instance and mode.
        var ep=TensuraStorages.getExistenceFrom(a);
        double mp=ep.getMagicule(),ap=ep.getAura();
        NEXT.put(f.a,f.tick+20L*SECONDS);
        f.paid=!EnergyHelper.isOutOfEnergy(a,i,mode)&&ep==TensuraStorages.getExistenceFrom(a)
            &&Math.abs(mp-ep.getMagicule()-MP)<1e-6&&ep.getAura()==ap;
        return f.paid&&f.valid();
    }
    public static boolean apply(LivingEntity target,MobEffectInstance effect,Entity caster,ManasSkill skill,int mode,BooleanSupplier nativeApply){
        var f=ACTIVE.get();if(f==null||caster!=f.a)return nativeApply.getAsBoolean();
        var paralysis=TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS);
        if(!f.paid||f.attempted||target!=f.t||skill!=f.i.getSkill()||mode!=MODE||effect==null||
            !effect.is(paralysis)||effect.getAmplifier()!=1||effect.getDuration()!=200||!f.valid())return false;
        f.attempted=true;
        boolean result=nativeApply.getAsBoolean();
        var got=target.getEffect(paralysis);
        f.installed=result&&got!=null&&got.getAmplifier()==1&&got.getDuration()==200;
        return result;
    }
}
