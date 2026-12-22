package dev.tensura.aci;

import com.github.hvnbael.trnightmare.registry.NeoNightmareAttributes;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.breath.FlameBreathProjectile;
import io.github.manasmods.tensura.entity.magic.breath.IceBreathProjectile;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBladeProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.WindBladeProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.attribute.TensuraGlobalAttributeIds;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;

/** Borrow a real empty preset slot during the provider's already scheduled native passive tick.
 * The exact resulting native modifiers are retained without save state and used only in stock damage arithmetic. */
public final class ScopedTrueDragonPassives {
    private enum Row {
        STORM("veldora_lord_of_storms","VeldoraLordOfStormsSkill",.5D,
            "tensura:wind_cutter","tensura:water_cutter_aspectual"),
        SCORCH("velgrynd_lord_of_scorch","VelgryndLordOfScorchSkill",.5D,"tensura:flame_domination"),
        FROST("velzard_lord_of_frost","VelzardLordOfFrostSkill",1.5D,"tensura:ice_breath"),
        EARTH("velgaia_lord_of_earth","VelgaiaLordOfEarthSkill",.75D,"trnightmare:gravity_press");
        final ResourceLocation id;final String type;final double amount;final List<ResourceLocation> attacks;
        Row(String id,String type,double amount,String... attacks){
            this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);
            this.type="com.github.hvnbael.trnightmare.ability.skill.ultimate."+type;this.amount=amount;
            this.attacks=Arrays.stream(attacks).map(ResourceLocation::parse).toList();
        }
        List<Holder<Attribute>> holders(){
            return switch(this){
                case STORM -> List.of(TensuraAttributes.WIND_BOOST,TensuraAttributes.LIGHTNING_BOOST,
                                      TensuraAttributes.WATER_BOOST,TensuraAttributes.SPACE_BOOST);
                case SCORCH -> List.of(TensuraAttributes.FLAME_BOOST,NeoNightmareAttributes.HEAT_BOOST,TensuraAttributes.LIGHT_BOOST);
                case FROST -> List.of(NeoNightmareAttributes.COLD_BOOST);
                case EARTH -> List.of(TensuraAttributes.EARTH_BOOST,TensuraAttributes.GRAVITY_BOOST);
            };
        }
        int used(ResourceLocation attack){
            return switch(this){case STORM -> attack.getPath().equals("wind_cutter")?0:2;
                case SCORCH -> 1; case FROST -> 0; case EARTH -> 1;};
        }
    }
    private static final class Pins {
        static final boolean OLD68=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
        static final boolean GRIMOIRE=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
        static final boolean PAIR=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private record Capture(Holder<Attribute> key,AttributeInstance attr,AttributeModifier mod){}
    private static final class NativeRun {
        final Mob actor;final Row row;final List<Holder<Attribute>> keys;final List<AttributeInstance> attrs;
        final Map<Holder<Attribute>,Capture> writes=new LinkedHashMap<>();
        Holder<Attribute> pending;
        boolean invalid,adding;
        NativeRun(Mob actor,Row row,List<Holder<Attribute>> keys,List<AttributeInstance> attrs){
            this.actor=actor;this.row=row;this.keys=keys;this.attrs=attrs;
        }
    }
    private record Lease(Row row,WeakReference<Mob> foe,WeakReference<ManasSkillInstance> lord,
        WeakReference<ManasSkillInstance> attack,long expires,List<Capture> capture){}
    private static final ResourceLocation ID=TensuraGlobalAttributeIds.ELEMENTAL_BOOST;
    private static final Map<Mob,Lease> LEASES=new WeakHashMap<>();
    private static final ThreadLocal<NativeRun> NATIVE_TICK=new ThreadLocal<>();
    private static final ThreadLocal<Capture> READ=new ThreadLocal<>();

    private static Row row(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())||i.getSkill()==null)return null;
        for(var row:Row.values())if(row.id.equals(i.getSkillId())&&row.type.equals(i.getSkill().getClass().getName())&&i.getModes()==2)return row;
        return null;
    }
    private static boolean enabled(Row r){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedTrueDragonPassives
            &&!Settings.legacyNativeAdapters&&Pins.PAIR&&(r==Row.EARTH?Pins.GRIMOIRE:Pins.OLD68);
    }
    private static boolean resident(SkillStorage b,ManasSkillInstance i){
        return b!=null&&i!=null&&i.getSkillId()!=null&&b.getSkill(i.getSkillId()).orElse(null)==i
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D;
    }
    private static boolean fight(Mob a,Mob t){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level() instanceof ServerLevel w
            &&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&!a.isBaby()&&!t.isBaby()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&!a.isUsingItem()&&!a.isSleeping()&&!t.isInvulnerable()&&a.distanceToSqr(t)<=12D*12D&&a.hasLineOfSight(t)
            &&w.getNearestPlayer(a,48D)==null&&w.getNearestPlayer(t,48D)==null
            &&ScopedNightmareSlotReactions.ordinary(a,t)&&Combat.eligibleBaseDelayedAttack(a,t);
    }
    private static boolean competingDragon(SkillStorage b,ManasSkillInstance choice){
        return b.getLearnedSkills().stream().anyMatch(s->s!=choice&&(row(s)!=null||s.getSkillId()!=null
            &&s.getSkillId().toString().equals("trnightmare:velihility_lord_of_voids")));
    }
    private static ManasSkillInstance attack(Row r,Mob a,Mob t,SkillStorage b){
        for(var id:r.attacks){
            var attack=b.getSkill(id).orElse(null);
            if(!resident(b,attack)||attack.onCoolDown(0)||!attack.canInteractSkill(a)||!attack.canActivateSkill(a,0))continue;
            if(AciApi.adapters(attack).stream().anyMatch(x->x.mode()==0&&x.role()==AciApi.Role.DAMAGE
                &&x.eligible(a,t,attack)&&VerifiedLanes.allows(a,attack,x)))return attack;
        }
        return null;
    }
    private static boolean owns(Capture c){
        return c!=null&&c.attr.getModifier(ID)==c.mod;
    }
    private static boolean shape(Row r,AttributeModifier m){
        return m!=null&&m.id().equals(ID)&&m.amount()==r.amount&&m.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
    }
    private static void clear(List<Capture> slots){
        for(var c:slots)if(owns(c))c.attr.removeModifier(ID);
    }
    public static void naturalTick(ManasSkillInstance i,LivingEntity actor,Runnable stock){
        var r=row(i);
        if(r==null||!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!enabled(r)||NATIVE_TICK.get()!=null){stock.run();return;}
        LEASES.remove(a);
        if(!(a.getTarget() instanceof Mob t)||!fight(a,t)){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        if(!resident(b,i)||slots==null||!b.getHeldSkills().isEmpty()||competingDragon(b,i)
            ||slots.isAbilityInActivePreset(i.getSkill())){stock.run();return;}
        var chosen=attack(r,a,t,b);var slot=chosen==null?null:NativeSlot.choose(a,i,0,true);
        if(slot==null||!slot.temporary()){stock.run();return;}
        var attrs=r.holders();
        var open=new ArrayList<AttributeInstance>();
        for(var h:attrs){
            var at=a.getAttribute(h);
            if(at==null||at.getModifier(ID)!=null||!Double.isFinite(at.getValue())||at.getValue()<=0D){stock.run();return;}
            open.add(at);
        }
        int use=r.used(chosen.getSkillId());double prior=open.get(use).getValue();
        var flow=new NativeRun(a,r,attrs,open);
        boolean[] ran={false};
        NATIVE_TICK.set(flow);
        try{
            slot.perform(a,i,0,()->{
                if(!fight(a,t)||!resident(b,i)||!resident(b,chosen)||competingDragon(b,i)
                    ||!slots.isAbilityInActivePreset(slot.index(),i.getSkill(),0)||open.stream().anyMatch(q->q.getModifier(ID)!=null))return false;
                ran[0]=true;
                boolean complete=false;
                try{
                    stock.run(); // Continue the real registered tick after its preceding Manas PRE event, once.
                    complete=true;
                }finally{
                    var result=attrs.stream().map(flow.writes::get).filter(Objects::nonNull).toList();
                    boolean effective=!flow.invalid&&result.size()==attrs.size()&&result.stream().allMatch(ScopedTrueDragonPassives::owns)
                        &&Double.isFinite(open.get(use).getValue())&&open.get(use).getValue()>prior;
                    clear(result); // Exact observed transient objects only; stock Storm's removal omits Space.
                    if(complete&&effective&&fight(a,t)&&resident(b,i)&&resident(b,chosen))
                        LEASES.put(a,new Lease(r,new WeakReference<>(t),new WeakReference<>(i),new WeakReference<>(chosen),
                            a.level().getGameTime()+64L,result));
                }
                return true;
            });
        }finally{NATIVE_TICK.remove();}
        if(!ran[0])stock.run();
    }

    public static void nativeMultiply(LivingEntity a,Holder<Attribute> key,double mult,Runnable stock){
        var run=NATIVE_TICK.get();
        if(run==null||run.actor!=a){stock.run();return;}
        int which=run.keys.indexOf(key);
        if(run.adding||run.pending!=null||which<0||run.writes.containsKey(key)||mult!=run.row.amount+1D
            ||a.getAttribute(key)!=run.attrs.get(which)||run.attrs.get(which).getModifier(ID)!=null){
            run.invalid=true;return;
        }
        run.pending=key;
        try{stock.run();if(!run.writes.containsKey(key))run.invalid=true;}
        finally{run.pending=null;}
    }
    public static void nativeRemove(LivingEntity a,Holder<Attribute> key,double mult,Runnable stock){
        var run=NATIVE_TICK.get();
        if(run==null||run.actor!=a){stock.run();return;}
        if(!run.keys.contains(key)||mult!=run.row.amount+1D){run.invalid=true;return;}
        var made=run.writes.get(key);
        if(!owns(made))return; // No provider removal of any same-name/same-amount foreign object in our scope.
        stock.run();
        run.invalid=true; // The intended native callback installs once, after its initial no-op cleanup.
    }
    private static NativeRun nativeWriting(LivingEntity a,Holder<Attribute> key,AttributeInstance at){
        var run=NATIVE_TICK.get();
        if(run==null||run.actor!=a||run.pending!=key||run.adding)return null;
        int which=run.keys.indexOf(key);
        return which>=0&&run.attrs.get(which)==at?run:null;
    }
    public static boolean transientBefore(LivingEntity a,Holder<Attribute> key,AttributeInstance at,ResourceLocation id,
                                     java.util.function.BooleanSupplier stock){
        var run=nativeWriting(a,key,at);
        if(run==null||!ID.equals(id))return stock.getAsBoolean();
        if(at.getModifier(ID)!=null)run.invalid=true;
        return false; // Native unconditional remove is unnecessary: our branch is vacancy-only.
    }
    public static void transientInstall(LivingEntity a,Holder<Attribute> key,AttributeInstance at,AttributeModifier m,Runnable stock){
        var run=nativeWriting(a,key,at);
        if(run==null||!ID.equals(m.id())){stock.run();return;}
        if(run.invalid||!shape(run.row,m)||at.getModifier(ID)!=null||run.writes.containsKey(key)){
            run.invalid=true;return;
        }
        run.adding=true;
        try{
            at.addTransientModifier(m); // Exact stock-created object, but never enter the permanent save set.
        }finally{
            run.adding=false;
            if(at.getModifier(ID)==m)run.writes.put(key,new Capture(key,at,m));else run.invalid=true;
        }
    }
    private static boolean actualReader(Row r,Mob a,Mob t,ManasSkillInstance known,DamageSource d){
        if(!(d instanceof TensuraDamageSource x)||d.getEntity()!=a||x.tensura$getAbilityInstance()==null
            ||x.tensura$getAbilityInstance().getSkill()!=known.getSkill()||x.tensura$getAbilityMode()!=0)return false;
        var direct=d.getDirectEntity();
        if(r==Row.EARTH)return direct==a&&x.tensura$getAbilityInstance()==known&&d.is(TensuraDamageTypes.GRAVITY_ELEMENTAL)
            &&TensuraDamageHelper.isTensuraMagic(d)&&TensuraDamageHelper.isGravityDamage(d);
        if(!(direct instanceof TensuraProjectile proj)||proj.getOwner()!=a||proj.level()!=a.level()||proj.isRemoved())return false;
        return switch(r){
            case STORM -> TensuraDamageHelper.isTensuraMagic(d)&&
                (known.getSkillId().getPath().equals("wind_cutter")?
                    proj.getClass()==WindBladeProjectile.class&&d.is(TensuraDamageTypes.WIND_ELEMENTAL)&&x.tensura$getElement()==Element.WIND:
                    proj.getClass()==WaterBladeProjectile.class&&d.is(TensuraDamageTypes.WATER_BLADE)&&x.tensura$getElement()==Element.WATER);
            case SCORCH -> proj.getClass()==FlameBreathProjectile.class&&ScopedSharedFlameBreath.marked(proj)
                &&d.is(TensuraDamageTypes.FLAME_BREATH)&&!TensuraDamageHelper.isTensuraMagic(d)&&TensuraDamageHelper.isHeat(d);
            case FROST -> proj.getClass()==IceBreathProjectile.class&&d.is(TensuraDamageTypes.ICE_BREATH)
                &&!TensuraDamageHelper.isTensuraMagic(d)&&TensuraDamageHelper.isCold(d);
            default -> false;
        };
    }
    public static void nativeReader(LivingEntity victim,DamageSource d,Changeable<Float> v,Runnable stock){
        var active=READ.get();
        if(active!=null){
            boolean hide=owns(active);
            if(hide)active.attr.removeModifier(ID);
            try{stock.run();}
            finally{if(hide&&active.attr.getModifier(ID)==null)active.attr.addTransientModifier(active.mod);}
            return;
        }
        if(d==null||v==null||v.get()==null||!Float.isFinite(v.get())||v.get()<=0F||!(d.getEntity() instanceof Mob a)
            ||!(victim instanceof Mob t)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()){stock.run();return;}
        var p=LEASES.get(a);
        if(p==null){stock.run();return;}
        var i=p.lord.get();var known=p.attack.get();var b=SkillAPI.getSkillsFrom(a);
        var slots=TensuraStorages.getAbilityFrom(a);
        if(!enabled(p.row)||p.foe.get()!=t||a.level().getGameTime()>=p.expires||!fight(a,t)||!resident(b,i)||!resident(b,known)
            ||slots==null||slots.isAbilityInActivePreset(i.getSkill())||competingDragon(b,i)
            ||p.capture.stream().anyMatch(c->a.getAttribute(c.key)!=c.attr||c.attr.getModifier(ID)!=null)
            ||!actualReader(p.row,a,t,known,d)){stock.run();return;}
        // Temporarily expose the exact native-produced objects just to the genuine, original damage reader.
        // The stock core method (and the stock Nightmare HEAD injection) own the multiplier calculations.
        var selected=p.capture.get(p.row.used(known.getSkillId()));
        READ.set(selected);
        try{
            selected.attr.addTransientModifier(selected.mod);
            stock.run();
        }finally{if(owns(selected))selected.attr.removeModifier(ID);READ.remove();}
    }
    private ScopedTrueDragonPassives(){}
}
