package dev.tensura.aci;

import io.github.manasmods.tensura.damage.TensuraDamageSource;

import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.WindCutterMagic;
import io.github.manasmods.tensura.ability.skill.unique.PrideSkill;
import io.github.manasmods.tensura.ability.subclass.ISubAbilityModeHolder;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.LesserDaemonEntity;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.entity.projectile.magic.WindBladeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import java.util.*;
import java.util.function.*;

/** Observe a real incoming Wind Cutter copy; dispatch the stock holder's own retained child. */
public final class ScopedPrideCopy {
    public static final String PRIDE_TYPE="io.github.manasmods.tensura.ability.skill.unique.PrideSkill";
    public static final String CHILD_TYPE="io.github.manasmods.tensura.ability.magic.aspectual.wind.WindCutterMagic";
    public static final String DONOR_TYPE="io.github.manasmods.tensura.entity.monster.LesserDaemonEntity";
    private static final ResourceLocation ROOT=ResourceLocation.parse("tensura:pride"), WIND=ResourceLocation.parse("tensura:wind_cutter"),
        CASTING=ResourceLocation.parse("tensura:wind_cutter_casting");
    private static final int CHANT=40, ROOT_MODE=1, CHILD_MODE=0;
    private static final double MP=500D;
    private static final ScopeDeclined STOP=new ScopeDeclined();
    private static final class ScopeDeclined extends RuntimeException { ScopeDeclined(){super(null,null,false,false);} }
    private static final class Pins { static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)
        &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair(); }
    public interface PrideWoven {}
    public interface WindWoven {}
    private record Pair(Mob a,Mob foe,ServerLevel level,ManasSkillInstance parent,SkillStorage book){}
    private record Receipt(Pair pair,ManasSkillInstance child,DamageSource incoming,long received){}
    private static final Map<WindBladeProjectile,Donor> DONORS=new WeakHashMap<>();
    private static final Map<Mob,Receipt> PENDING=new IdentityHashMap<>(), RECEIPTS=new IdentityHashMap<>();
    private static final Map<Mob,Cast> HOLDS=new IdentityHashMap<>();
    private static final Map<WindBladeProjectile,Flight> FLYING=new WeakHashMap<>();
    private static final ThreadLocal<Donor> DONOR=new ThreadLocal<>();
    private static final ThreadLocal<Learning> LEARNING=new ThreadLocal<>();
    private static final ThreadLocal<Cast> CAST=new ThreadLocal<>();
    private static final ThreadLocal<Impact> IMPACT=new ThreadLocal<>();
    private static final Set<WindBladeProjectile> MARKED=Collections.newSetFromMap(new WeakHashMap<>());
    private static final class Donor {
        final Pair pair;
        ManasSkillInstance original;
        WindBladeProjectile body;
        boolean committed;
        Donor(Pair pair){this.pair=pair;}
    }
    private static final class Learning {
        final Pair p;final DamageSource source;final AbilitySlot carrier;final NativeSlot lease;
        ManasSkillInstance child,created;boolean attempted,suspending,nativeLearning;
        Learning(Pair p,DamageSource source,AbilitySlot carrier,NativeSlot lease){this.p=p;this.source=source;this.carrier=carrier;this.lease=lease;}
    }
    private enum Phase { PRESS,HOLD,RELEASE }
    private static final class Cast {
        final Receipt r;final NativeSlot slot;final long start;
        final Map<AttributeInstance,AttributeModifier> modifiers=new IdentityHashMap<>();
        AbilitySlot carrier;TickingSkill held;Phase phase;int tick=-1;long last=-1;
        boolean entered,dispatched,selected,paid,payTried,offered,retired;
        WindBladeProjectile body;
        Cast(Receipt r,NativeSlot slot){this.r=r;this.slot=slot;start=r.pair.level.getGameTime();}
        void close(){retired=true;modifiers.forEach((a,m)->{if(a.getModifier(CASTING)==m)a.removeModifier(CASTING);});}
    }
    private record Flight(Receipt r,Vec3 vector,long until){}
    private static final class Impact {
        final WindBladeProjectile body;final Flight flight;
        DamageSource first,second,last;
        Vec3 trueImpulse;
        boolean split,inside,used,damage,pushing;
        Impact(WindBladeProjectile body,Flight flight){this.body=body;this.flight=flight;}
    }
    private ScopedPrideCopy(){}
    private static boolean on(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedPrideCopy&&!Settings.legacyNativeAdapters&&Pins.EXACT;}
    private static boolean scene(Pair p){
        if(!on()||p==null)return false;
        var a=p.a;var t=p.foe;var w=p.level;var i=p.parent;
        if(a.getClass()!=OrcLordEntity.class||t.getClass()!=LesserDaemonEntity.class||!(i.getSkill() instanceof PrideWoven)
          ||i.getSkill().getClass()!=PrideSkill.class||!ROOT.equals(i.getSkillId())||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
          ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)
          ||a.level()!=w||t.level()!=w||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
          ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||SpellcraftPriority.blocks(a)||ScopedBlastStep.prioritized(a)
          ||SkillAPI.getSkillsFrom(a)!=p.book||p.book.getSkill(ROOT).orElse(null)!=i||p.book.getSkill(WIND).isPresent()
          ||a.isBaby()||t.isBaby()||a.isInLiquid()||t.isInLiquid()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
          ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0D
          ||!ScopedNuclearProtection.clear(t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)<16D||a.distanceToSqr(t)>144D
          ||w.getNearestPlayer(a,56D)!=null||w.getNearestPlayer(t,56D)!=null)return false;
        return true;
    }
    private static Pair pair(Mob a,LivingEntity t){
        if(!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w))return null;
        var b=SkillAPI.getSkillsFrom(a);if(b==null)return null;var i=b.getSkill(ROOT).orElse(null);
        if(i==null)return null;var p=new Pair(a,foe,w,i,b);return scene(p)?p:null;
    }
    private static boolean blade(LivingEntity e,ManasSkillInstance i){
        if(i==null||!WIND.equals(i.getSkillId())||i.getSkill().getClass()!=WindCutterMagic.class||i.getModes()!=1||i.shouldRemove()
          ||i.isTemporarySkill()||!Double.isFinite(i.getMastery())||i.getMastery()<0D)return false;
        var n=(WindCutterMagic)i.getSkill();
        return n.getMagiculeCost(e,i,0)==MP&&n.getAuraCost(e,i,0)==0D;
    }
    private static boolean child(Pair p,ManasSkillInstance i){
        var children=p.parent.getSubInstances();
        var rows=ISubAbilityModeHolder.getSubSlots(p.parent);
        return scene(p)&&blade(p.a,i)&&i.getSkill() instanceof WindWoven&&i.isSubInstance()&&i.getParentSkill()==p.parent.getSkill()
          &&children.size()==1&&children.get(i.getSkill())==i&&rows.size()==1&&rows.getFirst().getSkill()==i.getSkill()
          &&rows.getFirst().getMode()==0&&p.parent.getModes()==2&&i.canInteractSkill(p.a)&&i.canActivateSkill(p.a,0)
          &&!i.isMastered(p.a)&&((WindCutterMagic)i.getSkill()).getCastingTime(i,p.a)==CHANT;
    }
    private static boolean empty(Pair p){
        return p.parent.getSubInstances().isEmpty()&&ISubAbilityModeHolder.getSubSlots(p.parent).isEmpty()&&p.parent.getModes()==1;
    }
    private static AbilitySlot carrier(Pair p,int index,int mode){
        var b=TensuraStorages.getAbilityFrom(p.a);
        if(b==null||!b.isAbilityInActivePreset(index,p.parent.getSkill(),mode))return null;
        return b.getAbilitySlots(b.getActivePreset()).get(index);
    }
    public static void donor(LesserDaemonEntity d,LivingEntity recipient,Runnable stock){
        if(!on()||DONOR.get()!=null||!(recipient instanceof OrcLordEntity a)){stock.run();return;}
        var p=pair(a,d);
        if(p==null||!empty(p)){stock.run();return;}
        var f=new Donor(p);DONOR.set(f);
        try{stock.run();}
        finally{DONOR.remove();if(f.body!=null&&!f.committed)DONORS.remove(f.body,f);}
    }
    public static void donorSkill(WindBladeProjectile b,ManasSkillInstance original,Runnable stock){
        stock.run();
        var f=DONOR.get();if(f==null||f.body!=null||b.getOwner()!=f.pair.foe||!scene(f.pair)||!blade(f.pair.foe,original)
          ||original.isSubInstance()||SkillAPI.getSkillsFrom(f.pair.foe).getSkill(WIND).orElse(null)!=original)return;
        f.original=original;f.body=b;
    }
    public static boolean donorBody(Level w,Entity b,BooleanSupplier stock){
        var f=DONOR.get();if(f==null||f.body!=b||b.level()!=w||!scene(f.pair))return stock.getAsBoolean();
        boolean yes=stock.getAsBoolean();
        if(yes&&f.pair.level.getEntity(b.getUUID())==b&&f.body.getOwner()==f.pair.foe){
            f.committed=true;DONORS.put(f.body,f);
        }
        return yes;
    }
    private static boolean source(DamageSource d,WindBladeProjectile p,Mob a,ManasSkillInstance nativeInstance){
        if(d==null||d.getEntity()!=a||d.getDirectEntity()!=p||!d.is(TensuraDamageTypes.WIND_ELEMENTAL)
          ||((TensuraDamageSource)(Object)d).tensura$getAbilityMode()!=0)return false;
        var copy=((TensuraDamageSource)(Object)d).tensura$getAbilityInstance();
        return copy!=null&&copy.getSkill()==nativeInstance.getSkill()&&copy.getParentSkill()==nativeInstance.getParentSkill()
          &&copy.getRemoveTime()==nativeInstance.getRemoveTime();
    }
    public static boolean observe(ManasSkillInstance i,LivingEntity a,DamageSource d,float n,BooleanSupplier stock){
        if(!on()||d==null||!(d.getDirectEntity() instanceof WindBladeProjectile body)||!Float.isFinite(n)||n<=0F||n>30F)return stock.getAsBoolean();
        var f=DONORS.get(body);
        if(f==null||f.pair.a!=a||f.pair.parent!=i||body.getOwner()!=f.pair.foe||!scene(f.pair)||!empty(f.pair)||i.onCoolDown(0)
          ||SkillAPI.getSkillsFrom(f.pair.foe).getSkill(WIND).orElse(null)!=f.original
          ||!i.canActivateSkill(a,0)||!source(d,body,f.pair.foe,f.original)||!f.pair.book.getHeldSkills().isEmpty()
          ||LEARNING.get()!=null||CAST.get()!=null||a.getHealth()<=60F||PENDING.containsKey(f.pair.a))return stock.getAsBoolean();
        var slot=NativeSlot.choose(f.pair.a,i,0,true);
        if(slot==null)return stock.getAsBoolean();
        final boolean[] ran={false};final boolean[] result={false};
        slot.perform(f.pair.a,i,0,()->{
            var c=carrier(f.pair,slot.index(),0);if(c==null)return false;
            var l=new Learning(f.pair,d,c,slot);
            LEARNING.set(l);ran[0]=true;
            try{
                result[0]=stock.getAsBoolean();
                if(l.child!=null&&child(f.pair,l.child)&&carrier(f.pair,slot.index(),0)==c)
                    PENDING.put(f.pair.a,new Receipt(f.pair,l.child,d,f.pair.level.getGameTime()));
                return result[0];
            }catch(ScopeDeclined ignored){result[0]=true;return true;}
            finally{LEARNING.remove();}
        });
        return ran[0]?result[0]:stock.getAsBoolean();
    }
    public static boolean learned(ManasSkillInstance root,LivingEntity a,ManasSkill nativeSkill,int mode,double chance,BooleanSupplier stock){
        var l=LEARNING.get();if(l==null||l.p.a!=a||l.p.parent!=root)return stock.getAsBoolean();
        if(l.attempted||mode!=0||!WIND.equals(nativeSkill.getRegistryName())||!scene(l.p)||!empty(l.p)
          ||carrier(l.p,l.lease.index(),0)!=l.carrier||chance!=(root.isMastered(a)?100D:20D))return false;
        l.attempted=true;
        boolean accepted=custody(root,a,()->{
            l.nativeLearning=true;
            try{return stock.getAsBoolean();}finally{l.nativeLearning=false;}
        });
        if(accepted){
            var i=root.getSubInstances().get(nativeSkill);
            if(i!=null&&i==l.created&&child(l.p,i))l.child=i;
        }
        return accepted;
    }
    public static void wound(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof Mob m)||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F)return;
        var r=PENDING.get(m);
        if(r!=null&&r.incoming==e.getSource()&&r.received==r.pair.level.getGameTime()&&child(r.pair,r.child)){
            PENDING.remove(m,r);RECEIPTS.put(m,r);
        }
    }
    private static boolean vector(Vec3 d){return d!=null&&Double.isFinite(d.x)&&Double.isFinite(d.y)&&Double.isFinite(d.z);}
    private static boolean clear(Pair p,Entity except,Vec3 from,Vec3 to){
        if(!vector(from)||!vector(to))return false;
        AABB box=new AABB(from,to).inflate(1D);var w=p.level;
        return w.getWorldBorder().isWithinBounds(box)
          &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
          &&w.clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,
              net.minecraft.world.level.ClipContext.Fluid.NONE,except)).getType()==HitResult.Type.MISS
          &&w.getEntities(except,box,e->e!=p.a&&e!=p.foe&&e.isAlive()&&e.isPickable()).isEmpty();
    }
    private static boolean orient(Pair p){
        var a=p.a;var t=p.foe;var target=t.getBoundingBox().getCenter().add(0D,.25D,0D);
        a.lookAt(Anchor.EYES,target);a.setYHeadRot(a.getYRot());
        var from=a.getEyePosition().add(0D,-.25D,0D);
        return clear(p,a,from,t.getBoundingBox().getCenter())&&
            t.getBoundingBox().inflate(.05D).clip(from,from.add(a.getLookAngle().scale(14D))).isPresent();
    }
    private static boolean follow(Receipt r){return r!=null&&RECEIPTS.get(r.pair.a)==r&&child(r.pair,r.child)&&
        r.pair.level.getGameTime()-r.received<=180L&&r.pair.foe.getHealth()>=20F&&r.pair.foe.getAbsorptionAmount()==0F;}
    private static boolean reserve(Receipt r){
        var a=r.pair.a;var st=TensuraStorages.getExistenceFrom(a);var i=r.child;
        return st!=null&&Double.isFinite(st.getAura())&&Double.isFinite(st.getMagicule())&&st.getMagicule()>=MP+50D
            &&!i.onCoolDown(0)&&!r.pair.parent.onCoolDown(ROOT_MODE)
            &&i.getMastery()+4D<i.getMaxMastery()&&a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN)<=4D;
    }
    static boolean start(Mob a,LivingEntity t,SkillStorage storage){
        var r=RECEIPTS.get(a);
        if(CAST.get()!=null||LEARNING.get()!=null||HOLDS.containsKey(a)||!follow(r)||r.pair.foe!=t||r.pair.book!=storage
          ||!storage.getHeldSkills().isEmpty()||!reserve(r)||!orient(r.pair))return false;
        var slot=NativeSlot.choose(a,r.pair.parent,ROOT_MODE,true);
        if(slot==null||!slot.temporary())return false;
        var c=new Cast(r,slot);var p=r.pair;
        HOLDS.put(a,c);
        boolean started=false;
        try{
            started=slot.perform(a,p.parent,ROOT_MODE,()->{
                frame(c,Phase.PRESS);
                if(c.carrier==null)return false;
                return storage.startHoldSkill(p.parent,slot.index(),ROOT_MODE)&&c.entered&&c.held!=null
                  &&valid(c)&&!c.modifiers.isEmpty()&&ownsModifiers(c);
            });
            return started;
        }catch(ScopeDeclined ignored){return false;}
        finally{CAST.remove();if(!started)close(c,true);}
    }
    private static void frame(Cast c,Phase p){
        c.phase=p;c.entered=c.dispatched=c.selected=false;c.carrier=carrier(c.r.pair,c.slot.index(),ROOT_MODE);
        CAST.set(c);
    }
    private static boolean valid(Cast c){
        var p=c.r.pair;
        return !c.retired&&follow(c.r)&&c.carrier!=null&&carrier(p,c.slot.index(),ROOT_MODE)==c.carrier
            &&p.level.getGameTime()-c.start<=CHANT+5L;
    }
    private static boolean ownsModifiers(Cast c){
        return c.modifiers.keySet().stream().allMatch(a->a.getModifier(CASTING)==c.modifiers.get(a));
    }
    private static void close(Cast c,boolean remove){
        c.close();var p=c.r.pair;
        if(remove&&c.held!=null)p.book.getHeldSkills().removeIf(x->x==c.held);
        if(remove)HOLDS.remove(p.a,c);
        if(c.payTried||c.body!=null)RECEIPTS.remove(p.a,c.r);
        if(c.body!=null&&!c.offered){FLYING.remove(c.body);c.body.discard();}
    }
    static Boolean held(TickingSkill h,SkillStorage b,Mob a){
        var c=HOLDS.get(a);
        if(c==null||c.held!=h)return null;
        if(c.retired)return false;
        var p=c.r.pair;int n=h.getDuration();boolean keep=false;
        try {
            if(CAST.get()!=null||b!=p.book||!follow(c.r)||!reserve(c.r)||!ownsModifiers(c)||n!=c.tick+1||n>CHANT
              ||p.level.getGameTime()<=c.last||h.getMode()!=ROOT_MODE||h.getKeyNumber()!=c.slot.index()
              ||p.book.getHeldSkills().size()!=1||p.book.getHeldSkills().getFirst()!=h)return false;
            c.last=p.level.getGameTime();c.tick=n;
            if(n<CHANT){
                keep=c.slot.perform(a,p.parent,ROOT_MODE,()->{
                    frame(c,Phase.HOLD);
                    return valid(c)&&p.parent.onHeld(a,n,ROOT_MODE)&&c.entered&&valid(c)&&ownsModifiers(c);
                });
                return keep;
            }
            if(!orient(p))return false;
            c.slot.perform(a,p.parent,ROOT_MODE,()->{
                frame(c,Phase.RELEASE);
                if(!valid(c))return false;
                b.handleSkillRelease(p.parent,c.slot.index(),ROOT_MODE,true);
                return c.paid&&c.offered;
            });
            return false;
        }catch(ScopeDeclined ignored){return false;}
        finally{CAST.remove();if(!keep)close(c,false);}
    }
    private static Cast cast(LivingEntity a){var c=CAST.get();return c!=null&&c.r.pair.a==a?c:null;}
    public static boolean startNative(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var c=cast(a);if(c==null)return stock.getAsBoolean();
        if(c.phase!=Phase.PRESS||c.dispatched||c.r.pair.parent!=i||key!=c.slot.index()||mode!=ROOT_MODE||!valid(c))return false;
        c.dispatched=true;return stock.getAsBoolean();
    }
    public static void releaseNative(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean skip,Runnable stock){
        var c=cast(a);
        if(c==null){stock.run();return;}
        if(c.phase!=Phase.RELEASE||c.dispatched||!skip||c.r.pair.parent!=i||key!=c.slot.index()||mode!=ROOT_MODE||!valid(c))return;
        c.dispatched=true;stock.run();
    }
    public static Object selected(LivingEntity a,ManasSkillInstance i,Object actual,boolean press){
        var c=cast(a);if(c==null)return actual;
        if(!c.dispatched||c.selected||actual!=i||i!=c.r.pair.parent||press!=(c.phase==Phase.PRESS)||!valid(c))return null;
        c.selected=true;return actual;
    }
    public static void nativeRecord(LivingEntity a,ManasSkill s,int key,int mode,Runnable stock){
        var c=cast(a);if(c==null){stock.run();return;}
        var p=c.r.pair;
        if(c.phase!=Phase.PRESS||!c.selected||!c.entered||s!=p.parent.getSkill()||key!=c.slot.index()||mode!=ROOT_MODE
          ||!p.book.getHeldSkills().isEmpty()||!valid(c)||!ownsModifiers(c))throw STOP;
        stock.run();
        if(p.book.getHeldSkills().size()!=1)throw STOP;
        var h=p.book.getHeldSkills().getFirst();
        if(h.getDuration()!=0||!h.matches(s,ROOT_MODE,key))throw STOP;
        c.held=h;
    }
    private static void childEntry(Cast c,Phase phase,ManasSkillInstance chil,ManasSkillInstance par,int key,int mode,int tick){
        if(c.phase!=phase||c.entered||c.r.child!=chil||c.r.pair.parent!=par||mode!=0||!valid(c)
          ||phase!=Phase.HOLD&&(!c.selected||c.slot.index()!=key)||phase!=Phase.PRESS&&c.tick!=tick)throw STOP;
        c.entered=true;
    }
    public static void childPress(ManasSkillInstance i,LivingEntity a,int key,int mode,ManasSkillInstance parent,Runnable stock){
        var c=cast(a);
        if(c!=null)childEntry(c,Phase.PRESS,i,parent,key,mode,-1);
        stock.run();
    }
    public static boolean childHold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,ManasSkillInstance parent,BooleanSupplier stock){
        var c=cast(a);
        if(c!=null)childEntry(c,Phase.HOLD,i,parent,-1,mode,ticks);
        return stock.getAsBoolean();
    }
    public static void childRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,ManasSkillInstance parent,Runnable stock){
        var c=cast(a);
        if(c!=null)childEntry(c,Phase.RELEASE,i,parent,key,mode,ticks);
        stock.run();
    }
    public static boolean emptyTemplate(ManasSkillInstance i,LivingEntity a,int mode,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var c=cast(a);if(c==null||c.r.child!=i)return stock.getAsBoolean();
        if(c.phase!=Phase.PRESS||!c.entered||!valid(c)||mode!=0||stat.getModifier(id)!=null||stat.getModifier(CASTING)!=null)throw STOP;
        return stock.getAsBoolean();
    }
    public static void attr(ManasSkillInstance i,LivingEntity a,int mode,AttributeInstance stat,AttributeModifier add,Runnable stock){
        var c=cast(a);if(c==null||c.r.child!=i){stock.run();return;}
        if(c.phase!=Phase.PRESS||!c.entered||!valid(c)||mode!=0||!CASTING.equals(add.id())||c.modifiers.containsKey(stat)
          ||stat.getModifier(CASTING)!=null||!Double.isFinite(add.amount()))throw STOP;
        c.modifiers.put(stat,add);stock.run();if(stat.getModifier(CASTING)!=add)throw STOP;
    }
    public static boolean releaseAttr(ManasSkillInstance i,LivingEntity a,int mode,AttributeInstance stat,ResourceLocation id,BooleanSupplier stock){
        var c=cast(a);
        if(c==null||c.r.child!=i||mode!=0||!CASTING.equals(id))return stock.getAsBoolean();
        var own=c.modifiers.get(stat);return own!=null&&stat.getModifier(CASTING)==own&&stock.getAsBoolean();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var c=cast(a);if(c==null)return stock.getAsBoolean();
        if(c.phase!=Phase.RELEASE||!c.entered||c.r.child!=i||m!=0||!valid(c)||c.payTried||!reserve(c.r)||!ownsModifiers(c))return true;
        c.payTried=true;var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        c.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x&&mp-x.getMagicule()==MP&&ap==x.getAura()&&valid(c);
        return !c.paid;
    }
    private static boolean shape(WindBladeProjectile p,ManasSkillInstance chil){
        return p.getClass()==WindBladeProjectile.class&&!p.noPhysics&&p.isNoGravity()&&p.getSpeed()==1.5F&&p.getDamage()==10F
          &&p.getSecondaryDamage()==30F&&p.getKnockForce()==2F&&p.getKnockResistNegate()==0F&&p.getMode()==0
          &&p.getMpCost()==MP&&p.getApCost()==0D&&p.getArmorHurt()==0&&p.getBurnTicks()==0&&p.getHitRadius()==0F
          &&p.getExplosionRadius()==0F&&p.getEffectRange()==0F&&p.getMobEffect()==null&&p.getDelayTick()==0
          &&!p.isPiercingBlock()&&!p.isPiercingEntity()&&!p.isIgnoreInvulnerabilityOnHit()&&p.isElementalAttack()
          &&p.getSkill()!=null&&p.getSkill().getSkill()==chil.getSkill()&&p.getSkill().getParentSkill()==chil.getParentSkill();
    }
    public static boolean place(Level w,Entity e,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var c=cast(a);if(c==null)return stock.getAsBoolean();var p=c.r.pair;
        if(c.phase!=Phase.RELEASE||!c.paid||c.body!=null||!valid(c)||c.r.child!=i||w!=p.level||!(e instanceof WindBladeProjectile b)
          ||b.getOwner()!=a||!shape(b,i)||b.getAge()!=0||!ownsModifiers(c))throw STOP;
        var from=b.getBoundingBox().getCenter();var v=b.getDeltaMovement();
        if(!vector(v)||v.lengthSqr()<.2D||v.lengthSqr()>9D||from.distanceToSqr(a.getEyePosition())>4D)throw STOP;
        var direction=v.normalize();var point=p.foe.getBoundingBox().inflate(.08D).clip(from,from.add(direction.scale(15D)));
        if(point.isEmpty()||!clear(p,b,from,point.get()))throw STOP;
        c.body=b;MARKED.add(b);
        c.offered=stock.getAsBoolean()&&p.level.getEntity(b.getUUID())==b&&valid(c)&&shape(b,i);
        if(!c.offered)throw STOP;
        FLYING.put(b,new Flight(c.r,direction,p.level.getGameTime()+16L));return true;
    }
    public static boolean marked(Entity e){return e instanceof WindBladeProjectile p&&MARKED.contains(p);}
    private static boolean flightValid(WindBladeProjectile b,Flight f){
        if(f==null||b.isRemoved())return false;var r=f.r;var p=r.pair;var v=b.getDeltaMovement();var from=b.getBoundingBox().getCenter();
        return scene(p)&&child(p,r.child)&&p.level.getEntity(b.getUUID())==b&&b.getOwner()==p.a
          &&shape(b,r.child)&&p.level.getGameTime()<f.until&&vector(v)&&v.lengthSqr()>=.2D&&v.lengthSqr()<=9D
          &&v.normalize().dot(f.vector)>.9995D&&clear(p,b,from,from.add(v));
    }
    public static boolean flight(Entity p){return !marked(p)||flightValid((WindBladeProjectile)p,FLYING.get(p));}
    public static boolean allow(Entity b,Entity e){
        if(!marked(b))return true;var f=FLYING.get(b);
        return f!=null&&e==f.r.pair.foe&&flight(b)&&b.distanceToSqr(e)<=16D;
    }
    public static void impact(Entity p,Entity t,Runnable stock){
        if(!marked(p)){stock.run();return;}
        if(IMPACT.get()!=null||!allow(p,t))return;
        var f=new Impact((WindBladeProjectile)p,FLYING.get(p));IMPACT.set(f);
        try{stock.run();}
        catch(ScopeDeclined ignored){}
        finally{IMPACT.remove();p.discard();}
    }
    private static boolean impactLive(Impact f){
        return IMPACT.get()==f&&allow(f.body,f.flight.r.pair.foe)&&f.flight.r.pair.foe.isAlive();
    }
    public static boolean split(Entity b,Entity target,DamageSource d,float amount,DamageSource d2,float second,BooleanSupplier stock){
        if(!marked(b))return stock.getAsBoolean();
        var f=IMPACT.get();
        if(f==null||f.body!=b||f.used||f.split||target!=f.flight.r.pair.foe||!impactLive(f)||amount!=10F||second!=30F)return false;
        var p=f.flight.r.pair;
        if(!source(d,f.body,p.a,f.flight.r.child)||!source(d2,f.body,p.a,f.flight.r.child)||d==d2
          ||((TensuraDamageSource)(Object)d).tensura$getMagicType()!=io.github.manasmods.tensura.ability.magic.Magic.MagicType.SPIRITUAL
          ||((TensuraDamageSource)(Object)d2).tensura$getMagicType()!=io.github.manasmods.tensura.ability.magic.Magic.MagicType.ASPECTUAL)return false;
        f.first=d;f.second=d2;f.split=true;f.used=true;
        try{boolean yes=stock.getAsBoolean();f.damage=yes;return yes;}
        finally{f.split=false;}
    }
    public static boolean physical(Entity t,DamageSource d,float n,BooleanSupplier stock){
        var f=IMPACT.get();if(f==null||d!=f.first&&d!=f.second)return stock.getAsBoolean();
        var p=f.flight.r.pair;
        if(!f.split||f.inside||t!=p.foe||!impactLive(f)||n!=(d==f.first?10F:30F))return false;
        f.inside=true;f.last=d;
        try{return ScopedNativePegasusContactFrame.prideComponent(p.foe,d,p.a,f.body,n,()->impactLive(f),stock);}
        finally{f.inside=false;}
    }
    public static boolean blocked(LivingEntity t,DamageSource source){
        var f=IMPACT.get();return f!=null&&f.inside&&f.last==source&&t==f.flight.r.pair.foe;
    }
    public static boolean iframe(Entity t,int n,DamageSource one,DamageSource two){
        var f=IMPACT.get();if(f==null||one!=f.first&&two!=f.second)return true;
        return f.split&&t==f.flight.r.pair.foe&&one==f.first&&two==f.second&&(n==0||n==20)&&impactLive(f);
    }
    public static void impulse(Entity b,Entity t,Runnable stock){
        if(!marked(b)){stock.run();return;}
        var f=IMPACT.get();if(f==null||f.body!=b||t!=f.flight.r.pair.foe||!f.damage||!impactLive(f)||f.last==null)return;
        var p=f.flight.r.pair;
        if(f.pushing)return;
        f.pushing=true;
        try{stock.run();}finally{f.pushing=false;f.trueImpulse=null;}
    }
    public static <T> Changeable<T> impulseValue(Entity t,Entity a,ManasSkillInstance projected,double force,double negate,double cap,
                                                  T value,Supplier<Changeable<T>> stock){
        var f=IMPACT.get();
        if(f==null||!f.pushing)return stock.get();
        if(f.trueImpulse!=null||t!=f.flight.r.pair.foe||a!=f.flight.r.pair.a||!impactLive(f)
          ||projected==null||projected.getSkill()!=f.flight.r.child.getSkill()||projected.getParentSkill()!=f.flight.r.child.getParentSkill()
          ||force!=2D||negate!=0D||cap!=2D/3D||!(value instanceof Vec3 v)||!vector(v)||v.lengthSqr()>6D)throw STOP;
        f.trueImpulse=v;return stock.get();
    }
    public static boolean push(Entity t,Vec3 v){
        var f=IMPACT.get();
        return f==null||!f.pushing||t==f.flight.r.pair.foe&&f.trueImpulse!=null&&v==f.trueImpulse&&impactLive(f);
    }
    /** Runs at the pinned exact child construction before the native UNLOCK callback. */
    public static void nativeChild(ManasSkillInstance actual,ManasSkill parent,Runnable stock){
        var l=LEARNING.get();
        boolean exact=l!=null&&l.nativeLearning&&l.attempted&&l.created==null&&parent==l.p.parent.getSkill()
          &&actual!=l.p.parent&&actual.getParentSkill()==null&&blade(l.p.a,actual)
          &&l.p.parent.getSubInstances().get(actual.getSkill())==null;
        stock.run();
        if(exact&&actual.getParentSkill()==parent)l.created=actual;
    }
    /** The native learned record persists, never the temporary slot borrowed for its callback. */
    public static <T> T custody(ManasSkillInstance parent,LivingEntity actor,Supplier<T> stock){
        var l=LEARNING.get();
        if(l==null||l.p.parent!=parent||l.p.a!=actor||!l.lease.temporary()||l.suspending)return stock.get();
        var a=TensuraStorages.getAbilityFrom(actor);
        if(a==null||a.getActivePreset()!=l.lease.preset())throw STOP;
        var slots=a.getAbilitySlots(l.lease.preset());int k=l.lease.index();var original=l.lease.original();
        if(k>=slots.size()||slots.get(k)!=l.carrier||!original.isEmpty())throw STOP;
        slots.set(k,original);l.suspending=true;
        try{return stock.get();}
        finally{l.suspending=false;if(k<slots.size()&&slots.get(k)==original&&original.isEmpty())slots.set(k,l.carrier);}
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var x=e.getEntity();
        PENDING.values().removeIf(r->r.pair.a==x||r.pair.foe==x);
        RECEIPTS.values().removeIf(r->r.pair.a==x||r.pair.foe==x);
        for(var c:List.copyOf(HOLDS.values()))if(c.r.pair.a==x||c.r.pair.foe==x)close(c,c.r.pair.a==x);
        if(x instanceof WindBladeProjectile p){DONORS.remove(p);FLYING.remove(p);}
    }
    static void tick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob m)||!(m.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var p=PENDING.get(m);if(p!=null&&p.received<w.getGameTime())PENDING.remove(m,p);
        var r=RECEIPTS.get(m);if(r!=null&&!follow(r))RECEIPTS.remove(m,r);
        var c=HOLDS.get(m);if(c==null)return;
        if(c.held==null||c.r.pair.book.getHeldSkills().stream().noneMatch(h->h==c.held))close(c,true);
        else if(!follow(c.r)||w.getGameTime()-c.start>CHANT+5L)close(c,false);
    }
    static void stopped(ServerStoppedEvent e){
        for(var c:List.copyOf(HOLDS.values()))if(c.r.pair.level.getServer()==e.getServer())close(c,true);
        PENDING.values().removeIf(r->r.pair.level.getServer()==e.getServer());
        RECEIPTS.values().removeIf(r->r.pair.level.getServer()==e.getServer());
        FLYING.values().removeIf(f->f.r.pair.level.getServer()==e.getServer());
        DONORS.values().removeIf(f->f.pair.level.getServer()==e.getServer());
    }
}
