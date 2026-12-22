package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact TR Mysticism Dissolve mode 0: a genuine stored t0 and provider-owned, single-target Corrosion. */
public enum ScopedMysticCorroder implements AciApi.Adapter {
    INPUT;
    public static final String IMPL="io.github.Memoires.mysticism.ability.skill.unique.CorroderSkill";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:corroder");
    private static final double MP=100D,RANGE=8D;
    private static final int DURATION=200,AMP=1,NATIVE_RADIUS=10;
    private static final float DIRECT=10F;
    private static final ThreadLocal<Cast> FRAME=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Declined extends RuntimeException {
        static final Declined ONLY=new Declined();
        private Declined(){super(null,null,false,false);}
    }
    private static final class Pin {
        static final boolean EXACT=pinned();
        private static boolean pinned(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    static final class Residue {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final long born;
        long lastPulse=Long.MIN_VALUE;
        AbilitySlot nativeBlank;
        MobEffectInstance carrier;
        boolean revoked,armed;
        Residue(Mob a,Mob t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;w=(ServerLevel)a.level();born=w.getGameTime();}
        boolean live(){
            return !revoked&&a.level()==w&&t.level()==w&&w.getServer().isSameThread()&&w.getGameTime()-born<=DURATION+1L
                &&scene(a,t,i,false);
        }
    }
    private static final class Cast {
        final Mob a,t;final ManasSkillInstance i;final SkillStorage book;final ServerLevel w;final long born;
        final int key,preset;final AbilitySlot carrier;final Residue residue;
        TickingSkill held;AbilitySlot nativeBlank;MobEffectInstance supplied;
        boolean stored,pressed,pulsing,entered,attempted,paid,selected,direct,installing,installed,releasing,released;
        Cast(Mob a,Mob t,ManasSkillInstance i,SkillStorage book,int key,AbilitySlot carrier,int preset){
            this.a=a;this.t=t;this.i=i;this.book=book;this.key=key;this.carrier=carrier;this.preset=preset;
            w=(ServerLevel)a.level();born=w.getGameTime();residue=new Residue(a,t,i);
        }
        boolean slot(){
            var s=TensuraStorages.getAbilityFrom(a);
            if(s==null||s.getActivePreset()!=preset||a.level()!=w||w.getGameTime()!=born||SkillAPI.getSkillsFrom(a)!=book
                ||book.getSkill(ID).orElse(null)!=i||i.getOwningStorage()!=book)return false;
            var slots=s.getAbilitySlots(preset);
            return key>=0&&key<slots.size()&&slots.get(key)==carrier&&s.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean ownsHeld(){
            return held!=null&&book.getHeldSkills().size()==1&&book.getHeldSkills().getFirst()==held
                &&held.getDuration()==0&&held.matches(i.getSkill(),0,key);
        }
    }
    private static Holder<MobEffect> corrosion(){return TensuraMobEffects.getReference(TensuraMobEffects.CORROSION);}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedMysticCorroder&&Pin.EXACT;
    }
    static ScopedMysticCorroder adapter(ManasSkillInstance i){
        return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==2&&i.getSkill() instanceof Woven
            &&i.getSkill() instanceof TensuraSkill k&&IMPL.equals(k.getClass().getName())&&"corroder.dissolve".equals(k.getModeId(i,0))?INPUT:null;
    }
    private static boolean tune(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,0)!=MP||k.getAuraCost(a,i,0)!=0D)return false;
        try{
            var f=k.getClass().getDeclaredField("CONFIG");
            if(!f.trySetAccessible())return false;
            var c=f.get(null);if(c==null)return false;var t=c.getClass();
            return t.getField("dissolveRadius").getInt(c)==NATIVE_RADIUS&&t.getField("dissolveDamage").getFloat(c)==DIRECT
                &&t.getField("dissolveCorrosionLevel").getInt(c)==AMP&&t.getField("dissolveCorrosionDuration").getInt(c)==DURATION;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError x){return false;}
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean scene(Mob a,Mob t,ManasSkillInstance i,boolean input){
        if(a==null||t==null||adapter(i)==null||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldAddonInput(a,t,i))||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||!a.getActiveEffects().isEmpty()||t.getActiveEffects().stream().anyMatch(x->!x.is(corrosion()))
            ||a.getTarget()!=t||t.getTarget()!=a||!a.canAttack(t)||!t.canAttack(a)||!a.hasLineOfSight(t)
            ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||t.isInvulnerable()||!t.isPickable()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||RaceUtils.isSpiritual(t)
            ||i.getTag()!=null&&i.getTag().getBoolean("CrossCorrosionActivated")
            ||a.distanceToSqr(t)>(input?RANGE*RANGE:144D)||!tune(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&i.getOwningStorage()==book&&book.getSkill(ID).orElse(null)==i
            &&loaded(w,input?a.getBoundingBox().inflate(NATIVE_RADIUS):new AABB(a.position(),t.position()).inflate(1));
    }
    private static boolean reserve(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=MP+Math.max(1D,max*.1D)&&!a.hasInfiniteMaterials();
    }
    private static Mob foe(Mob a){return a.getTarget() instanceof Mob t?t:null;}
    private static boolean base(Mob a,Mob t,ManasSkillInstance i){
        return scene(a,t,i,true)&&!t.hasEffect(corrosion())&&t.getHealth()>DIRECT&&!i.onCoolDown(0)
            &&i.canActivateSkill(a,0)&&reserve(a)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return base(a,foe(a),i);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public boolean pressed(){return true;}
    public double priority(){return 60D;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&base(a,m,i);}
    private static Cast frame(LivingEntity a){var f=FRAME.get();return f!=null&&f.a==a?f:null;}
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    private static boolean live(Cast f){return !f.residue.revoked&&f.slot()&&scene(f.a,f.t,f.i,true)
        &&Combat.authorizesDirectPress(f.a,f.t,f.i,0);}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,SkillStorage book,int key,BooleanSupplier stock){
        if(FRAME.get()!=null||!(target instanceof Mob t)||!base(a,t,i)||!book.getHeldSkills().isEmpty())return false;
        var b=TensuraStorages.getAbilityFrom(a);
        if(b==null)return false;
        int preset=b.getActivePreset();var slots=b.getAbilitySlots(preset);
        if(key<0||key>=slots.size()||slots.get(key)==null)return false;
        var f=new Cast(a,t,i,book,key,slots.get(key),preset);
        if(!live(f))return false;
        FRAME.set(f);boolean finished=false;
        try{
            if(!stock.getAsBoolean()||!f.stored||!f.pressed||!f.ownsHeld()||!live(f))return false;
            f.pulsing=true;
            boolean did=i.onHeld(a,0,0);
            f.pulsing=false;
            // Native provider release is a no-op; still process the exact real stored input release.
            if(f.slot()&&f.ownsHeld()){
                f.releasing=true;
                try{book.handleSkillRelease(i,key,0,true);}finally{f.releasing=false;}
            }
            finished=did&&f.paid&&f.direct&&f.installed&&f.released&&f.residue.live();
            f.residue.armed=finished;
            return finished;
        }catch(Declined veto){return false;}
        finally{
            if(f.held!=null)book.getHeldSkills().removeIf(h->h==f.held);
            FRAME.remove();
            if(f.attempted)NEXT.put(a,f.born+60);
            if(!finished){f.residue.revoked=true;ScopedNightmareHybridStatus.revoke(f.residue);}
        }
    }
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.stored||f.i!=i||key!=f.key||mode!=0||!live(f)||!f.book.getHeldSkills().isEmpty()||!base(f.a,f.t,i))return false;
        f.stored=true;return stock.getAsBoolean();
    }
    public static void pressed(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.stored||f.pressed||f.i!=i||key!=f.key||mode!=0||!live(f)||!base(f.a,f.t,i))throw Declined.ONLY;
        f.pressed=true;stock.run();
    }
    public static void actualHeldEntry(LivingEntity a,ManasSkill skill,int key,int mode,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.pressed||f.held!=null||f.i.getSkill()!=skill||key!=f.key||mode!=0||!live(f)||!f.book.getHeldSkills().isEmpty())
            throw Declined.ONLY;
        stock.run();
        if(f.book.getHeldSkills().size()!=1)throw Declined.ONLY;
        var owned=f.book.getHeldSkills().getFirst();
        if(!owned.matches(skill,0,key)||owned.getDuration()!=0)throw Declined.ONLY;
        f.held=owned;
    }
    public static void release(LivingEntity a,ManasSkillInstance i,int key,int mode,int duration,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(!f.releasing||f.released||f.i!=i||key!=f.key||mode!=0||duration!=0||!f.slot()||!f.ownsHeld())throw Declined.ONLY;
        f.released=true;stock.run();
    }
    public static boolean held(LivingEntity a,ManasSkillInstance i,int duration,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.pulsing||f.entered||f.i!=i||duration!=0||mode!=0||!live(f)||!f.ownsHeld()||!base(f.a,f.t,i))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static boolean outOfEnergy(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=0||!live(f)||!f.ownsHeld()||!reserve(f.a))throw Declined.ONLY;
        f.attempted=true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==x&&Double.isFinite(x.getMagicule())
            &&Math.abs(mp-x.getMagicule()-MP)<1e-6&&x.getAura()==ap;
        return !f.paid||!live(f);
    }
    public static <T extends Entity> List<T> roster(LivingEntity actor,Level w,Class<T> kind,AABB box,Predicate<? super T> nativeFilter,
            Function<Predicate<? super T>,List<T>> stock){
        var f=frame(actor);if(f==null)return stock.apply(nativeFilter);
        if(!f.paid||f.selected||w!=f.w||!LivingEntity.class.equals(kind)||!kind.isInstance(f.t)||!box.equals(f.a.getBoundingBox().inflate(NATIVE_RADIUS))
            ||!loaded(f.w,box)||!live(f)||!f.ownsHeld())return List.of();
        f.selected=true;
        T original=kind.cast(f.t);
        Predicate<T> scoped=e->e==original&&nativeFilter.test(e)&&live(f);
        var result=stock.apply(scoped);
        return live(f)&&result.size()==1&&result.getFirst()==original?result:List.of();
    }
    private static boolean raw(DamageSource d,LivingEntity a){
        return d!=null&&d.is(TensuraDamageTypes.CORROSION)&&d.getEntity()==a&&d.getDirectEntity()==a&&d instanceof TensuraDamageSource;
    }
    public static boolean hurt(LivingEntity a,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.selected||f.direct||t!=f.t||amount!=DIRECT||!raw(d,a)
            ||!(d instanceof TensuraDamageSource x)||x.tensura$getAbilityInstance()!=f.i||x.tensura$getAbilityMode()!=0
            ||!live(f)||!f.ownsHeld()||t.hasEffect(corrosion()))return false;
        f.direct=true;return stock.getAsBoolean();
    }
    public static boolean status(LivingEntity a,LivingEntity t,Holder<MobEffect> k,int duration,int amp,boolean ambient,
            boolean particles,boolean icon,UUID source,AbilitySlot blank,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.direct||f.installing||f.installed||f.supplied!=null||f.t!=t||!k.equals(corrosion())||duration!=DURATION||amp!=AMP
            ||ambient||particles||!icon||!a.getUUID().equals(source)||blank==null||!blank.isEmpty()||blank.getMode()!=0
            ||t.hasEffect(k)||!live(f)||!f.ownsHeld())return false;
        f.nativeBlank=blank;f.installing=true;
        try{return f.installed=stock.getAsBoolean()&&f.supplied!=null&&t.getEffect(k)==f.supplied
            &&ScopedNightmareHybridStatus.ownsCarrier(f.supplied);}
        finally{f.installing=false;}
    }
    public static boolean nativeStatus(LivingEntity t,MobEffectInstance e,Entity direct,UUID source,AbilitySlot slot,BooleanSupplier stock){
        var f=FRAME.get();
        if(f==null||!f.installing||t!=f.t||slot!=f.nativeBlank)return stock.getAsBoolean();
        var m=(TensuraMobEffectInstance)(Object)e;
        if(f.supplied!=null||direct!=null||!e.is(corrosion())||e.getDuration()!=DURATION||e.getAmplifier()!=AMP
            ||!f.a.getUUID().equals(source)||!source.equals(m.tensura$getSource())||m.tensura$getSourceAbility()!=slot
            ||!slot.isEmpty()||!live(f)||!f.ownsHeld())return false;
        f.supplied=e;f.residue.nativeBlank=slot;f.residue.carrier=e;
        return ScopedNightmareHybridStatus.corroder(f.residue,f.a,t,e,()->f.residue.live(),stock);
    }
    static boolean governs(Object owner){return owner instanceof Residue;}
    static boolean claim(Object owner,LivingEntity victim,MobEffectInstance nativeEffect){
        if(!(owner instanceof Residue r)||r.t!=victim||!r.live()||!r.armed||nativeEffect.getAmplifier()!=AMP
            ||nativeEffect!=r.carrier||!nativeAttribution(r)||nativeEffect.getDuration()<=0||nativeEffect.getDuration()%20!=0
            ||r.w.getGameTime()==r.lastPulse)return false;
        r.lastPulse=r.w.getGameTime();return true;
    }
    private static boolean nativeAttribution(Residue r){
        if(r.carrier==null||r.t.getEffect(corrosion())!=r.carrier)return false;
        var actual=(TensuraMobEffectInstance)(Object)r.carrier;
        return r.a.getUUID().equals(actual.tensura$getSource())&&actual.tensura$getSourceAbility()==r.nativeBlank
            &&r.nativeBlank!=null&&r.nativeBlank.isEmpty()&&r.nativeBlank.getMode()==0;
    }
    static boolean dot(Object owner,LivingEntity victim,DamageSource d,float amount){
        return owner instanceof Residue r&&r.t==victim&&r.live()&&r.armed&&nativeAttribution(r)&&raw(d,r.a)&&amount==4F
            &&d instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null&&x.tensura$getAbilityMode()==-1;
    }
    private static boolean left(Object o,Entity who,Entity next){
        return o instanceof Residue r&&(who==r.a&&next!=r.t||who==r.t&&next!=r.a);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();var f=FRAME.get();
        if(f!=null&&left(f.residue,a,next))f.residue.revoked=true;
        ScopedNightmareHybridStatus.revokeIf(o->left(o,a,next));
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();var f=FRAME.get();if(f!=null&&left(f.residue,a,null))f.residue.revoked=true;
        ScopedNightmareHybridStatus.revokeIf(o->left(o,a,null));
        NEXT.remove(a);
    }
    static void stopped(ServerStoppedEvent e){
        ScopedNightmareHybridStatus.revokeIf(o->o instanceof Residue r&&r.w.getServer()==e.getServer());
        NEXT.keySet().removeIf(a->a.level().getServer()==e.getServer());
    }
}
