package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedNativeSummons;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import java.util.function.BooleanSupplier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

public final class ScopedNativePegasusContactFrame {
    public static final ThreadLocal<Impact> IMPACT=new ThreadLocal<>();
    public static final ThreadLocal<Impulse> IMPULSE=new ThreadLocal<>();
    private ScopedNativePegasusContactFrame(){}

    public static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }

    public static final class Impact {
        public final Entity body;
        public final LivingEntity target;
        public final DamageSource raw;
        public final Declined declined=new Declined();
        public DamageContainer container;
        public boolean entered;
        boolean nonlethal;
        float exactFinalHealth=Float.NaN;
        final BooleanSupplier actorless;
        final Entity nativeDirect;
        Impact(Entity body,LivingEntity target,DamageSource raw,BooleanSupplier actorless){
            this(body,body,target,raw,actorless);
        }
        Impact(Entity body,Entity nativeDirect,LivingEntity target,DamageSource raw,BooleanSupplier actorless){
            this.body=body;this.nativeDirect=nativeDirect;this.target=target;this.raw=raw;this.actorless=actorless;
        }
        public boolean external(){return actorless!=null;}
        public boolean exact(LivingEntity recipient,DamageSource source){return target==recipient&&raw==source;}
        public boolean live(){
            return external()?raw.getEntity()==body&&raw.getDirectEntity()==nativeDirect&&actorless.getAsBoolean()
                :ScopedNativeSummons.liveContact(body,target)&&dev.tensura.aci.ScopedNativeBasilisk.projectileDamageStill(body,target,raw)
                &&dev.tensura.aci.ScopedNativeHound.projectileDamageStill(body,target,raw);
        }
        public void still(){if(!live())throw declined;}
        public void resultingAmount(float raw){still();if(nonlethal&&(!Float.isFinite(raw)||raw<0F||raw>=target.getHealth()))throw declined;}
        public void healthWrite(float value){
            still();if(nonlethal&&(!Float.isFinite(value)||value<=0F)||Float.isFinite(exactFinalHealth)&&value!=exactFinalHealth)throw declined;
        }
    }

    public static final class Impulse {
        public final Entity body;
        public final LivingEntity target;
        public boolean entered;
        final Impact cause;
        Impulse(Entity body,LivingEntity target,Impact cause){this.body=body;this.target=target;this.cause=cause;}
        public boolean live(){return cause!=null?cause.external()&&cause.live()
            :ScopedNativeSummons.allowKnock(body,target)&&ScopedNativeSummons.liveContact(body,target);}
    }

    public static boolean hit(Entity body,LivingEntity target,DamageSource source,float raw,BooleanSupplier stock){
        return ScopedNativeSummons.allowMelee(body,target,source,raw)&&damage(body,target,source,raw,stock);
    }

    public static boolean damage(Entity body,LivingEntity target,DamageSource source,float raw,BooleanSupplier stock){
        if(source==null||source.getEntity()!=body||source.getDirectEntity()!=body||!Float.isFinite(raw)||raw<=0F||raw>128F
            ||!ScopedNativeSummons.liveContact(body,target))return false;
        var prior=IMPACT.get();
        if(prior!=null&&prior.body==body)return false;
        var impact=new Impact(body,target,source,null);
        IMPACT.set(impact);
        float before=target.getHealth();
        try{
            boolean accepted=stock.getAsBoolean();
            if(accepted&&impact.container!=null)ScopedNativeSummons.observeNativeContact(body,target,before);
            return accepted;
        }finally{
            if(prior==null)IMPACT.remove();else IMPACT.set(prior);
        }
    }

    public static boolean actorless(LivingEntity target,DamageSource source,float amount,BooleanSupplier authority,BooleanSupplier stock){
        return actorless(target,source,amount,false,authority,stock);
    }
    public static boolean actorlessNonlethal(LivingEntity target,DamageSource source,float amount,BooleanSupplier authority,BooleanSupplier stock){
        return actorless(target,source,amount,true,authority,stock);
    }
    private static boolean actorless(LivingEntity target,DamageSource source,float amount,boolean nonlethal,BooleanSupplier authority,BooleanSupplier stock){
        if(source==null||source.getEntity()!=null||source.getDirectEntity()!=null
            ||!Float.isFinite(amount)||amount<=0F||amount>2F||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.exact(target,source))return false;
        var impact=new Impact(null,target,source,authority);
        impact.nonlethal=nonlethal;
        IMPACT.set(impact);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    /** Exact native, nonlethal actorless BLOOD_DRAIN payment; not a generic health edit. */
    public static boolean bloodDebit(LivingEntity target,DamageSource source,float amount,BooleanSupplier authority,BooleanSupplier stock){
        if(source==null||!source.is(TensuraDamageTypes.BLOOD_DRAIN)||!source.is(DamageTypeTags.BYPASSES_ARMOR)
            ||!source.is(DamageTypeTags.BYPASSES_EFFECTS)||source.getEntity()!=null||source.getDirectEntity()!=null
            ||amount!=4F&&amount!=8F||target.getHealth()<=amount||target.getAbsorptionAmount()!=0||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==target)return false;
        float hp=target.getHealth();
        var impact=new Impact(null,target,source,()->authority.getAsBoolean()&&target.getHealth()==hp);
        impact.exactFinalHealth=hp-amount;
        IMPACT.set(impact);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    /** Same receiver/container closure for an explicitly identified genuine original native source. */
    public static boolean external(LivingEntity target,DamageSource source,Entity actor,float amount,
                                   BooleanSupplier authority,BooleanSupplier stock){
        return external(target,source,actor,amount,false,authority,stock);
    }
    public static boolean externalNonlethal(LivingEntity target,DamageSource source,Entity actor,float amount,
                                            BooleanSupplier authority,BooleanSupplier stock){
        return external(target,source,actor,amount,true,authority,stock);
    }
    private static boolean external(LivingEntity target,DamageSource source,Entity actor,float amount,boolean nonlethal,
                                    BooleanSupplier authority,BooleanSupplier stock){
        if(actor==null||source==null||source.getEntity()!=actor||source.getDirectEntity()!=actor
            ||!Float.isFinite(amount)||amount<=0F||amount>1024F||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.exact(target,source))return false;
        var impact=new Impact(actor,target,source,authority);impact.nonlethal=nonlethal;
        IMPACT.set(impact);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    /** Only the actual marked Chain field may enter with distinct authentic direct/causing owners. */
    /** Exact provider native ordinary Tusk nail; distinct original owner and direct body, no synthetic skill tag. */
    public static boolean tuskNail(LivingEntity t,DamageSource d,Entity owner,Entity nail,float amount,
                                   BooleanSupplier authority,BooleanSupplier stock){
        if(d==null||owner==null||nail==null||d.getEntity()!=owner||d.getDirectEntity()!=nail||amount!=10F
            ||!d.is(net.minecraft.world.damagesource.DamageTypes.THROWN)||!dev.tensura.aci.ScopedTuskNails.marked(nail)
            ||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==t)return false;
        var scope=new Impact(owner,nail,t,d,authority);scope.nonlethal=true;IMPACT.set(scope);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    /** Exact real Sky Dash return: original ordinary arrow and original Skeleton itself, not a generic indirect damage entry. */
    public static boolean externalSkyArrow(LivingEntity target,DamageSource source,Entity shooter,Entity arrow,float amount,
                                          BooleanSupplier authority,BooleanSupplier stock){
        if(shooter!=target||arrow==null||source==null||source.getEntity()!=shooter||source.getDirectEntity()!=arrow
            ||!source.is(net.minecraft.world.damagesource.DamageTypes.ARROW)||!Float.isFinite(amount)||amount<=0F||amount>8F
            ||!dev.tensura.aci.ScopedSkyDash.marked(arrow)||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==target)return false;
        var impact=new Impact(shooter,arrow,target,source,authority);
        impact.nonlethal=true;IMPACT.set(impact);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    public static boolean externalChain(LivingEntity target,DamageSource source,Entity caster,Entity field,float amount,
                                        BooleanSupplier authority,BooleanSupplier stock){
        if(caster==null||field==null||source==null||source.getEntity()!=caster||source.getDirectEntity()!=field||amount!=200F
            ||!dev.tensura.aci.ScopedChainExplosion.marked(field)||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==target)return false;
        var impact=new Impact(caster,field,target,source,authority);
        IMPACT.set(impact);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    /** Whole native water-elemental PoisonBall, never an authored replacement source. */
    public static boolean frogBall(LivingEntity t,DamageSource d,Entity actor,Entity missile,float amount,
                                  BooleanSupplier authority,BooleanSupplier stock){
        if(actor==null||missile==null||d==null||d.getEntity()!=actor||d.getDirectEntity()!=missile||amount!=15F
            ||!dev.tensura.aci.ScopedNativeAquaFrog.shot(missile)||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==t)return false;
        var impact=new Impact(actor,missile,t,d,authority);
        IMPACT.set(impact);try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    /** Preserve stock no-entity damage source after the actual original summon UUID disappears. */
    public static boolean frogResidue(LivingEntity t,DamageSource d,float amount,BooleanSupplier authority,BooleanSupplier stock){
        if(d==null||!d.is(TensuraDamageTypes.FATAL_POISON)||d.getEntity()!=null||d.getDirectEntity()!=null
            ||amount!=4F&&amount!=6F||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==t)return false;
        var impact=new Impact(null,t,d,authority);IMPACT.set(impact);
        try{return stock.getAsBoolean();}finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }

    public static boolean prideComponent(LivingEntity t,DamageSource d,Entity actor,Entity shot,float amount,
                                         BooleanSupplier authority,BooleanSupplier stock){
        if(d==null||actor==null||shot==null||d.getEntity()!=actor||d.getDirectEntity()!=shot||amount!=10F&&amount!=30F
            ||!dev.tensura.aci.ScopedPrideCopy.marked(shot)||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==t)return false;
        var f=new Impact(actor,shot,t,d,authority);f.nonlethal=true;
        IMPACT.set(f);
        try{return stock.getAsBoolean();}
        finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }
    public static boolean zombieBreath(LivingEntity t,DamageSource d,Entity actor,Entity shot,float amount,
                                      BooleanSupplier authority,BooleanSupplier stock){
        if(d==null||actor==null||shot==null||d.getEntity()!=actor||d.getDirectEntity()!=shot||amount!=50F&&amount!=150F
            ||!dev.tensura.aci.ScopedZombieBreath.marked(shot)||!authority.getAsBoolean())return false;
        var prior=IMPACT.get();if(prior!=null&&prior.target==t)return false;
        var impact=new Impact(actor,shot,t,d,authority);impact.nonlethal=true;
        IMPACT.set(impact);try{return stock.getAsBoolean();}finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }
    public static void externalImpulse(Entity actor,LivingEntity target,DamageSource source,BooleanSupplier authority,Runnable stock){
        if(actor!=null&&source!=null&&source.getEntity()==actor&&source.getDirectEntity()==actor&&authority.getAsBoolean())
            knockExternal(new Impact(actor,target,source,authority),stock);
    }
    public static void knockExternal(Impact cause,Runnable stock){
        if(cause!=null&&cause.external())knock(new Impulse(cause.body,cause.target,cause),stock);
    }

    public static void knock(Entity body,LivingEntity target,Runnable stock){
        knock(new Impulse(body,target,null),stock);
    }
    private static void knock(Impulse f,Runnable stock){
        if(!f.live())return;
        var prior=IMPULSE.get();
        IMPULSE.set(f);
        try{stock.run();}
        finally{
            if(prior==null)IMPULSE.remove();else IMPULSE.set(prior);
        }
    }
}
