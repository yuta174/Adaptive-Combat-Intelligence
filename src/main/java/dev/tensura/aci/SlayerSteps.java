package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

/** Owns only two exact stock SchoolSlayerArts movement releases. Neither move is synthesized. */
public enum SlayerSteps implements AciApi.Adapter {
    INPUT;
    private static final Set<String> IDS=Set.of("light_god_flash","dark_god_step");
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private record Plan(Vec3 begin, Vec3 end, Vec3 aim, float yaw, float pitch){}
    private static final class Frame {
        final Mob a,t; final ManasSkillInstance i; final Plan plan; final int key;
        final boolean light;
        SlayerArts.Striker striker;
        boolean dispatch,entered,paying,paid,attempted,hit,moving,moved;
        Frame(Mob a,Mob t,ManasSkillInstance i,Plan plan,int key){this.a=a;this.t=t;this.i=i;this.plan=plan;this.key=key;light=light(i);}
    }
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    public static Set<String> ids(){return IDS;}
    private static boolean light(ManasSkillInstance i){return "light_god_flash".equals(i.getSkillId().getPath());}
    static SlayerSteps adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return Settings.scopedSlayerSteps&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&id!=null&&"trnightmare".equals(id.getNamespace())&&IDS.contains(id.getPath())
            &&i.getModes()==1&&Profile.MATCH&&StockCastOwnership.pinnedPair()
            &&i.getSkill().getClass().getName().equals("com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic")?INPUT:null;
    }
    private static boolean exact(Mob a,ManasSkillInstance i){
        try{
            var spell=(ArcaneSlayerSpellMagic)i.getSkill();
            if(!i.getSkillId().equals(spell.spell().location())||spell.getMagiculeCost(a,i,0)!=1300
                ||spell.getDefaultCastTime()!=0||spell.getCastingTime(i,a)<0||spell.getCastingTime(i,a)>1
                ||SchoolSlayerArts.cooldown(spell.spell())!=5)return false;
            var all=NightmareSlayerArtsMagicConfig.get();
            if(light(i))return all.LightFlash.magiculeCost==1300&&all.LightFlash.cooldown==5&&all.LightFlash.distance==12
                &&all.LightFlash.radius==1.4&&all.LightFlash.damage==100;
            return all.DarkStep.magiculeCost==1300&&all.DarkStep.cooldown==5&&all.DarkStep.range==20&&all.DarkStep.damage==110;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean identity(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=level||level.getEntity(a.getUUID())!=a||level.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||a.isBaby()||t.isBaby()||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||!DragonDashes.floorPose(t)
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||NativeOrigins.changing(a)||DragonForceModes.carrying(a)
            ||DemonChannels.busy(a)||SlayerHolds.busy(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
            ||i.getMastery()<0||i.isMastered(a)||i.onCoolDown(0)||!i.canInteractSkill(a)||!exact(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean before(Mob a,LivingEntity t,ManasSkillInstance i){
        return identity(a,t,i)&&DragonDashes.floorPose(a)&&Math.abs(a.getY()-t.getY())<.001&&a.getY()==Math.rint(a.getY())
            &&a.distanceToSqr(t)>=25&&a.distanceToSqr(t)<=100;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var m=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return m!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(m.getMagicule())&&m.getMagicule()>=1300+.1*max&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return Settings.scopedSlayerSteps&&before(a,a.getTarget(),i)&&budget(a,i);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){return 10;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return before(a,t,i)&&budget(a,i);}

    private static void face(Mob a,Plan p){a.setYRot(p.yaw);a.setXRot(p.pitch);a.setYHeadRot(p.yaw);}
    private static boolean same(Vec3 a,Vec3 b){return DragonDashes.same(a,b);}
    private static Vec3 behind(Mob a,Mob foe){
        Vec3 dir=foe.getLookAngle().multiply(1,0,1);
        // No near-vertical native fallback or collision-shortened step in this lane.
        if(dir.lengthSqr()<1e-4)return null;
        return foe.position().subtract(dir.normalize().scale((foe.getBbWidth()+a.getBbWidth())*.5+.6));
    }
    private static boolean legal(Mob a,Mob foe,ManasSkillInstance i,Plan plan,boolean nativeChecks){
        if(!same(a.position(),plan.begin)||!same(a.getLookAngle(),plan.aim)
            ||!DragonDashes.safeLevelPath((ServerLevel)a.level(),a,plan.end))return false;
        if(!nativeChecks)return true;
        var spell=(ArcaneSlayerSpellMagic)i.getSkill();
        if(!SchoolSlayerArts.canStart(a,spell.spell()))return false;
        if(!light(i)){
            var end=behind(a,foe);
            return end!=null&&same(end,plan.end)&&DragonSlayerKit.lookTarget(a,20)==foe;
        }
        var l=(ServerLevel)a.level();
        var end=DragonSlayerKit.dashEnd(l,a,a.getLookAngle(),12);
        double mid=a.getBbHeight()*.5;
        return same(end,plan.end)&&DragonSlayerKit.along(l,a,plan.begin.add(0,mid,0),end.add(0,mid,0),1.4)
            .stream().anyMatch(entity->entity==foe);
    }
    private static Plan plan(Mob a,Mob foe,ManasSkillInstance i){
        Vec3 start=a.position(),f=foe.position().subtract(start).multiply(1,0,1).normalize();
        Vec3 lateral=new Vec3(-f.z,0,f.x);
        float oldY=a.getYRot(),oldX=a.getXRot();
        try{
            if(!light(i)){
                var end=behind(a,foe);if(end==null)return null;
                var fwd=foe.getEyePosition().subtract(a.getEyePosition());
                a.setYRot((float)Math.toDegrees(Mth.atan2(-fwd.x,fwd.z)));
                a.setXRot((float)Math.toDegrees(Mth.atan2(-fwd.y,fwd.horizontalDistance())));
                var p=new Plan(start,end,a.getLookAngle(),a.getYRot(),a.getXRot());
                return legal(a,foe,i,p,true)?p:null;
            }
            for(double s:new double[]{1.10,-1.10,1.23,-1.23}){
                var fwd=foe.position().subtract(start).multiply(1,0,1).add(lateral.scale(s));
                a.setYRot((float)Math.toDegrees(Mth.atan2(-fwd.x,fwd.z)));a.setXRot(0);
                var view=a.getLookAngle();var end=start.add(view.normalize().scale(12));
                var p=new Plan(start,end,view,a.getYRot(),0);
                if(legal(a,foe,i,p,true))return p;
            }
            return null;
        }finally{a.setYRot(oldY);a.setXRot(oldX);}
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!before(a,t,i)||!budget(a,i))return false;
        var p=plan(a,(Mob)t,i);if(p==null)return false;face(a,p);return true;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!before(a,t,i)||!budget(a,i))return false;
        var p=plan(a,(Mob)t,i);if(p==null)return false;
        var f=new Frame(a,(Mob)t,i,p,key);ACTIVE.set(f);
        try{face(a,p);stock.run();return f.paid&&(f.moved||f.hit);}
        catch(Declined veto){return false;}finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame f,boolean nativeChecks){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&before(f.a,f.t,f.i)
            &&legal(f.a,f.t,f.i,f.plan,nativeChecks);
    }
    public static boolean scoped(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||f.dispatch||f.entered||!armed(f,true))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||mode!=0)return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||!f.dispatch||f.i!=i||mode!=0||f.paying||f.paid||!armed(f,true)||!budget(f.a,f.i))return true;
        f.paying=true;try{boolean failed=stock.getAsBoolean();f.paid=!failed;return failed;}finally{f.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(!f.paid||!f.dispatch||!f.entered||f.striker!=null||f.i!=k.instance()||f.i.getSkill()!=k.magic()
            ||k.mode()!=0||!f.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<.25||k.scale()>4
            ||!armed(f,true))return false;
        f.striker=k;
        try{return stock.getAsBoolean()&&(f.hit||f.moved);}
        catch(Declined veto){return f.hit||f.moved;}
        finally{f.striker=null;}
    }
    public static Vec3 endpoint(SlayerArts.Striker k,Vec3 end){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return end;
        if(!f.light||f.striker!=k||!same(end,f.plan.end)||!armed(f,false))throw new Declined();
        return end;
    }
    public static List<LivingEntity> recipients(SlayerArts.Striker k,List<LivingEntity> stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock;
        if(!f.light||f.striker!=k||!armed(f,false)||stock.stream().noneMatch(e->e==f.t))throw new Declined();
        return List.of(f.t);
    }
    public static LivingEntity ray(SlayerArts.Striker k,LivingEntity stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock;
        if(f.light||f.striker!=k||stock!=f.t||!armed(f,false))throw new Declined();
        return stock;
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(f.striker!=k||f.t!=t||f.attempted||(f.light?!armed(f,false):!f.moved||!same(f.a.position(),f.plan.end)
            ||!identity(f.a,f.t,f.i)||!f.a.hasLineOfSight(t)))throw new Declined();
        f.attempted=true;f.hit=stock.getAsBoolean();return f.hit;
    }
    public static void move(LivingEntity a,double x,double y,double z,boolean light,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.a!=a){stock.run();return;}
        var end=new Vec3(x,y,z);var required=light?f.plan.end:behind(f.a,f.t);
        if(f.striker==null||f.light!=light||f.moved||f.moving||required==null||!same(required,end)||!same(end,f.plan.end)
            ||(light&&!f.attempted)||!armed(f,false))throw new Declined();
        f.moving=true;
        try{stock.run();f.moved=same(a.position(),end);if(!f.moved)throw new Declined();}
        finally{f.moving=false;}
    }
}
