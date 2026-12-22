package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import io.github.manasmods.tensura.storage.effect.IEffect;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native FROST and visual-carrier ownership, without claiming the shared persisted IEffect angles. */
public final class ScopedNativeFrost {
    private static final ResourceLocation MOD=ResourceLocation.parse("tensura:frost");
    private static final List<Holder<Attribute>> MOTORS=List.of(ManasCoreAttributes.SWIM_SPEED_MULTIPLIER,
        Attributes.MOVEMENT_SPEED,Attributes.JUMP_STRENGTH,Attributes.ENTITY_INTERACTION_RANGE,Attributes.BLOCK_INTERACTION_RANGE);
    private record Template(Holder<Attribute> attr,ResourceLocation id,double amount,AttributeModifier.Operation op,boolean additional){}
    private record MotorKey(AttributeInstance attr,ResourceLocation id){}
    private static final AttributeModifier.Operation TOTAL=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
    private static final AttributeModifier.Operation PLUS=AttributeModifier.Operation.ADD_VALUE;
    private static final ResourceLocation COATING=ResourceLocation.parse("trnightmare:freezing_flame_coating");
    private static final List<Template> FROST_MOTORS=MOTORS.stream().map(a->new Template(a,MOD,-1D,TOTAL,false)).toList();
    private static final ResourceLocation PETRIFICATION=ResourceLocation.parse("tensura:petrification");
    private static final List<Template> PETRIFICATION_MOTORS=List.of(Attributes.JUMP_STRENGTH,Attributes.MOVEMENT_SPEED,
        ManasCoreAttributes.SWIM_SPEED_MULTIPLIER,ManasCoreAttributes.LAVA_SPEED_MULTIPLIER,ManasCoreAttributes.GLIDE_SPEED_MULTIPLIER)
        .stream().map(a->new Template(a,PETRIFICATION,-.75D,TOTAL,false)).toList();
    private static boolean truth(Object owner,MobEffectInstance e){
        return ScopedTruthDuel.penaltyOwner(owner)&&e!=null&&e.is(TensuraMobEffects.getReference(TensuraMobEffects.PETRIFICATION))
            &&e.getAmplifier()==2;
    }
    private static final List<Template> WHITE_MOTORS=List.of(
        template(Attributes.MOVEMENT_SPEED,"white_movement_speed",-.2D,TOTAL),
        template(Attributes.ATTACK_SPEED,"white_attack_speed",-.15D,TOTAL),
        template(Attributes.ARMOR,"white_armor",-.1D,TOTAL),
        template(Attributes.ATTACK_SPEED,"white_mining_attack_speed",-.2D,PLUS),
        new Template(Attributes.ATTACK_DAMAGE,COATING,50D,PLUS,true));
    private static final List<Template> MOOD_MOTORS=List.of(
        new Template(Attributes.LUCK,ScopedMoodBooster.LUCK,1D,PLUS,false),
        new Template(ManasCoreAttributes.CRITICAL_DAMAGE_MULTIPLIER,ScopedMoodBooster.POWER,.1D,TOTAL,false));
    private static final List<Template> PHOTON_MOTORS=List.of(new Template(
        io.github.manasmods.tensura.registry.attribute.TensuraAttributes.PHYSICAL_RESIST_DEGRADATION,ScopedPhotonBlade.MOD,1D,PLUS,false));
    private static final List<Template> BURN_MOTORS=List.of(template(Attributes.MOVEMENT_SPEED,"freezing_burn/movement_speed",-.5D,TOTAL));
    private static final List<Template> SHIVER_MOTORS=List.of(template(Attributes.MOVEMENT_SPEED,"speed",-1D,TOTAL),
        template(Attributes.JUMP_STRENGTH,"jump",-1D,TOTAL),template(Attributes.FLYING_SPEED,"flying",-1D,TOTAL));

    private static Template template(Holder<Attribute> attr,String id,double amount,AttributeModifier.Operation op){
        return new Template(attr,ResourceLocation.fromNamespaceAndPath("trnightmare",id),amount,op,false);
    }
    private static List<Template> templates(Object token,MobEffectInstance e){
        if(truth(token,e))return PETRIFICATION_MOTORS;
        if(ScopedHatefulShiver.ownIce(token,e))return SHIVER_MOTORS;
        if(isFrost(e))return FROST_MOTORS;
        if(ScopedMoodBooster.ownCarrier(token,e))return MOOD_MOTORS;
        if(ScopedPhotonBlade.carrierType(e))return PHOTON_MOTORS;
        if(ScopedWhiteFlame.isWhite(e))return WHITE_MOTORS;
        return ScopedWhiteFlame.isBurn(e)?BURN_MOTORS:List.of();
    }
    private static final Set<String> LOCK_CONFLICT=Set.of("tensura:webbed","tensura:lust_embracement","trnightmare:asmodeusd");
    private static final class PrivateStore extends EffectStorage {PrivateStore(LivingEntity t){super(t);}}
    private static final Map<MobEffectInstance,Lease> LIVE=new IdentityHashMap<>();
    private static final ThreadLocal<Write> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Lease> START=new ThreadLocal<>(),TICK=new ThreadLocal<>(),ATTR=new ThreadLocal<>();
    private static final ThreadLocal<Lease> REMOVE=new ThreadLocal<>(), WEBBED=new ThreadLocal<>();
    private static final class Lease {
        final LivingEntity target,origin,foe;final ServerLevel world;final MobEffectInstance instance;final BooleanSupplier permitted; final Object token;
        final PrivateStore rotation;final List<Template> templates;final Map<MotorKey,AttributeModifier> motors=new HashMap<>();
        final int maxDuration;long until;boolean started,captured,revoked,broken;
        Lease(Object claim,LivingEntity owner,LivingEntity originalFoe,LivingEntity t,MobEffectInstance e,BooleanSupplier permit,int max){
            token=claim;origin=owner;foe=originalFoe;target=t;world=(ServerLevel)t.level();instance=e;permitted=permit;maxDuration=max;
            rotation=isFrost(e)?new PrivateStore(t):null;templates=templates(claim,e);until=world.getGameTime()+e.getDuration()+1L;
        }
        boolean owns(){return target.getEffect(instance.getEffect())==instance&&LIVE.get(instance)==this;}
        boolean attached(){return target.level()==world&&world.getEntity(target.getUUID())==target&&target.isAlive()&&!target.isRemoved();}
        boolean valid(){
            return !revoked&&!broken&&world.getServer().isSameThread()&&attached()
                &&world.getGameTime()<until&&permitted.getAsBoolean()&&(rotation==null||noForeignLock(target));
        }
    }
    private static final class Write {
        final Lease lease;final MobEffectInstance incoming,expected;final Entity source;
        boolean entered,committing;
        Write(Lease l,MobEffectInstance e,MobEffectInstance previous,Entity s){lease=l;incoming=e;expected=previous;source=s;}
        boolean same(LivingEntity t,Holder<MobEffect> k){return lease.target==t&&incoming.is(k);}
    }
    public record Admission(MobEffectInstance previous,boolean retireOwned){}
    public static boolean isFrost(MobEffectInstance e){return e!=null&&e.is(TensuraMobEffects.getReference(TensuraMobEffects.FROST));}
    private static boolean noForeignLock(LivingEntity e){
        return e.getActiveEffects().stream().noneMatch(x->x.getEffect().unwrapKey()
            .map(k->LOCK_CONFLICT.contains(k.location().toString())).orElse(true));
    }
    private static boolean server(LivingEntity t){return t.level() instanceof ServerLevel w&&w.getServer().isSameThread();}
    private static Lease own(LivingEntity t,MobEffectInstance e){if(!server(t))return null;var l=LIVE.get(e);return l!=null&&l.target==t?l:null;}
    private static Write in(LivingEntity t,Holder<MobEffect> k){var w=INPUT.get();return w!=null&&w.same(t,k)?w:null;}
    private static boolean attrsIntact(Lease l){
        for(var q:l.templates){
            var a=l.target.getAttribute(q.attr);
            if(a!=null&&a.getModifier(q.id)!=l.motors.get(new MotorKey(a,q.id)))return false;
        }
        return true;
    }
    static boolean vacant(LivingEntity t,Holder<MobEffect> holder,boolean white){
        if(!server(t)||t.hasEffect(holder))return false;
        for(var q:white?WHITE_MOTORS:BURN_MOTORS){
            var a=t.getAttribute(q.attr);if(a!=null&&a.getModifier(q.id)!=null)return false;
        }
        return true;
    }
    static boolean claimedConstant(LivingEntity t,MobEffectInstance e){
        var l=own(t,e);return l!=null&&ScopedMysticConstantHealth.token(l.token);
    }
    static boolean owns(Object token,LivingEntity t,MobEffectInstance e){
        var l=own(t,e);return l!=null&&l.token==token&&l.owns()&&l.valid()&&attrsIntact(l);
    }
    static boolean modifierOwned(Object token,LivingEntity t,MobEffectInstance e,AttributeInstance a,ResourceLocation id){
        var l=own(t,e);var m=a.getModifier(id);
        return l!=null&&l.token==token&&m!=null&&l.motors.get(new MotorKey(a,id))==m;
    }
    static boolean retireExact(Object token,LivingEntity t,MobEffectInstance e){
        var l=own(t,e);if(l==null||l.token!=token)return false;
        boolean removed=retire(l);l.revoked=true;
        if(!removed)clearAttrs(l);
        return removed;
    }
    static boolean coating(Object token,LivingEntity t,MobEffectInstance e,AttributeInstance a,AttributeModifier m,Runnable stock){
        var l=own(t,e);var q=WHITE_MOTORS.getLast();
        if(l==null||l.token!=token||!l.owns()||!l.valid()||!attrsIntact(l)||l.templates!=WHITE_MOTORS
            ||a!=t.getAttribute(q.attr)||!q.id.equals(m.id())||m.amount()!=q.amount||m.operation()!=q.op
            ||a.getModifier(q.id)!=null)return false;
        l.motors.put(new MotorKey(a,q.id),m);
        stock.run();
        return a.getModifier(q.id)==m&&l.owns();
    }
    public static boolean vacant(LivingEntity t){
        var f=TensuraMobEffects.getReference(TensuraMobEffects.FROST);
        if(!(t.level() instanceof ServerLevel)||t.hasEffect(f)||!noForeignLock(t)
            ||t.getAttribute(Attributes.MOVEMENT_SPEED)==null||t.getAttribute(Attributes.JUMP_STRENGTH)==null)return false;
        for(var h:MOTORS){var a=t.getAttribute(h);if(a!=null&&a.getModifier(MOD)!=null)return false;}
        return true;
    }
    // Only the first provider is wired now. A shorter native parent refresh must pass the same
    // capability token, not the incoming carrier, through this same start/refresh machinery.
    public static boolean install(Object token,LivingEntity origin,LivingEntity foe,LivingEntity target,MobEffectInstance e,Entity source,int duration,
                                  boolean frost,BooleanSupplier permit,BooleanSupplier stock){
        if(token==null||origin==foe||target!=origin&&target!=foe||INPUT.get()!=null||!(target.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!target.isAlive()||target.isRemoved()||duration!=e.getDuration()||duration<1||duration>(ScopedPhotonBlade.carrierType(e)?2400:ScopedMoodBooster.ownCarrier(token,e)?600:ScopedWhiteFlame.isWhite(e)||ScopedMysticConstantHealth.carrierType(e)?300:ScopedMysticDefenses.auraEffect(e)?240:200)||e.getAmplifier()!=(truth(token,e)?2:0)
            ||frost!=isFrost(e)||!permit.getAsBoolean())return false;
        var old=target.getEffect(e.getEffect());var l=own(target,old);
        if(old!=null&&(l==null||l.token!=token||l.origin!=origin||l.foe!=foe||!l.valid()||duration>l.maxDuration))return false;
        if(old==null&&(LIVE.size()>=32||frost&&!vacant(target)))return false;
        if(l==null)l=new Lease(token,origin,foe,target,e,permit,duration);
        if(!attrsIntact(l))return false;
        var wr=new Write(l,e,old,source);INPUT.set(wr);
        try{
            boolean changed=stock.getAsBoolean();
            boolean alive=wr.committing&&l.owns()&&l.valid()&&(l.rotation==null||l.started)&&attrsIntact(l);
            if(alive&&changed)l.until=w.getGameTime()+l.instance.getDuration()+1L;
            if(!alive&&l.owns())l.revoked=true;
            return alive&&(changed||old!=null);
        }finally{
            INPUT.remove();
            if(!l.owns())LIVE.remove(l.instance,l);
        }
    }
    public static boolean admit(LivingEntity t,MobEffectInstance e,Entity owner){
        var w=in(t,e.getEffect());if(w==null)return true;
        if(w.committing)return false;
        if(w.incoming!=e)return true;
        if(w.entered||w.source!=owner)return false;w.entered=true;return true;
    }
    public static Admission read(LivingEntity t,MobEffectInstance e,Object old){
        if(INPUT.get()==null&&LIVE.isEmpty())return null;
        var w=in(t,e.getEffect());var prev=(MobEffectInstance)old;
        boolean scoped=w!=null&&w.incoming==e;
        var l=own(t,prev);
        if(!scoped&&l!=null&&(truth(l.token,prev)||ScopedHatefulShiver.ownIce(l.token,prev))&&ineffectiveTruth(prev,e))return new Admission(prev,false);
        return scoped||l!=null?new Admission(prev,!scoped):null;
    }
    private static boolean ineffectiveTruth(MobEffectInstance old,MobEffectInstance incoming){
        return old!=null&&incoming!=null&&old.getEffect().equals(incoming.getEffect())&&incoming.getAmplifier()<=old.getAmplifier()
            &&incoming.getDuration()>0&&incoming.getDuration()<=old.getDuration()&&(incoming.isAmbient()||!old.isAmbient())
            &&incoming.isVisible()==old.isVisible()&&incoming.showIcon()==old.showIcon()
            &&((TensuraMobEffectInstance)(Object)incoming).tensura$getSource()==((TensuraMobEffectInstance)(Object)old).tensura$getSource()&&((TensuraMobEffectInstance)(Object)incoming).tensura$getSourceAbility()==((TensuraMobEffectInstance)(Object)old).tensura$getSourceAbility();
    }
    public static boolean commit(LivingEntity t,MobEffectInstance e,Admission read,boolean put){
        if(INPUT.get()==null&&LIVE.isEmpty())return true;
        var w=in(t,e.getEffect());var old=t.getEffect(e.getEffect());
        if(w!=null&&w.incoming==e){
            if(read==null||read.retireOwned||!w.entered||w.committing||read.previous!=w.expected||old!=w.expected
                ||put!=(old==null)||!w.lease.valid()||!attrsIntact(w.lease))return false;
            w.committing=true;
            if(put)LIVE.put(e,w.lease); // native exact Map.put is next; publish before native attribute callbacks
            return true;
        }
        if(w!=null&&w.committing)return false;
        if(read==null)return own(t,old)==null;
        var l=own(t,old);
        if(!put&&!read.retireOwned&&old==read.previous&&l!=null&&(truth(l.token,old)||ScopedHatefulShiver.ownIce(l.token,old))&&ineffectiveTruth(old,e))return true;
        return put&&read.retireOwned&&old==read.previous&&l!=null&&retire(l)&&t.getEffect(e.getEffect())==null;
    }
    public static boolean force(LivingEntity t,MobEffectInstance incoming){
        if(INPUT.get()==null&&LIVE.isEmpty())return true;
        var w=in(t,incoming.getEffect());
        if(w!=null&&(w.committing||w.incoming==incoming))return false;
        var old=t.getEffect(incoming.getEffect());var l=own(t,old);
        return l==null||retire(l)&&t.getEffect(incoming.getEffect())==null;
    }
    public static boolean allowRemove(LivingEntity t,Holder<MobEffect> kind){
        var l=REMOVE.get();return l==null||l.target!=t||!l.instance.is(kind)||l.owns();
    }
    private static boolean retire(Lease l){
        if(!l.owns()||REMOVE.get()!=null)return false;
        REMOVE.set(l);
        try{return l.target.removeEffect(l.instance.getEffect())&&!l.owns();}
        finally{REMOVE.remove();}
    }
    public static void nativeStart(LivingEntity t,MobEffectInstance e,Runnable stock){
        var w=in(t,e.getEffect());
        if(w==null||w.incoming!=e){stock.run();return;}
        var l=w.lease;
        if(!w.committing||!l.owns()||!l.valid()||!attrsIntact(l))return;
        if(l.rotation==null){stock.run();return;}
        var prev=START.get();l.captured=false;START.set(l);
        try{
            stock.run();
            l.started=l.captured&&Float.isFinite(l.rotation.getLockedXRot())&&Float.isFinite(l.rotation.getLockedYRot());
        }finally{if(prev==null)START.remove();else START.set(prev);}
    }
    public static IEffect startStore(LivingEntity t,Supplier<IEffect> stock){
        var l=START.get();if(l==null||l.target!=t)return stock.get();
        l.captured=true;return l.rotation;
    }
    public static boolean nativeTick(MobEffectInstance e,LivingEntity t,BooleanSupplier stock){
        var l=own(t,e);if(l==null)return stock.getAsBoolean();
        if(!l.owns()||!l.valid()||!attrsIntact(l)||e.getAmplifier()!=(l.templates==PETRIFICATION_MOTORS?2:0)||e.getDuration()>l.maxDuration){l.revoked=true;return true;}
        if(l.rotation==null)return ScopedMysticDefenses.carrier(l.token,t,e,()->ScopedWhiteFlame.claimedCarrier(l.token,t,e,stock));
        if(!l.started){l.revoked=true;return true;}
        var prev=TICK.get();TICK.set(l);
        try{return stock.getAsBoolean();}finally{if(prev==null)TICK.remove();else TICK.set(prev);}
    }
    public static void nativeWebbed(LivingEntity t,Runnable stock){
        var l=TICK.get();
        if(l==null||l.target!=t){stock.run();return;}
        if(!l.owns()||!l.valid()||WEBBED.get()!=null)return;
        WEBBED.set(l);try{stock.run();}finally{WEBBED.remove();}
    }
    public static IEffect tickStore(LivingEntity t,Supplier<IEffect> stock){
        var l=WEBBED.get();return l!=null&&l.target==t?l.rotation:stock.get();
    }
    public static void attributes(LivingEntity t,MobEffectInstance e,int amp,Runnable stock){
        var l=own(t,e);
        if(l==null||l.templates.isEmpty()){stock.run();return;}
        if(!l.owns()||!l.valid()||amp!=(l.templates==PETRIFICATION_MOTORS?2:0)||!attrsIntact(l)){l.broken=true;return;}
        var prior=ATTR.get();ATTR.set(l);
        try{stock.run();}finally{if(prior==null)ATTR.remove();else ATTR.set(prior);}
        for(var q:l.templates){
            var instance=t.getAttribute(q.attr);
            if(!q.additional&&instance!=null&&!l.motors.containsKey(new MotorKey(instance,q.id)))l.broken=true;
        }
    }
    private static Template motor(Lease l,MobEffect effect,AttributeInstance a,ResourceLocation id){
        if(l==null||l.instance.getEffect().value()!=effect)return null;
        for(var x:l.templates)if(!x.additional&&x.id.equals(id)&&x.attr.equals(a.getAttribute())&&l.target.getAttribute(x.attr)==a)return x;
        return null;
    }
    public static boolean beforeAttr(MobEffect effect,AttributeInstance a,ResourceLocation id,BooleanSupplier stock){
        var l=ATTR.get();
        if(motor(l,effect,a,id)==null)return stock.getAsBoolean();
        var key=new MotorKey(a,id);var expected=l.motors.get(key);
        if(a.getModifier(id)!=expected){l.broken=true;return false;}
        boolean out=stock.getAsBoolean();l.motors.remove(key);return out;
    }
    public static void addAttr(MobEffect effect,AttributeInstance a,AttributeModifier m,Runnable stock){
        var l=ATTR.get();var shape=motor(l,effect,a,m.id());
        if(shape==null){stock.run();return;}
        if(a.getModifier(m.id())!=null||m.amount()!=shape.amount||m.operation()!=shape.op){l.broken=true;return;}
        l.motors.put(new MotorKey(a,m.id()),m);
        if(l.templates==PETRIFICATION_MOTORS||l.templates==SHIVER_MOTORS||l.templates==MOOD_MOTORS)a.addTransientModifier(m);else stock.run();
        if(a.getModifier(m.id())!=m)l.broken=true;
    }
    private static void clearAttrs(Lease l){
        for(var p:l.motors.entrySet()){
            var a=p.getKey().attr;var id=p.getKey().id;if(a.getModifier(id)==p.getValue())a.removeModifier(id);
        }
        l.motors.clear();
    }
    public static void removeAttrs(LivingEntity t,MobEffectInstance e,Runnable stock){
        var l=own(t,e);if(l==null||l.templates.isEmpty()){stock.run();return;}clearAttrs(l);
    }
    public static boolean save(LivingEntity t,MobEffectInstance e){return own(t,e)==null;}
    public static ListTag saveAttrs(LivingEntity t,ListTag list){
        if(!server(t))return list;
        for(var l:List.copyOf(LIVE.values())){
            if(l.target!=t)continue;
            for(var p:l.motors.entrySet()){
                if(p.getKey().attr.getModifier(p.getKey().id)!=p.getValue())continue;
                var id=p.getKey().attr.getAttribute().unwrapKey().orElse(null);if(id==null)continue;
                var encoded=p.getValue().save();
                for(int n=0;n<list.size();n++){
                    var a=list.getCompound(n);if(!a.getString("id").equals(id.location().toString()))continue;
                    var modifiers=a.getList("modifiers",Tag.TAG_COMPOUND);
                    for(int j=modifiers.size()-1;j>=0;j--)if(encoded.equals(modifiers.getCompound(j)))modifiers.remove(j);
                }
            }
        }return list;
    }
    public static void retireToken(BooleanSupplier permission){
        for(var l:List.copyOf(LIVE.values()))if(l.permitted==permission)l.revoked=true;
    }
    public static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!server(e.getEntity()))return;
        for(var l:List.copyOf(LIVE.values()))
            if(l.templates!=PETRIFICATION_MOTORS&&(e.getEntity()==l.origin&&e.getNewAboutToBeSetTarget()!=l.foe
                ||e.getEntity()==l.foe&&e.getNewAboutToBeSetTarget()!=l.origin))l.revoked=true;
    }
    public static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var l:List.copyOf(LIVE.values()))if(l.origin==e.getEntity()||l.foe==e.getEntity()){l.revoked=true;if(l.target==e.getEntity()&&l.owns())retire(l);}
    }
    public static void sweep(ServerTickEvent.Post e){
        for(var l:List.copyOf(LIVE.values())){
            if(l.world.getServer()!=e.getServer())continue;
            if(!l.owns()){clearAttrs(l);LIVE.remove(l.instance,l);continue;}
            if(!l.valid()||!attrsIntact(l)){
                l.revoked=true;
                if(!retire(l))clearAttrs(l); // respect native removal veto, own motors must still cease
            }
        }
    }
    public static void stop(ServerStoppedEvent e){LIVE.entrySet().removeIf(l->l.getValue().world.getServer()==e.getServer());}
    private ScopedNativeFrost(){}
}
