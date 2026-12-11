package dev.tensura.aci;

import dev.tensura.aci.mixin.HeavySlashConfigAccessor;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.battlewill.melee.HeavySlashArt;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.SwordItem;
import net.neoforged.fml.ModList;

/** Conservative native scope: one unmastered, aimed melee Battlewill. No native area fallback. */
public final class HeavySlashPress {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:heavy_slash");
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private static final class Stack {
        static final boolean VALID=verified();
        private static boolean verified(){
            if(!ScopedFields.baseVersion()||ModList.get().isLoaded("trnightmare")
                ||ModList.get().isLoaded("nightmareutils")||ModList.get().isLoaded("foxablazeultimate"))return false;
            try{return NightmareDiscovery.hasDigest("tensura",
                 "e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
    }
    private record Tuning(double range,double aura,double multiplier){}
    private static final class Scope {
        final Mob actor; final LivingEntity target; final ManasSkillInstance skill; final int key;
        final ServerLevel world; final Tuning tuning;
        boolean storage,dispatch,entered,debitTried,debited,hitTried,hit,masteryTried;
        Scope(Mob a,LivingEntity t,ManasSkillInstance s,int k,ServerLevel w,Tuning cfg){
            actor=a;target=t;skill=s;key=k;world=w;tuning=cfg;
        }
    }
    private static final StandardCast.Profile PROFILE=new StandardCast.Profile(AciApi.Role.DAMAGE,0,60,false,false,
        (a,s)->{var t=tuning();return t==null?0:t.range;},(a,s,r)->ray(a,r),HeavySlashPress::eligible,t->null,true);
    static AciApi.Adapter adapter(ManasSkillInstance i){return exact(i)&&Stack.VALID?PROFILE:null;}
    static boolean tracked(AciApi.Adapter a){return a==PROFILE;}
    private static boolean exact(ManasSkillInstance s){
        return ID.equals(s.getSkillId())&&s.getSkill().getClass()==HeavySlashArt.class&&s.getModes()==1;
    }
    private static Tuning tuning(){
        var c=HeavySlashConfigAccessor.aci$config();
        if(c==null||!Double.isFinite(c.maxDistance)||c.maxDistance<=0||c.maxDistance>6
            ||!Double.isFinite(c.auraCost)||c.auraCost<=0||c.auraCost>1000
            ||!Double.isFinite(c.meleeDamageMultiplier)||c.meleeDamageMultiplier<=0||c.meleeDamageMultiplier>12)return null;
        return new Tuning(c.maxDistance,c.auraCost,c.meleeDamageMultiplier);
    }
    private static LivingEntity ray(LivingEntity a,double range){
        return ObjectSelectionHelper.getTargetingEntity(a,range,false);
    }
    private static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance s){
        if(!Settings.heavySlash||!Stack.VALID||!exact(s)||s.isMastered(a)||a.getClass()!=Zombie.class
            ||a.getType()!=EntityType.ZOMBIE||Combat.owner(a)!=null||!(t instanceof Mob)||t==a||a.isPassenger()
            ||a.isShiftKeyDown()||!(a.getMainHandItem().getItem() instanceof SwordItem)||!a.hasLineOfSight(t))return false;
        double attack=a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        var cfg=tuning();
        return cfg!=null&&Double.isFinite(attack)&&attack>0&&a.distanceTo(t)<=cfg.range
            &&a.isWithinMeleeAttackRange(t)&&((HeavySlashArt)s.getSkill()).getMagiculeCost(a,s,0)==0;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance s,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!eligible(a,t,s)||!Combat.authorizesHeavySlash(a,t,s,key))return false;
        var cfg=tuning();
        if(cfg==null||ray(a,cfg.range)!=t)return false;
        var c=new Scope(a,t,s,key,w,cfg);
        ACTIVE.set(c);
        try{original.getAsBoolean();return c.hit;}
        finally{ACTIVE.remove();}
    }
    private static Scope find(LivingEntity a){var c=ACTIVE.get();return c!=null&&c.actor==a?c:null;}
    public static boolean scoped(LivingEntity a){return find(a)!=null;}
    private static boolean same(Scope c,ManasSkillInstance s,int key,int mode){
        return c.skill==s&&c.key==key&&mode==0;
    }
    private static boolean live(Scope c){
        return c.actor.level()==c.world&&c.target.level()==c.world&&c.world.getServer().isSameThread()
            &&c.world.getEntity(c.actor.getUUID())==c.actor&&c.world.getEntity(c.target.getUUID())==c.target
            &&c.tuning.equals(tuning())&&eligible(c.actor,c.target,c.skill)
            &&Combat.authorizesHeavySlash(c.actor,c.target,c.skill,c.key)&&ray(c.actor,c.tuning.range)==c.target;
    }
    public static boolean storageCall(LivingEntity a,ManasSkillInstance s,int k,int m,BooleanSupplier original){
        var c=find(a);if(c==null)return original.getAsBoolean();
        if(c.storage||!same(c,s,k,m))return false;
        c.storage=true;
        try{return original.getAsBoolean();}finally{c.storage=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance s,int k,int m,Runnable original){
        var c=find(a);if(c==null){original.run();return;}
        if(!c.storage||c.dispatch||!same(c,s,k,m)||!live(c))return;
        c.dispatch=true;
        try{original.run();}finally{c.dispatch=false;}
    }
    public static boolean claim(LivingEntity a,ManasSkillInstance s,int k,int m){
        var c=find(a);if(c==null)return true;
        if(!c.dispatch||c.entered||!same(c,s,k,m)||!live(c))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance s,int k,int m,BooleanSupplier original){
        var c=find(a);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.debitTried||!same(c,s,k,m)||!live(c))return true;
        c.debitTried=true;
        c.debited=!original.getAsBoolean();
        return !c.debited;
    }
    public static LivingEntity target(LivingEntity a,Supplier<LivingEntity> original){
        var c=find(a);if(c==null)return original.get();
        if(!c.entered||!c.debited||!live(c))return null;
        return original.get()==c.target&&live(c)?c.target:null;
    }
    public static boolean hit(LivingEntity a,LivingEntity victim,float damage,BooleanSupplier original){
        var c=find(a);if(c==null)return original.getAsBoolean();
        if(!c.entered||!c.debited||c.hitTried||victim!=c.target||!Float.isFinite(damage)||damage<=0||!live(c))return false;
        c.hitTried=true;
        return c.hit=original.getAsBoolean();
    }
    public static boolean mastery(LivingEntity a,ManasSkillInstance s){
        var c=find(a);if(c==null)return true;
        if(!c.hit||c.skill!=s||c.masteryTried)return false;
        c.masteryTried=true;
        return true;
    }
}
