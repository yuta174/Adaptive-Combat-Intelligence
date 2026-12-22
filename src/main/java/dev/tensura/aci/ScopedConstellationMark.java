package dev.tensura.aci;

import dev.architectury.event.EventResult;
import dev.tensura.aci.mixin.ScopedConstellationMarkMixins.Maps;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;

/** Complete native paid standing mark -> separate crouching Manas key, one actual mark and one exact original only. */
public final class ScopedConstellationMark implements AciApi.Adapter {
    static final ScopedConstellationMark INPUT=new ScopedConstellationMark();
    public static final String PACKAGE="com.github.hvnbael.trnightmare.ability.magic.space.star.",
        TYPE=PACKAGE+"ConstellationMarkMagic", RUNTIME=PACKAGE+"StellarMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:constellation_mark");
    private static final String NATIVE_SKILL="io.github.manasmods.tensura.ability.skill.";
    private static final Map<String,String> WARDEN=Map.of(
        "tensura:steel_strength",NATIVE_SKILL+"extra.SteelStrengthSkill",
        "tensura:ultrasonic_waves",NATIVE_SKILL+"intrinsic.UltrasonicWavesSkill",
        "tensura:sense_soundwave",NATIVE_SKILL+"extra.SenseSoundwaveSkill",
        "tensura:heat_resistance",NATIVE_SKILL+"resist.HeatResistance");
    private static final Map<String,String> ORC=Map.of(
        "tensura:starved",NATIVE_SKILL+"unique.StarvedSkill",
        "tensura:corrosion",NATIVE_SKILL+"common.CorrosionSkill",
        "tensura:self_regeneration",NATIVE_SKILL+"common.SelfRegenerationSkill",
        "tensura:strength",NATIVE_SKILL+"common.StrengthSkill",
        "tensura:scale_armor",NATIVE_SKILL+"intrinsic.ScaleArmorSkill",
        ID.toString(),TYPE);

    private static final String DETONATED="ConstellationMarkDetonated";
    private static final int MODE=0, CAST=10, CD=1, LIFE=600;
    private static final double MP=800D, RANGE=24D;
    private static final float DAMAGE=67.5F, RATIO=.30F;
    public interface Woven {}
    public interface Mark {
        LivingEntity aci$constellationTarget();
        int aci$constellationOwnerId();
        ArrayDeque<Long> aci$constellationExpiry();
    }
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Decline extends RuntimeException { Decline(){super(null,null,false,false);} }
    private enum Phase{PRESS,CHANT,RELEASE,BURST}
    private static final class Frame {
        final SkillStorage book;
        final CompoundTag privateBit=new CompoundTag();
        final OrcLordEntity a;final Warden t;final ManasSkillInstance i;
        final int key;final ServerLevel w;final long at;
        final AbilitySlot slot;final int preset;
        final IExistence ex,foeEx;final double mp,ap;
        final TickingSkill first;
        Phase phase;TickingSkill second,enrolled;boolean asking,accepted,dispatching,dispatched,enrolling,checked,readTarget,chargeTried,paid,markMade,removed,entered,split,reset;
        int parts,writes,landed,crouchArm;
        boolean crouchOwned,crouchForeign,actualSpirit;
        int afterFirst=-1,afterSecond=-1;
        DamageSource raw,space,generic,component;
        double spBefore;float componentAmount;boolean spiritualWritten;
        Map<Integer,Object> rows;Mark mark;Long deadline;
        Frame(OrcLordEntity a,Warden t,ManasSkillInstance i,int key,TickingSkill h,Phase phase){
            this.a=a;this.t=t;this.i=i;this.key=key;this.phase=phase;first=h;
            w=(ServerLevel)a.level();at=w.getGameTime();book=SkillAPI.getSkillsFrom(a);
            ex=TensuraStorages.getExistenceFrom(a);foeEx=TensuraStorages.getExistenceFrom(t);
            mp=ex.getMagicule();ap=ex.getAura();
            var as=TensuraStorages.getAbilityFrom(a);preset=as.getActivePreset();slot=as.getAbilitySlots(preset).get(key);
        }
    }
    private static final ThreadLocal<Frame> ACTION=new ThreadLocal<>();
    private static Map<UUID,Map<Integer,Object>> marks(){return Maps.aci$constellationMarks();}
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedConstellationMark
            &&!Settings.legacyNativeAdapters&&Pins.EXACT&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Woven&&TYPE.equals(i.getSkill().getClass().getName());
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic m)||m.getCastingTime(i,a)!=CAST||m.getMagiculeCost(a,i,0)!=MP||m.getAuraCost(a,i,0)!=0D)return false;
        try{
            var f=m.getClass().getDeclaredMethod("cfg");if(!f.trySetAccessible())return false;
            Object c=f.invoke(null);if(c==null)return false;var k=c.getClass();
            return k.getField("castTicks").getInt(c)==CAST&&k.getField("magiculeCost").getDouble(c)==MP
                &&k.getField("cooldown").getInt(c)==CD&&k.getField("range").getDouble(c)==RANGE
                &&k.getField("maxMarks").getInt(c)==5&&k.getField("markSeconds").getInt(c)*20==LIFE
                &&k.getField("damagePerMark").getFloat(c)==DAMAGE;
        }catch(ReflectiveOperationException|RuntimeException ignored){return false;}
    }
    private static boolean circleLoaded(ServerLevel w,AABB box){
        return box.minY>=w.getMinBuildHeight()&&box.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean stockBook(LivingEntity actor,SkillStorage b,Map<String,String> types){
        if(b==null||b.getOwner()!=actor||b.getLearnedSkills().size()!=types.size())return false;
        for(var i:b.getLearnedSkills()){
            if(i==null||i.getSkillId()==null||i.getOwningStorage()!=b||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()
                ||!i.getSkill().getClass().getName().equals(types.get(i.getSkillId().toString())))return false;
        }
        return true;
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i,boolean crouched){
        if(!(a instanceof OrcLordEntity o)||o.getClass()!=OrcLordEntity.class||!(t instanceof Warden q)||q.getClass()!=Warden.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!matches(i)
            ||!ScopedNightmareSlotReactions.ordinary(a,q)||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||Combat.operatorDisabled(a)||SpellcraftPriority.blocks(a)||a.isShiftKeyDown()!=crouched||a.isBaby()||q.isBaby()
            ||!a.onGround()||!q.onGround()||!crouched&&a.getPose()!=Pose.STANDING||q.getPose()!=Pose.STANDING
            ||a.isInLiquid()||q.isInLiquid()||a.isUsingItem()||q.isUsingItem()||a.isSleeping()
            ||a.isPassenger()||a.isVehicle()||q.isPassenger()||q.isVehicle()||t.isInvulnerable()||!t.isPickable()
            ||a.distanceToSqr(t)<9D||a.distanceToSqr(t)>144D||a.isWithinMeleeAttackRange(t)||!a.hasLineOfSight(t)||t.getMaxHealth()!=500F
            ||!Float.isFinite(t.getHealth())||t.getHealth()<=1F||t.getAbsorptionAmount()!=0F||!t.getActiveEffects().isEmpty()
            ||w.getNearestPlayer(a,64D)!=null||w.getNearestPlayer(t,64D)!=null||!ScopedNuclearProtection.clear(t)
            ||!circleLoaded(w,a.getBoundingBox().inflate(RANGE+1D))||!circleLoaded(w,t.getBoundingBox().inflate(2D)))return false;
        for(var gear:EquipmentSlot.values())if(!t.getItemBySlot(gear).isEmpty())return false;
        var targetBook=SkillAPI.getSkillsFrom(t);
        if(!stockBook(t,targetBook,WARDEN))return false;
        SkillStorage b=SkillAPI.getSkillsFrom(a);
        return stockBook(a,b,ORC)&&b==i.getOwningStorage()&&b.getSkill(ID).orElse(null)==i
            &&!i.isMastered(a)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.shouldRemove()
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.isToggled()&&(i.getTag()==null||!i.getTag().contains(DETONATED))
            &&i.canInteractSkill(a)&&config(a,i);
    }
    private static boolean freeEnergy(Mob a,boolean mustAfford){
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())&&x.getAura()>=0D
            &&x.getMagicule()>=(mustAfford?MP:0D);
    }
    private static boolean hardEntry(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t==null||!pair(a,t,i,false)||marks().containsKey(a.getUUID())||t.invulnerableTime!=0
            ||t.getHealth()<=DAMAGE+1F||!freeEnergy(a,true)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var x=TensuraStorages.getExistenceFrom(t);
        // Pinned TensuraSkill.getDefaultMasteryIncrement reads this live stock attribute.
        double masteryGain=a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return x!=null&&Double.isFinite(x.getSpiritualHealth())&&x.getSpiritualHealth()>DAMAGE+1D
            &&Double.isFinite(masteryGain)&&masteryGain>=0D&&masteryGain<=10D
            &&i.getMastery()+Math.max(0D,masteryGain)*8D+8D<i.getMaxMastery();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return hardEntry(a,a.getTarget(),i);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public double priority(){return 70D;}
    public double range(Mob a,ManasSkillInstance i){return 12D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static Frame newFrame(Mob a,LivingEntity t,ManasSkillInstance i,int k,TickingSkill h,Phase phase){
        if(ACTION.get()!=null||!hardEntry(a,t,i))return null;
        var s=TensuraStorages.getAbilityFrom(a);
        if(s==null||!s.isAbilityInActivePreset(k,i.getSkill(),0))return null;
        var p=s.getAbilitySlots(s.getActivePreset());
        if(k<0||k>=p.size())return null;
        return new Frame((OrcLordEntity)a,(Warden)t,i,k,h,phase);
    }
    private static boolean bound(Frame f,boolean crouched){
        if(ACTION.get()!=f||f.w.getGameTime()!=f.at||!pair(f.a,f.t,f.i,crouched)
            ||TensuraStorages.getExistenceFrom(f.a)!=f.ex||TensuraStorages.getExistenceFrom(f.t)!=f.foeEx)return false;
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.preset||!s.isAbilityInActivePreset(f.key,f.i.getSkill(),0))return false;
        var p=s.getAbilitySlots(f.preset);
        return f.key>=0&&f.key<p.size()&&p.get(f.key)==f.slot&&ScopedActionSlotMask.stillPrivate(f.slot)
            &&(!crouched||f.crouchOwned&&!f.crouchForeign);
    }
    private static boolean held(Frame f,TickingSkill h,int n){
        return h!=null&&h.matches(f.i.getSkill(),0,f.key)&&h.getDuration()==n&&f.book.getHeldSkills().size()==1
            &&f.book.getHeldSkills().getFirst()==h;
    }
    private static TickingSkill fresh(Frame f){
        var h=f.book.getHeldSkills();
        return h.size()==1&&held(f,h.getFirst(),0)?h.getFirst():null;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=newFrame(a,t,i,k,null,Phase.PRESS);if(f==null||!f.book.getHeldSkills().isEmpty())return false;
        ACTION.set(f);
        boolean ok=false;
        try{return ok=stock.getAsBoolean()&&f.dispatched&&f.enrolled!=null&&fresh(f)==f.enrolled&&bound(f,false);}
        catch(Decline blocked){return false;}finally{if(!ok)removeOwn(f,f.enrolled);ACTION.remove();}
    }
    static boolean chant(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int k,BooleanSupplier stock){
        var f=newFrame(a,t,i,k,h,Phase.CHANT);if(f==null||h.getDuration()<0||h.getDuration()>=CAST||!held(f,h,h.getDuration()))return false;
        ACTION.set(f);
        try{return stock.getAsBoolean()&&bound(f,false);}
        catch(Decline blocked){return false;}finally{ACTION.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill first,int k,Runnable stock){
        var f=newFrame(a,t,i,k,first,Phase.RELEASE);if(f==null||!held(f,first,CAST))return false;
        ACTION.set(f);
        try{
            stock.run();
            if(!f.dispatched||!f.paid||!f.markMade||!owned(f)||f.i.getCoolDown(0)!=CD
                ||!f.book.getHeldSkills().isEmpty()||!bound(f,false)||!below(f,DAMAGE)||f.t.invulnerableTime!=0)return false;
            f.phase=Phase.BURST;f.asking=false;f.accepted=false;f.dispatched=false;f.enrolled=null;
            try{
                crouch(f,true);
                if(!bound(f,true)||!f.i.canActivateSkill(f.a,0)||!f.i.canIgnoreCoolDown(f.a,0))return false;
                boolean started=f.book.startHoldSkill(i,k,0);
                f.second=f.enrolled;
                if(!started||f.second==null||fresh(f)!=f.second||!f.dispatched||!bound(f,true)||!owned(f))return false;
                boolean keep=f.second.tick(f.book,f.a); // Native age 0; returns false after genuine detonation.
                boolean complete=!keep&&f.privateBit.getBoolean(DETONATED)&&f.entered&&f.removed&&f.parts==2&&f.landed==2&&f.split&&f.i.getCoolDown(0)==CD
                    &&f.ex.getMagicule()==f.mp-MP&&f.ex.getAura()==f.ap;
                if(complete)Combat.directOutcome(a,t,ID,true);
                return complete;
            }finally{
                try{removeOwn(f,f.enrolled);}
                finally{if(f.crouchOwned&&!f.crouchForeign&&f.a.isShiftKeyDown())crouch(f,false);}
            }
        }catch(Decline|ScopedNativePegasusContactFrame.Declined blocked){return false;}
        finally{
            removeOwn(f,f.first);
            // Native expiry or a foreign different generation is never overwritten.
            if(f.mark!=null&&marks().get(f.a.getUUID())==f.rows
                &&f.rows.get(f.t.getId())==f.mark&&exactExpiry(f)){
                f.rows.remove(f.t.getId(),f.mark);
                if(f.rows.isEmpty())marks().remove(f.a.getUUID(),f.rows);
            }
            ACTION.remove();
        }
    }
    private static void crouch(Frame f,boolean value){
        f.crouchArm=value?1:2;
        try{f.a.setShiftKeyDown(value);}finally{f.crouchArm=0;}
    }
    public static void shift(Entity a,boolean value,Runnable stock){
        var f=ACTION.get();
        if(f==null||f.phase!=Phase.BURST||a!=f.a){stock.run();return;}
        if(!f.crouchForeign&&f.crouchArm==(value?1:2)){
            f.crouchArm=0;
            stock.run();f.crouchOwned=value&&f.a.isShiftKeyDown()&&!f.crouchForeign;
        }else{
            f.crouchForeign=true;f.crouchOwned=false;stock.run();
        }
    }
    public static boolean spiritFrame(LivingEntity t,Entity actor,DamageSource raw,BooleanSupplier stock){
        var f=ACTION.get();
        if(f==null||raw==null||f.component!=raw)return stock.getAsBoolean();
        if(f.actualSpirit||f.t!=t||f.a!=actor||!burst(f))return false;
        f.actualSpirit=true;
        try{return stock.getAsBoolean();}finally{f.actualSpirit=false;}
    }
    public static boolean blocked(LivingEntity t,DamageSource raw){
        var f=ACTION.get();return f!=null&&raw!=null&&f.component==raw;
    }
    public static boolean protectedSpirit(LivingEntity t,Entity actor,Changeable<?> exactSource){
        var f=ACTION.get();
        return f!=null&&f.actualSpirit&&f.component!=null&&f.t==t&&f.a==actor
            &&(exactSource==null||f.component!=exactSource.get()||!ScopedNuclearProtection.clear(t));
    }
    private static void removeOwn(Frame f,TickingSkill h){
        if(h==null||!h.matches(f.i.getSkill(),0,f.key)||SkillAPI.getSkillsFrom(f.a)!=f.book
            ||!f.book.getHeldSkills().removeIf(row->row==h))return;
        if(f.book.getHeldSkills().stream().noneMatch(row->row.getSkill()==f.i.getSkill()&&row.getMode()==0))
            f.i.removeAttributeModifiers(f.a,0);
        f.book.markDirty();
    }
    private static boolean dispatchable(Frame f,boolean release){
        return release?f.phase==Phase.RELEASE&&held(f,f.first,CAST)&&bound(f,false)
            :f.phase==Phase.PRESS&&f.book.getHeldSkills().isEmpty()&&bound(f,false)
             ||f.phase==Phase.BURST&&f.book.getHeldSkills().isEmpty()&&bound(f,true)&&owned(f);
    }
    public static EventResult permission(Changeable<?> skill,LivingEntity a,int k,int m,
            Changeable<?> age,Supplier<EventResult> stock){
        var f=ACTION.get();if(f==null||a!=f.a)return stock.get();
        boolean release=age!=null;
        if(f.asking||f.accepted||f.dispatched||skill.get()!=f.i||k!=f.key||m!=0||!dispatchable(f,release)
            ||release&&(!(age.get() instanceof Integer before)||before.intValue()!=CAST))throw new Decline();
        f.asking=true;
        try{
            var outcome=stock.get();
            if(outcome.isFalse())return outcome;
            if(skill.get()!=f.i||!dispatchable(f,release)
                ||release&&(!(age.get() instanceof Integer after)||after.intValue()!=CAST))throw new Decline();
            f.accepted=true;return outcome;
        }finally{f.asking=false;}
    }
    public static boolean validateRemote(ManasSkillInstance i,LivingEntity a,int k,int mode){
        var f=ACTION.get();return f!=null&&f.phase==Phase.BURST&&f.accepted&&!f.dispatched&&a==f.a&&i==f.i
            &&k==f.key&&mode==0&&dispatchable(f,false);
    }
    public static boolean nativeSecond(TickingSkill h,SkillStorage b,LivingEntity a){
        var f=ACTION.get();return f!=null&&a==f.a&&b==f.book&&f.phase==Phase.BURST
            &&h==f.second&&h==f.enrolled&&held(f,h,0)&&bound(f,true)&&owned(f);
    }
    public static void input(LivingEntity a,ManasSkillInstance i,int n,int k,int mode,boolean releasing,Runnable stock){
        var f=ACTION.get();if(f==null||a!=f.a){stock.run();return;}
        if(i!=f.i||k!=f.key||mode!=0||!f.accepted||f.dispatching||f.dispatched||!dispatchable(f,releasing)
            ||(releasing?n!=CAST:n!=0))throw new Decline();
        f.dispatching=true;f.dispatched=true;
        try{stock.run();}finally{f.dispatching=false;}
    }
    public static void enroll(LivingEntity a,ManasSkill nativeSkill,int k,int m,Runnable stock){
        var f=ACTION.get();if(f==null||a!=f.a){stock.run();return;}
        if(!f.accepted||!f.dispatched||f.dispatching||f.enrolling||f.enrolled!=null||k!=f.key||m!=0
            ||nativeSkill!=f.i.getSkill()||!dispatchable(f,false))throw new Decline();
        f.enrolling=true;
        try{
            stock.run();f.enrolled=fresh(f);
            if(f.enrolled==null||!bound(f,f.phase==Phase.BURST))throw new Decline();
        }finally{f.enrolling=false;}
    }
    public static boolean activation(ManasSkillInstance i,LivingEntity a,int m,BooleanSupplier stock){
        var f=ACTION.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        return i==f.i&&m==0&&f.accepted&&!f.dispatched&&dispatchable(f,f.phase==Phase.RELEASE)
            &&stock.getAsBoolean();
    }
    public static boolean heldInput(LivingEntity a,ManasSkillInstance i,int n,int mode){
        var f=ACTION.get();if(f==null||f.a!=a)return true;
        if(i!=f.i||mode!=0)return false;
        if(f.phase==Phase.CHANT)return n==f.first.getDuration()&&held(f,f.first,n)&&bound(f,false);
        return f.phase==Phase.BURST&&!f.checked&&n==0&&f.dispatched&&held(f,f.second,1)&&owned(f)&&bound(f,true)&&(f.checked=true);
    }
    public static CompoundTag privateBit(ManasSkillInstance i,LivingEntity a,Supplier<CompoundTag> stock){
        var f=ACTION.get();
        if(f==null||f.i!=i||f.a!=a)return stock.get();
        boolean admitted=f.phase==Phase.CHANT&&!f.dispatched&&held(f,f.first,f.first.getDuration())&&bound(f,false)
            ||f.phase==Phase.RELEASE&&f.dispatched&&f.dispatching&&held(f,f.first,CAST)&&bound(f,false)
            ||f.phase==Phase.BURST&&f.checked&&f.dispatched&&held(f,f.second,1)&&bound(f,true)&&owned(f);
        if(!admitted)throw new Decline();
        return f.privateBit;
    }
    public static LivingEntity aimed(LivingEntity a,double range,Supplier<LivingEntity> stock){
        var f=ACTION.get();if(f==null||a!=f.a)return stock.get();
        if(f.phase!=Phase.RELEASE||!f.dispatched||f.readTarget||range!=RANGE||!bound(f,false))return null;
        var t=stock.get();
        if(t!=f.t||!bound(f,false))return null;
        f.readTarget=true;return t;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTION.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.phase!=Phase.RELEASE||!f.readTarget||f.chargeTried||i!=f.i||mode!=0||!bound(f,false)
            ||!held(f,f.first,CAST)||marks().containsKey(f.a.getUUID())||f.t.invulnerableTime!=0
            ||!below(f,DAMAGE)||f.ex.getMagicule()!=f.mp||f.ex.getAura()!=f.ap)return true;
        f.chargeTried=true;
        if(stock.getAsBoolean())return true;
        f.paid=bound(f,false)&&f.ex.getMagicule()==f.mp-MP&&f.ex.getAura()==f.ap;
        return !f.paid;
    }
    public static int mark(ServerLevel w,LivingEntity a,LivingEntity t,IntSupplier stock){
        var f=ACTION.get();if(f==null||a!=f.a)return stock.getAsInt();
        if(f.phase!=Phase.RELEASE||w!=f.w||t!=f.t||!f.paid||f.mark!=null||marks().containsKey(a.getUUID())
            ||!bound(f,false)||!below(f,DAMAGE)||f.t.invulnerableTime!=0)throw new Decline();
        int n=stock.getAsInt();var rows=marks().get(a.getUUID());
        if(rows==null||!(rows.get(t.getId()) instanceof Mark m)||m.aci$constellationTarget()!=t||m.aci$constellationOwnerId()!=a.getId())
            throw new Decline();
        f.rows=rows;f.mark=m;f.deadline=m.aci$constellationExpiry().peekFirst();
        f.markMade=n==1&&owned(f)&&bound(f,false);
        if(!f.markMade)throw new Decline();
        return n;
    }
    private static boolean exactExpiry(Frame f){
        var q=f.mark.aci$constellationExpiry();
        return q.size()==1&&f.deadline!=null&&f.deadline.longValue()==f.at+LIFE&&q.peekFirst()==f.deadline;
    }
    private static boolean owned(Frame f){
        return f.rows!=null&&marks().get(f.a.getUUID())==f.rows&&f.rows.size()==1
            &&f.rows.get(f.t.getId())==f.mark&&exactExpiry(f);
    }
    private static boolean burst(Frame f){
        return ACTION.get()==f&&f.phase==Phase.BURST&&f.checked&&bound(f,true)&&held(f,f.second,1)
            &&f.ex.getMagicule()==f.mp-MP&&f.ex.getAura()==f.ap
            &&(f.removed?!marks().containsKey(f.a.getUUID()):owned(f));
    }
    private static boolean below(Frame f,float n){return n>0F&&Float.isFinite(n)&&f.t.getHealth()>n+1F;}
    private static boolean source(Frame f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d instanceof TensuraDamageSource s
            &&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0
            &&s.tensura$getAuraCost()==0D&&s.tensura$getMagiculeCost()==MP
            &&!d.is(TensuraTags.DamageTypes.IS_MENTAL)&&!TensuraDamageHelper.isHeat(d);
    }
    public static int detonate(ServerLevel w,LivingEntity a,DamageSource d,float total,IntSupplier stock){
        var f=ACTION.get();if(f==null||a!=f.a)return stock.getAsInt();
        if(f.entered||w!=f.w||!burst(f)||!source(f,d)||!d.is(TensuraDamageTypes.SPACE_ELEMENTAL)||total!=DAMAGE
            ||!(d instanceof TensuraDamageSource s)||s.tensura$getMagicType()!=Magic.MagicType.ASPECTUAL
            ||f.t.invulnerableTime!=0||!below(f,DAMAGE))throw new Decline();
        f.entered=true;f.raw=d;return stock.getAsInt();
    }
    public static Object remove(Map<?,?> map,Object key,Supplier<Object> stock){
        var f=ACTION.get();if(f==null||!(key instanceof UUID uuid)||!uuid.equals(f.a.getUUID()))return stock.get();
        if(map!=marks()||!f.entered||f.removed||!burst(f)||!below(f,DAMAGE)||f.t.invulnerableTime!=0)throw new Decline();
        Object old=stock.get();
        if(old!=f.rows)throw new Decline();
        f.removed=true;return old;
    }
    public static boolean startDamage(LivingEntity t,DamageSource d,float n,boolean reset,BooleanSupplier stock){
        var f=ACTION.get();if(f==null||d.getEntity()!=f.a)return stock.getAsBoolean();
        if(f.raw!=d||t!=f.t||!burst(f)||!f.removed||n!=DAMAGE||!reset||t.invulnerableTime!=0||!below(f,DAMAGE))throw new Decline();
        return stock.getAsBoolean();
    }
    public static boolean splitReset(LivingEntity t,int n,DamageSource d){
        var f=ACTION.get();if(f==null||d!=f.raw)return true;
        return !f.reset&&t==f.t&&burst(f)&&f.removed&&n==0&&t.invulnerableTime==0&&(f.reset=true);
    }
    public static boolean doubleDamage(Entity t,DamageSource a,float x,DamageSource b,float y,BooleanSupplier stock){
        var f=ACTION.get();
        if(f==null||f.raw==null||a.getEntity()!=f.a&&b.getEntity()!=f.a)return stock.getAsBoolean();
        if(t!=f.t||!burst(f)||!f.removed||!f.reset||f.split||!source(f,a)||!source(f,b)||a==b||a==f.raw||b==f.raw
            ||!a.is(TensuraDamageTypes.SPACE_ELEMENTAL)||!b.is(TensuraDamageTypes.MAGIC_GENERIC)||x!=DAMAGE*RATIO||y!=DAMAGE-x
            ||((TensuraDamageSource)a).tensura$getMagicType()!=Magic.MagicType.SPIRITUAL
            ||((TensuraDamageSource)b).tensura$getMagicType()!=Magic.MagicType.ASPECTUAL)throw new Decline();
        f.space=a;f.generic=b;f.split=true;
        return stock.getAsBoolean();
    }
    public static boolean half(Entity t,DamageSource d,float n,DamageSource a,DamageSource b,BooleanSupplier stock){
        var f=ACTION.get();if(f==null||!f.split||a!=f.space||b!=f.generic)return stock.getAsBoolean();
        float s=DAMAGE*RATIO;
        if(!burst(f)||t!=f.t||!source(f,d)||!below(f,n)||f.component!=null
            ||(f.parts==0?d!=f.generic||n!=DAMAGE-s||t.invulnerableTime!=0:
                f.parts!=1||d!=f.space||n!=s||t.invulnerableTime!=(f.writes==1?0:f.afterFirst)))throw new Decline();
        f.parts++;
        float hp=f.t.getHealth();double sp=f.foeEx==null?0D:f.foeEx.getSpiritualHealth();
        f.spBefore=sp;f.spiritualWritten=false;f.component=d;f.componentAmount=n;
        try{
            boolean ok=ScopedNativePegasusContactFrame.externalNonlethal(f.t,d,f.a,n,()->burst(f)&&f.component==d&&source(f,d),stock);
            if(ok&&(f.t.getHealth()<hp||f.foeEx!=null&&f.foeEx.getSpiritualHealth()<sp))f.landed++;
            return ok;
        }finally{
            f.component=null;
            if(f.parts==1)f.afterFirst=f.t.invulnerableTime;else f.afterSecond=f.t.invulnerableTime;
        }
    }
    public static boolean iframe(Entity t,int n,DamageSource a,DamageSource b){
        var f=ACTION.get();if(f==null||!f.split||a!=f.space||b!=f.generic)return true;
        return t==f.t&&burst(f)&&((n==0&&f.parts==1&&f.writes==0&&t.invulnerableTime==f.afterFirst)
            ||(n==20&&f.parts==2&&f.writes==1&&t.invulnerableTime==f.afterSecond))&&++f.writes>0;
    }
    public static boolean directFallback(DamageSource raw){
        var f=ACTION.get();return f==null||f.raw!=raw;
    }
    public static void spiritualValue(IExistence ex,double next,LivingEntity t,Entity actor,DamageSource d,DamageSource actual,
            Changeable<?> finalSource,Changeable<?> finalAmount,Runnable stock){
        var f=ACTION.get();
        if(f==null||f.component==null||d!=f.component){stock.run();return;}
        if(t!=f.t||actor!=f.a||ex==null||ex!=f.foeEx||!burst(f)||!source(f,d)||f.spiritualWritten
            ||actual!=d||finalSource.get()!=d||!(finalAmount.get() instanceof Float red)||!Float.isFinite(red)||red<=0F
            ||red>f.componentAmount||!Double.isFinite(next)||next<=0D||ex.getSpiritualHealth()!=f.spBefore
            ||next!=f.spBefore-(double)red)throw new Decline();
        f.spiritualWritten=true;stock.run();
    }
    public static RuntimeException rejectSpiritualLethal(){return new Decline();}
    public static boolean spiritualLethal(DamageSource d){
        var f=ACTION.get();return f==null||d!=f.component;
    }
}

