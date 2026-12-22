package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.StrikeArt;
import dev.tensura.aci.mixin.ScopedSlayerStrikeQueue;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;

/** Exact paid delayed native StrikeArt, original strike plus native school aftermath; no roster synthesis. */
public enum ScopedSlayerStrikeMarks implements AciApi.Adapter {
    INPUT;
    enum Row{
        NUCLEAR("nuclear_god_chain_reaction",ArcaneSpell.NUCLEAR_GOD_CHAIN_REACTION,16,20000D,14,32D,20,300F,2.5,5F),
        STAR("star_devil_constellation",ArcaneSpell.STAR_DEVIL_CONSTELLATION,18,22000D,16,32D,24,230F,2,4F),
        FIRE("fire_god_brand",ArcaneSpell.FIRE_GOD_BRAND,14,16000D,16,28D,10,160F,2D,10F);
        final String id;final ArcaneSpell spell;final int cast,cd,delay;final double fee,range,radius;final float raw,seconds;
        Row(String id,ArcaneSpell spell,int cast,double fee,int cd,double range,int delay,float raw,double radius,float seconds){
            this.id=id;this.spell=spell;this.cast=cast;this.fee=fee;this.cd=cd;this.range=range;this.delay=delay;this.raw=raw;this.radius=radius;this.seconds=seconds;
        }
        boolean values(StrikeArt c){return c!=null&&c.getClass()==StrikeArt.class&&c.castTicks==cast&&c.magiculeCost==fee&&c.cooldown==cd
            &&c.range==range&&c.delayTicks==delay&&c.damage==raw&&c.radius==radius&&c.effectSeconds==seconds;}
    }
    public interface Mark{
        ServerLevel aci$world();SlayerArts.Striker aci$striker();StrikeArt aci$shape();LivingEntity aci$victim();long aci$due();
        boolean aci$owned();void aci$owned(boolean b);
    }
    private static final class Frame{
        final Mob a,t;final ManasSkillInstance i;final int key;final Row r;final ServerLevel w;
        boolean dispatch,entered,attempted,paid,queued,selected;SlayerArts.Striker striker;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key,Row r){this.a=a;this.t=t;this.i=i;this.key=key;this.r=r;w=(ServerLevel)a.level();}
    }
    private static final ThreadLocal<Frame> RELEASE=new ThreadLocal<>();
    private static final ThreadLocal<Mark> TICK=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}

    static Row row(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof ArcaneSlayerSpellMagic m)||m.getClass()!=ArcaneSlayerSpellMagic.class)return null;
        for(var v:Row.values())if(i.getSkillId().getPath().equals(v.id)&&i.getSkillId().equals(m.spell().location())&&m.spell()==v.spell)return v;
        return null;
    }
    static ScopedSlayerStrikeMarks adapter(ManasSkillInstance i){
        var r=row(i);
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters
            &&r!=null&&ScopedSlayerHazards.configured(r.spell)?INPUT:null;
    }
    static boolean visualOnly(ManasSkillInstance i){
        return row(i)==Row.FIRE&&adapter(i)!=null&&SlayerForms.chargeBit(Row.FIRE.spell)==0L;
    }
    private static Row shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;var r=row(i);var m=(ArcaneSlayerSpellMagic)i.getSkill();
        if(!(SlayerForms.art(r.spell) instanceof StrikeArt c)||!r.values(c)||m.getCastingTime(i,a)!=r.cast
            ||m.getMagiculeCost(a,i,0)!=r.fee||m.getAuraCost(a,i,0)!=0D||!SchoolSlayerArts.canStart(a,r.spell)||SchoolSlayerArts.cooldown(r.spell)!=r.cd)return null;
        var s=SlayerArts.cfg().StarTuning;
        return r!=Row.STAR||s!=null&&s.constellationStars==7&&s.constellationLinkRange==10D&&s.constellationLinkBonus==.12&&s.constellationStagger==2?r:null;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean room(Mob a,Mob t,Row r){
        if(!(a.level() instanceof ServerLevel w))return false;
        double span=r==Row.STAR?10D:r==Row.FIRE?4D:r.radius;
        var b=t.getBoundingBox().inflate(span);
        return loaded(w,b)&&w.getEntitiesOfClass(LivingEntity.class,b,e->e!=t&&DragonSlayerKit.enemy(a,e)).isEmpty();
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Row r){
        if(r==null||a.getClass()!=GoblinEntity.class||!(t instanceof Mob m)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||m.getTarget()!=a||m.isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||!DragonDashes.floorPose(a)
            ||a.isBaby()||m.isBaby()||m.isPassenger()||m.isVehicle()||!a.hasLineOfSight(t)||a.distanceToSqr(t)<16||a.distanceToSqr(t)>28*28
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(m)||NativeOrigins.changing(a)||NativeOrigins.changing(m)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(m)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(m)||!room(a,m,r)||!loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(6))
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=r)return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean funds(Mob a,ManasSkillInstance i,Row r){
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&ep.getMagicule()>=r.fee+max*.10;
    }
    private static boolean ray(Frame f){
        return loaded(f.w,new AABB(f.a.getEyePosition(),f.a.getEyePosition().add(f.a.getLookAngle().scale(f.r.range))).inflate(2))
            &&DragonSlayerKit.lookTarget(f.a,f.r.range)==f.t;
    }
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=shape(a,i);return live(a,t,i,r)&&funds(a,i,r)&&ScopedSlayerHazards.pre(a,t,r.spell)
            &&(r!=Row.FIRE||ScopedSlayerFireBrand.pre(a,t));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return chargeAuthority(a,a.getTarget(),i)&&ScopedGoldDevilCharge.ready(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(new Frame(a,(Mob)t,i,-1,shape(a,i)));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){var r=shape(a,i);return r==null?-1:r.cast;}
    public double range(Mob a,ManasSkillInstance i){return 28;}
    public double priority(){return 64;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(RELEASE.get()!=null||!aim(a,t,i))return false;
        var x=new Frame(a,(Mob)t,i,key,shape(a,i));RELEASE.set(x);
        try{return ScopedGoldDevilCharge.release(a,t,i,key,stock)&&x.paid&&x.queued;}
        catch(Declined no){return false;}finally{RELEASE.remove();}
    }
    private static boolean armed(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&live(f.a,f.t,f.i,f.r)&&ray(f)
            &&(f.r!=Row.FIRE||ScopedSlayerFireBrand.pre(f.a,f.t))
            &&(ScopedSlayerHazards.pre(f.a,f.t,f.r.spell)||f.striker!=null&&ScopedSlayerHazards.owns(f.striker,f.a,f.t));
    }
    private static Frame forActor(LivingEntity a){var f=RELEASE.get();return f!=null&&f.a==a?f:null;}
    public static boolean scoped(LivingEntity a){return forActor(a)!=null;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=forActor(a);if(f==null||f.i!=i||mode!=0||f.key!=key||f.dispatch||f.entered||!armed(f)||!funds(f.a,f.i,f.r))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=forActor(a);if(f==null){stock.run();return;}
        if(!f.dispatch||f.i!=i||mode!=0||f.entered)throw new Declined();f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=forActor(a);if(f==null)return stock.getAsBoolean();
        if(f.i!=i||!f.dispatch||!f.entered||mode!=0||f.attempted||!armed(f)||!funds(f.a,f.i,f.r)
            ||!ScopedGoldDevilCharge.released(a))return true;
        f.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-f.r.fee)<=1e-5&&ep.getAura()==ap;
        return !f.paid;
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var f=forActor(k.caster());if(f==null)return stock.getAsBoolean();
        if(!f.dispatch||!f.entered||!f.paid||f.striker!=null||f.i!=k.instance()||f.i.getSkill()!=k.magic()||k.spell()!=f.r.spell
            ||k.mode()!=0||!Float.isFinite(k.scale())||k.scale()<.25F||k.scale()>4F||!armed(f))return false;
        f.striker=k;try{return ScopedSlayerHazards.cast(k,f.a,f.t,f.r.delay,()->stock.getAsBoolean()&&f.queued);}
        finally{f.striker=null;}
    }
    public static LivingEntity selection(LivingEntity a,double range,SlayerArts.Striker k,LivingEntity selected){
        var f=forActor(a);if(f==null)return selected;
        if(!f.paid||f.striker!=k||f.selected||range!=f.r.range||f.t!=selected||!armed(f))throw new Declined();
        f.selected=true;return selected;
    }
    public static boolean add(List<?> q,Object candidate,SlayerArts.Striker striker,BooleanSupplier stock){
        var f=forActor(striker.caster());if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.selected||f.queued||striker!=f.striker||q!=ScopedSlayerStrikeQueue.aci$marks()
            ||!(candidate instanceof Mark m)||m.aci$owned()||m.aci$world()!=f.w||m.aci$striker()!=striker||m.aci$victim()!=f.t
            ||!f.r.values(m.aci$shape())||m.aci$due()!=f.w.getGameTime()+f.r.delay||!armed(f))throw new Declined();
        if(f.r==Row.FIRE&&!ScopedSlayerFireBrand.register(striker,f.a,f.t))throw new Declined();
        m.aci$owned(true);f.queued=stock.getAsBoolean();if(!f.queued)throw new Declined();return true;
    }
    public static <T extends LivingEntity> List<T> links(SlayerArts.Striker striker,List<T> stock){
        var f=forActor(striker.caster());
        if(f!=null&&(f.striker!=striker||!f.selected||!stock.isEmpty()||!armed(f)))throw new Declined();
        return stock;
    }
    public static void tick(MinecraftServer s,Runnable stock){
        if(TICK.get()!=null)return;
        ScopedSlayerStrikeQueue.aci$marks().removeIf(x->x instanceof Mark t&&t.aci$owned()&&t.aci$world().getServer()==s&&!effectLive(t));
        try{stock.run();}finally{TICK.remove();}
    }
    public static Object next(Object item){
        if(item instanceof Mark m&&m.aci$owned())TICK.set(m);else TICK.remove();return item;
    }
    private static boolean effectLive(Mark x){
        return x.aci$striker().caster() instanceof Mob a&&ScopedSlayerHazards.owns(x.aci$striker(),a,x.aci$victim());
    }
    public static boolean impact(SlayerArts.Striker k,LivingEntity t){
        var record=TICK.get();return record==null||record.aci$striker()==k&&record.aci$victim()==t&&effectLive(record)
            &&(!ScopedSlayerFireBrand.brand(k.spell())||ScopedSlayerFireBrand.due(k,t));
    }
    public static boolean splash(){return TICK.get()==null;}
}

