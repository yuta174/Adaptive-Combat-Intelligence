package dev.tensura.aci;

import dev.architectury.event.EventResult;
import dev.tensura.aci.mixin.ScopedGiantDeactivate;
import dev.tensura.aci.mixin.ScopedTitanDeactivate;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.skill.intrinsic.GiantificationSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.TitanificationSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact native unmastered size forms. ACI owns only the native modifiers installed by its press. */
public enum ScopedNativeGrowth implements AciApi.Adapter {
    INPUT;
    private enum Form {
        GIANT("giantification",GiantificationSkill.class,2.5,6,0),
        TITAN("titanification",TitanificationSkill.class,4,60,20);
        final ResourceLocation id;final Class<?> impl;final double scale,attack,armor;
        Form(String id,Class<?> impl,double scale,double attack,double armor){
            this.id=ResourceLocation.fromNamespaceAndPath("tensura",id);this.impl=impl;
            this.scale=scale;this.attack=attack;this.armor=armor;
        }
    }
    private static final List<Holder<Attribute>> ATTRS=List.of(Attributes.SCALE,Attributes.ATTACK_DAMAGE,Attributes.ARMOR,
        Attributes.STEP_HEIGHT,Attributes.MOVEMENT_SPEED,Attributes.JUMP_STRENGTH,Attributes.SAFE_FALL_DISTANCE,
        Attributes.ENTITY_INTERACTION_RANGE,Attributes.BLOCK_INTERACTION_RANGE);
    private static final class Stack {
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private record Installed(AttributeInstance attr,AttributeModifier modifier){}
    private static final class Lease {
        final WeakReference<Mob> caster,foe;final WeakReference<ManasSkillInstance> skill;
        final Form form;final int key;final long expires;
        final List<Installed> installed=new ArrayList<>(ATTRS.size());
        boolean entered;
        Lease(Mob a,Mob t,ManasSkillInstance i,Form form,int key){
            caster=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);this.form=form;this.key=key;
            expires=a.level().getGameTime()+(form==Form.TITAN?2400:1200);
        }
    }
    private static final ThreadLocal<Lease> PRESS=new ThreadLocal<>();
    private static final Map<Mob,Lease> OWNED=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedNativeGrowth
        &&!Settings.legacyNativeAdapters&&Stack.PIN&&StockCastOwnership.pinnedPair();}
    private static Form shape(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||i.getSkillId()==null)return null;
        for(Form f:Form.values())if(f.id.equals(i.getSkillId())&&i.getSkill().getClass()==f.impl)return f;
        return null;
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){return enabled()&&shape(i)!=null?INPUT:null;}
    private static boolean config(Form f){
        var c=ConfigRegistry.getConfig(IntrinsicSkillConfig.class);if(c==null)return false;
        if(f==Form.GIANT){var v=c.Giantification;return v!=null&&v.maxSize==3&&v.damage==6&&v.rangeMultiplier==1.5;}
        var v=c.Titanification;return v!=null&&v.maxSize==6&&v.damage==60&&v.armor==20&&v.rangeMultiplier==1.75
            &&v.duration==120&&v.cooldown==300;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,Form f){
        if(!enabled()||!config(f)||a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||NativeOrigins.changing(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()
            ||a.isShiftKeyDown()||t.isInvulnerable()||a.distanceToSqr(t)>36||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)||shape(i)!=f
            ||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()||i.isToggled()||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(f.id).orElse(null)==i;
    }
    private static boolean free(Mob a){
        var scale=a.getAttribute(Attributes.SCALE);
        if(scale==null||scale.getValue()!=1||a.getAttribute(Attributes.ATTACK_DAMAGE)==null)return false;
        for(Holder<Attribute> h:ATTRS){
            var attr=a.getAttribute(h);if(attr==null)continue;
            for(Form f:Form.values())if(attr.getModifier(f.id)!=null)return false;
        }
        return true;
    }
    private static boolean fit(Mob a,Form f){
        var w=(ServerLevel)a.level();
        double r=a.getBbWidth()*f.scale*.5,h=a.getBbHeight()*f.scale;
        var box=new AABB(a.getX()-r,a.getY(),a.getZ()-r,a.getX()+r,a.getY()+h,a.getZ()+r);
        return a.onGround()&&w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
            &&w.noCollision(a,box)&&w.getEntities(a,box,e->e instanceof LivingEntity&&e.isAlive()).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=shape(i);
        return f!=null&&a.getTarget() instanceof Mob t&&!OWNED.containsKey(a)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&live(a,t,i,f)&&!i.isMastered(a)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&free(a)&&fit(a,f);
    }
    @Override public AciApi.Role role(){return AciApi.Role.BUFF;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 1;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public boolean pressed(){return true;}
    @Override public boolean selfOnly(){return true;}
    @Override public double priority(){return 73;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    static boolean press(Mob a,ManasSkillInstance i,int key,BooleanSupplier nativeInput){
        if(PRESS.get()!=null||!candidate(a,i)||!(a.getTarget() instanceof Mob t))return false;
        var f=shape(i);var lease=new Lease(a,t,i,f,key);PRESS.set(lease);
        NEXT.put(a,a.level().getGameTime()+100);
        boolean success=false;
        try{
            if(!nativeInput.getAsBoolean()||!lease.entered||!live(a,t,i,f))return false;
            var scale=a.getAttribute(Attributes.SCALE);var atk=a.getAttribute(Attributes.ATTACK_DAMAGE);
            var sm=scale==null?null:scale.getModifier(f.id);var am=atk==null?null:atk.getModifier(f.id);
            var ar=a.getAttribute(Attributes.ARMOR);var armor=ar==null?null:ar.getModifier(f.id);
            if(sm==null||am==null||sm.amount()!=f.scale-1||am.amount()!=f.attack
                ||f==Form.TITAN&&(armor==null||armor.amount()!=f.armor||!i.onCoolDown(0)))return false;
            OWNED.put(a,lease);success=true;return true;
        }catch(Declined declined){return false;}
        finally{PRESS.remove();if(!success)restore(a,lease);}
    }
    public static boolean beforePress(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var l=PRESS.get();
        if(l==null||l.caster.get()!=a)return true;
        var mob=l.caster.get();var slots=TensuraStorages.getAbilityFrom(a);
        if(l.entered||l.skill.get()!=i||l.key!=key||mode!=0||slots==null||!slots.isAbilityInActivePreset(key,i.getSkill(),0)
            ||!candidate(mob,i))return false;
        l.entered=true;return true;
    }
    public static void write(LivingEntity a,AttributeInstance attr,AttributeModifier value,Runnable original){
        var l=PRESS.get();
        if(l==null||l.caster.get()!=a){original.run();return;}
        if(!l.entered||!l.form.id.equals(value.id())||!Double.isFinite(value.amount())
            ||value.operation()!=AttributeModifier.Operation.ADD_VALUE||attr.getModifier(value.id())!=null
            ||ATTRS.stream().noneMatch(x->a.getAttribute(x)==attr))throw new Declined();
        // Exactly the provider-created modifier, but transient so an ACI lease cannot leak into a save.
        attr.addTransientModifier(value);
        l.installed.add(new Installed(attr,value));
    }
    private static void restore(Mob a,Lease l){
        if(l.installed.isEmpty())return;
        var i=l.skill.get();
        boolean ours=l.installed.stream().allMatch(m->m.attr.getModifier(l.form.id)==m.modifier);
        try{
            if(ours&&shape(i)==l.form){
                if(i.getSkill() instanceof ScopedGiantDeactivate g)g.aci$nativeEnd(a);
                else if(i.getSkill() instanceof ScopedTitanDeactivate t)t.aci$nativeEnd(i,a);
            }
        }finally{
            for(var m:l.installed)if(m.attr.getModifier(l.form.id)==m.modifier)m.attr.removeModifier(l.form.id);
            l.installed.clear();
        }
    }
    private static void retire(Mob a){
        var l=OWNED.remove(a);if(l!=null)restore(a,l);
    }
    static void pre(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var l=OWNED.get(a);if(l==null)return;
        if(w.getGameTime()>=l.expires||!live(a,l.foe.get(),l.skill.get(),l.form)
            ||!l.installed.stream().allMatch(m->m.attr.getModifier(l.form.id)==m.modifier))retire(a);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var pair:new ArrayList<>(OWNED.entrySet())){
            var a=pair.getKey();var t=pair.getValue().foe.get();
            if(a!=null&&(a==e.getEntity()&&t!=e.getNewAboutToBeSetTarget()||t==e.getEntity()&&a!=e.getNewAboutToBeSetTarget()))retire(a);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var pair:new ArrayList<>(OWNED.entrySet()))if(pair.getKey()!=null
            &&(pair.getKey()==e.getEntity()||pair.getValue().foe.get()==e.getEntity()))retire(pair.getKey());
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()){
                var l=OWNED.get(a);if(l!=null&&l.skill.get()==i)retire(a);
            }
            return EventResult.pass();
        });
    }
    public static boolean nativeDefense(LivingEntity a,DamageSource source){
        if(!(a instanceof Mob mob)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return true;
        var l=OWNED.get(mob);
        return l==null||l.form!=Form.TITAN||source.getEntity()==l.foe.get()&&live(mob,l.foe.get(),l.skill.get(),l.form);
    }
}
