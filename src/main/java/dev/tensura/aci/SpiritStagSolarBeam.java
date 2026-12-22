package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.light.SolarBeamMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import io.github.manasmods.tensura.entity.magic.beam.SolarBeamProjectile;
import io.github.manasmods.tensura.entity.template.subclass.IElementalSpirit;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Native held bolt, frozen after deployment; neither stock Stag attack nor Solar Wave is intercepted. */
public final class SpiritStagSolarBeam implements AciApi.Adapter {
    static final SpiritStagSolarBeam INPUT=new SpiritStagSolarBeam();
    static final ResourceLocation ID=ResourceLocation.parse("tensura:solar_beam");
    private static final String MARK="aci_179_stag_beam";
    private static final int WINDUP=40, MAX=27, MIN=22, LEASE=4, RETRY=120;
    private static final ThreadLocal<Attempt> FRAME=new ThreadLocal<>();
    private static final WeakHashMap<SolarBeamProjectile,Scope> LEASES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> LAST=new WeakHashMap<>();
    private static final class Attempt {
        final Mob a,t;final ManasSkillInstance i; final int tick;boolean used,debit;
        SolarBeamProjectile offered;
        Attempt(Mob a,Mob t,ManasSkillInstance i,int tick){this.a=a;this.t=t;this.i=i;this.tick=tick;}
    }
    private static final class Scope {
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;
        final long until;
        final Vec3 origin;
        final float yaw,pitch;
        boolean used;
        Scope(Attempt f,SolarBeamProjectile p){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);
            until=p.level().getGameTime()+LEASE;origin=p.position();yaw=p.getYaw();pitch=p.getPitch();}
    }
    private SpiritStagSolarBeam(){}
    static boolean shape(ManasSkillInstance i){return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==SolarBeamMagic.class;}
    static boolean actor(Mob a){return Settings.spiritStagSolarBeam&&SpiritStagSolarWave.wild(a);}
    static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob t&&qualified(a,t,i,true);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 60;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((SolarBeamMagic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){return MAX;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob foe&&qualified(a,foe,i,true);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&qualified(a,t,i,true)?t:null;}
    private static boolean qualified(Mob a,Mob t,ManasSkillInstance i,boolean pay){
        if(!shape(i)||!actor(a)||t==null||t.level()!=a.level()||a.getTarget()!=t
          ||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
          ||!VerifiedLanes.fieldOpponent(a,t)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(t)
          ||t.isInvulnerable()||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
          ||a.distanceToSqr(t)<MIN*MIN||a.distanceToSqr(t)>MAX*MAX)return false;
        var l=(ServerLevel)a.level();var eye=a.getEyePosition();var end=t.getEyePosition();
        if(!DirectVoiceCannon.loaded(l,eye,end)||!DirectVoiceCannon.clear(l,a,eye,end))return false;
        var room=new AABB(eye,eye.add(end.subtract(eye).normalize().scale(30))).inflate(12);
        if(l.players().stream().anyMatch(p->room.intersects(p.getBoundingBox())))return false;
        var spell=(SolarBeamMagic)i.getSkill();var spirit=(IElementalSpirit)a;
        var store=TensuraStorages.getSpiritFrom(a);var grade=store==null?null:store.getSpiritLevel(Element.LIGHT);
        var known=SkillAPI.getSkillsFrom(a);var existence=TensuraStorages.getExistenceFrom(a);
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).SolarBeam;
        double maxMp=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return known!=null&&known.getSkill(ID).orElse(null)==i&&existence!=null
          &&existence.getHarvestTick()<=0&&existence.getHarvestGiftTick()<=0
          &&spirit.getElemental()==Element.LIGHT&&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0
          &&(grade==null||grade.compareTo(spell.getLevel())>=0)&&spell.getDefaultCastTime()==WINDUP
          &&c.damage==20&&c.range==30&&spell.getMagiculeCost(a,i,0)==500&&spell.getAuraCost(a,i,0)==0
          &&(!pay||!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)&&Double.isFinite(maxMp)
              &&existence.getMagicule()>=500+Math.max(1,maxMp*.1)&&l.getGameTime()-LAST.getOrDefault(a,-RETRY*3L)>=RETRY
              &&(i.getTag()==null||i.getTag().getInt("BeamID")==0));
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int tick,BooleanSupplier nativeHeld){
        if(FRAME.get()!=null||!(t instanceof Mob foe)||tick>WINDUP||!qualified(a,foe,i,true))return false;
        var f=new Attempt(a,foe,i,tick);FRAME.set(f);
        try{var keep=nativeHeld.getAsBoolean();return tick<WINDUP&&keep;}
        finally{
            if(f.offered!=null&&i.getTag()!=null&&i.getTag().getInt("BeamID")==f.offered.getId()){
                i.getTag().remove("BeamID");i.markDirty();
            }
            FRAME.remove();
        }
    }
    public static boolean beamStart(LivingEntity a,ManasSkillInstance i,int mode,int tick){
        var f=FRAME.get();if(f==null)return true;
        if(f.used||f.a!=a||f.i!=i||mode!=0||tick!=WINDUP||tick!=f.tick||!qualified(f.a,f.t,i,true))return false;
        f.used=true;return true;
    }
    public static boolean beforeDebit(LivingEntity a,double aura,double mp){
        var f=FRAME.get();if(f==null)return true;
        if(!f.used||f.debit||f.a!=a||aura!=0||mp!=500||!qualified(f.a,f.t,f.i,true))return false;
        f.debit=true;LAST.put(f.a,a.level().getGameTime());return true;
    }
    public static boolean scoped(){return FRAME.get()!=null;}
    public static boolean spawn(Level l,Entity e,BooleanSupplier original){
        var f=FRAME.get();if(f==null)return original.getAsBoolean();
        if(!f.debit||f.offered!=null||!(e instanceof SolarBeamProjectile p)||p.getClass()!=SolarBeamProjectile.class||l!=f.a.level()
           ||p.getOwner()!=f.a||!payload(p)||!qualified(f.a,f.t,f.i,false)||!direct(p,f.a,f.t))return false;
        f.offered=p;p.setFollowingOwner(false);p.getPersistentData().putBoolean(MARK,true);
        LEASES.put(p,new Scope(f,p));
        boolean accepted=original.getAsBoolean();
        if(!accepted){LEASES.remove(p);p.discard();}
        return accepted;
    }
    private static boolean payload(SolarBeamProjectile p){
        return shape(p.getSkill())&&p.getMode()==0&&p.getRange()==30&&p.getDamage()==20&&p.getSecondaryDamage()==0
          &&p.getExplosionRadius()==0&&p.getMpCost()==500&&p.getApCost()==0&&p.getSize()==1;
    }
    private static boolean direct(SolarBeamProjectile p,Mob a,Mob t){
        var l=(ServerLevel)a.level();var start=p.position();
        double cos=Math.cos(p.getPitch());
        var end=start.add(new Vec3(Math.cos(p.getYaw())*cos,Math.sin(p.getPitch()),Math.sin(p.getYaw())*cos).scale(p.getRange()));
        var candidate=t.getBoundingBox().inflate(.15).clip(start,end);
        return candidate.isPresent()&&DirectVoiceCannon.loaded(l,start,end)&&DirectVoiceCannon.clear(l,a,start,candidate.get());
    }
    public static boolean marked(Entity p){return p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK);}
    public static boolean live(Entity e){
        if(!marked(e))return true;
        if(!(e instanceof SolarBeamProjectile p))return false;
        var f=LEASES.get(p);if(f==null||f.used||e.isRemoved()||e.isPassenger()||e.level().getGameTime()>=f.until
            ||p.isFollowingOwner()||!payload(p)||!p.position().equals(f.origin)||p.getYaw()!=f.yaw||p.getPitch()!=f.pitch)return false;
        Mob a=f.a.get(),t=f.t.get();
        return a!=null&&t!=null&&p.getOwner()==a&&e.level()==a.level()&&qualified(a,t,f.i.get(),false)&&direct(p,a,t);
    }
    public static boolean contact(BeamProjectile p,Entity t){
        if(!marked(p))return true;
        var f=LEASES.get(p);return f!=null&&f.t.get()==t&&live(p);
    }
    public static boolean hit(BeamProjectile p,Entity t,BooleanSupplier original){
        if(!marked(p))return original.getAsBoolean();
        if(!contact(p,t))return false;
        var f=LEASES.get(p);
        // Single synchronous hit. Scope is revoked even if a native protection event rejects it.
        try{return original.getAsBoolean();}finally{f.used=true;}
    }
    static void join(EntityJoinLevelEvent event){
        if(event.loadedFromDisk()&&event.getEntity() instanceof SolarBeamProjectile p&&marked(p))event.setCanceled(true);
    }
}
