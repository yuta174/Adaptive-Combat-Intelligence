package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthSpikesMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.magic.spike.DripstoneSpikeEntity;
import io.github.manasmods.tensura.entity.magic.spike.SpikeEntity;
import io.github.manasmods.tensura.entity.monster.BeastGnomeEntity;
import io.github.manasmods.tensura.entity.template.subclass.IElementalSpirit;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** A single native unmastered Earth Spike, in a clear lane whose original opponent remains eligible. */
public final class GnomeEarthSpikes implements AciApi.Adapter {
    static final GnomeEarthSpikes INPUT=new GnomeEarthSpikes();
    static final ResourceLocation ID=ResourceLocation.parse("tensura:earth_spikes");
    private static final String MARK="aci_172_scoped_earth_spike";
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<SpikeEntity,Lease> LEASES=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private record Lease(WeakReference<Mob> actor,WeakReference<Mob> target,WeakReference<ManasSkillInstance> skill,Vec3 point,long expires){}
    private static final class Frame {
        final Mob actor,target;final ManasSkillInstance skill;final Vec3 point;
        boolean entered,offered,spawned;
        Frame(Mob a,Mob t,ManasSkillInstance i){actor=a;target=t;skill=i;point=t.position();}
    }
    private GnomeEarthSpikes(){}
    static boolean shape(ManasSkillInstance i){return Settings.gnomeEarthSpikes&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==EarthSpikesMagic.class;}
    static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob t&&qualified(a,t,i,true);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 60;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((EarthSpikesMagic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){return 14;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob foe&&qualified(a,foe,i,true);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return ObjectSelectionHelper.getTargetingEntity(a,20D,false,true) instanceof Mob foe&&a.getTarget()==foe&&clear(a,foe)?foe:null;}
    private static boolean clear(Mob a,Mob foe){
        if(!(a.level() instanceof ServerLevel l)||!a.hasLineOfSight(foe))return false;
        Vec3 eye=a.getEyePosition(),end=foe.getEyePosition();
        if(!DirectVoiceCannon.loaded(l,eye,eye.add(a.getLookAngle().scale(20)))||!DirectVoiceCannon.clear(l,a,eye,end))return false;
        var hit=foe.getBoundingBox().clip(eye,end);
        if(hit.isEmpty())return false;
        var lane=new AABB(eye,hit.get()).inflate(.25);
        return l.getEntitiesOfClass(LivingEntity.class,lane,e->e!=a&&e!=foe&&e.isAlive()
            &&e.getBoundingBox().inflate(.05).clip(eye,hit.get()).isPresent()).isEmpty();
    }
    private static boolean safeGround(ServerLevel l,Mob foe){
        if(!foe.onGround())return false;
        var feet=foe.blockPosition();
        if(!l.hasChunkAt(feet)||!l.getBlockState(foe.getOnPos().below()).isSolid()||!l.getBlockState(feet.below()).isSolid())return false;
        for(int y=0;y<=4;y++){
            BlockPos pos=feet.above(y);
            if(!l.getFluidState(pos).isEmpty()||!l.getBlockState(pos).isAir())return false;
        }
        return true;
    }
    private static boolean common(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||a==null||t==null||a.getClass()!=BeastGnomeEntity.class||!(a.level() instanceof ServerLevel l)||t.level()!=l||!l.getServer().isSameThread()
            ||a.getTarget()!=t||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE)
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
            ||i.getMastery()<0||i.isMastered(a)||!a.hasLineOfSight(t)||a.distanceToSqr(t)<25||a.distanceToSqr(t)>196
            ||l.players().stream().anyMatch(p->p.distanceToSqr(t)<256))return false;
        var spirit=(IElementalSpirit)a;var spell=(EarthSpikesMagic)i.getSkill();var store=TensuraStorages.getSpiritFrom(a);
        var grade=store==null?null:store.getSpiritLevel(Element.EARTH);var skills=SkillAPI.getSkillsFrom(a);
        return skills!=null&&skills.getSkill(ID).orElse(null)==i&&spirit.getElemental()==Element.EARTH
            &&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0&&(grade==null||grade.compareTo(spell.getLevel())>=0);
    }
    private static boolean qualified(Mob a,Mob t,ManasSkillInstance i,boolean pay){
        if(!common(a,t,i)||!safeGround((ServerLevel)a.level(),t))return false;
        var spell=(EarthSpikesMagic)i.getSkill();var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).EarthSpikes;
        var x=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return c.range==20D&&c.spikeDamage==30F&&c.spikeHeight==3F&&spell.getDefaultCastTime()==40
            &&spell.getMagiculeCost(a,i,0)==500&&spell.getAuraCost(a,i,0)==0
            &&(!pay||!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)&&a.level().getGameTime()-LAST.getOrDefault(a,-1000L)>=100
                &&x!=null&&Double.isFinite(max)&&x.getMagicule()>=500+Math.max(1,max*.1));
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,Runnable original){
        if(ACTIVE.get()!=null||!(target instanceof Mob foe)||!qualified(a,foe,i,true)||INPUT.select(a,i)!=foe)return false;
        var f=new Frame(a,foe,i);ACTIVE.set(f);
        try{original.run();return f.spawned;}
        finally{ACTIVE.remove();}
    }
    public static boolean claim(ManasSkillInstance i,LivingEntity a,int mode){
        var f=ACTIVE.get();if(f==null)return true;
        if(f.entered||a!=f.actor||i!=f.skill||mode!=0||!qualified(f.actor,f.target,i,true)||INPUT.select(f.actor,i)!=f.target)return false;
        f.entered=true;return true;
    }
    public static boolean mayDebit(LivingEntity a,ManasSkillInstance i,int mode){
        var f=ACTIVE.get();
        return f==null||f.entered&&a==f.actor&&i==f.skill&&mode==0&&qualified(f.actor,f.target,i,true)
            &&f.target.position().equals(f.point)&&INPUT.select(f.actor,i)==f.target;
    }
    public static boolean scoped(){return ACTIVE.get()!=null;}
    public static LivingEntity selector(LivingEntity selected){
        var f=ACTIVE.get();
        if(f==null)return selected;
        if(selected!=f.target||!f.target.position().equals(f.point)||!qualified(f.actor,f.target,f.skill,false)||!clear(f.actor,f.target))throw new Declined();
        return selected;
    }
    public static final class Declined extends RuntimeException {public Declined(){super(null,null,false,false);}}
    public static boolean spawn(Level l,Entity e,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null)return original.getAsBoolean();
        if(f.offered||!(e instanceof DripstoneSpikeEntity spike)||e.getClass()!=DripstoneSpikeEntity.class||l!=f.actor.level()
            ||spike.getOwner()!=f.actor||!e.position().equals(f.point)||!e.position().equals(f.target.position())
            ||spike.getDamage()!=30||spike.getHeight()!=3||spike.getAoeDamage()!=0||spike.getContactDamage()!=0
            ||spike.getBreakEffect()!=null||!qualified(f.actor,f.target,f.skill,false))throw new Declined();
        f.offered=true;
        e.getPersistentData().putBoolean(MARK,true);
        LEASES.put(spike,new Lease(new WeakReference<>(f.actor),new WeakReference<>(f.target),new WeakReference<>(f.skill),f.point,l.getGameTime()+32));
        f.spawned=original.getAsBoolean();if(f.spawned)LAST.put(f.actor,l.getGameTime());else LEASES.remove(spike);
        return f.spawned;
    }
    public static boolean marked(Entity spike){return spike.level() instanceof ServerLevel&&spike.getPersistentData().getBoolean(MARK);}
    public static boolean live(SpikeEntity spike){
        if(!marked(spike))return true;
        var f=LEASES.get(spike);if(f==null||spike.level().getGameTime()>=f.expires||!spike.position().equals(f.point)
            ||spike.getAoeDamage()!=0||spike.getContactDamage()!=0||spike.getBreakEffect()!=null)return false;
        var t=f.target.get();var a=f.actor.get();
        return t!=null&&a!=null&&spike.getOwner()==a&&common(a,t,f.skill.get())
            &&t.distanceToSqr(f.point)<12&&DirectVoiceCannon.clear((ServerLevel)spike.level(),a,spike.position().add(0,.3,0),t.getEyePosition());
    }
    public static boolean allowed(SpikeEntity spike,Entity target){
        if(!marked(spike))return true;
        var f=LEASES.get(spike);return f!=null&&f.target.get()==target&&live(spike);
    }
    public static List<Entity> occupants(SpikeEntity spike,List<Entity> original){
        return !marked(spike)?original:original.stream().filter(t->allowed(spike,t)).toList();
    }
    static void join(EntityJoinLevelEvent e){if(e.loadedFromDisk()&&e.getEntity() instanceof SpikeEntity&&marked(e.getEntity()))e.setCanceled(true);}
}
