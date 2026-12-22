package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** One single-foe release lease for audited native beams, cones and traveling shots. */
public enum SlayerChannels implements AciApi.Adapter {
    INPUT;

    public enum Engine { FORMS_BEAM, GOD_BEAM, GOD_BREATH, SCHOOL_BEAM, SCHOOL_CONE,
        FORMS_SHOT, SCHOOL_SHOT, GOD_SHOT;
        boolean shot(){return this==FORMS_SHOT||this==SCHOOL_SHOT||this==GOD_SHOT;}
    }
    private record Path(Engine engine,String field,String type,boolean beam){}
    private static final Map<String,Path> PATHS=Map.ofEntries(
        Map.entry("blood_devil_vein_ray",new Path(Engine.FORMS_BEAM,"BloodVeinRay","BeamArt",true)),
        Map.entry("holy_devil_gaze",new Path(Engine.FORMS_BEAM,"HolyGaze","BeamArt",true)),
        Map.entry("lightning_god_bellow",new Path(Engine.GOD_BEAM,"LightningBellow","LightningBellow",true)),
        Map.entry("light_god_bellow",new Path(Engine.SCHOOL_BEAM,"LightBellow","LightBellow",true)),
        Map.entry("fire_god_bellow",new Path(Engine.GOD_BREATH,"FireBellow","FireBellow",false)),
        Map.entry("sky_god_bellow",new Path(Engine.GOD_BREATH,"SkyBellow","SkyBellow",false)),
        Map.entry("ice_devil_rage",new Path(Engine.GOD_BREATH,"IceRage","IceRage",false)),
        Map.entry("dark_god_bellow",new Path(Engine.SCHOOL_CONE,"DarkBellow","DarkBellow",false)),
        Map.entry("holy_devil_rage",new Path(Engine.SCHOOL_CONE,"HolyRage","HolyRage",false)),
        Map.entry("crystal_devil_rage",new Path(Engine.SCHOOL_CONE,"CrystalRage","CrystalRage",false)));
    private static final Map<String,Path> SHOTS=Map.of(
        "blood_devil_lance",new Path(Engine.FORMS_SHOT,"BloodLance","ShotArt",false),
        "sand_devil_cannon",new Path(Engine.FORMS_SHOT,"SandCannon","ShotArt",false),
        "gold_devil_coins",new Path(Engine.FORMS_SHOT,"GoldCoins","ShotArt",false),
        "wood_dragon_thorn_volley",new Path(Engine.FORMS_SHOT,"WoodDragonThornVolley","ShotArt",false),
        "light_god_spear",new Path(Engine.SCHOOL_SHOT,"LightSpear","LightSpear",false),
        "holy_devil_lance",new Path(Engine.SCHOOL_SHOT,"HolyLance","HolyLance",false),
        "black_lightning_cannon",new Path(Engine.GOD_SHOT,"LightningCannon","LightningCannon",false));
    private static final Path KAGUTSUCHI=new Path(Engine.GOD_SHOT,"Kagutsuchi","Kagutsuchi",false);
    private static final String KAGUTSUCHI_ID="fire_god_kagutsuchi";
    private record Shape(Path path,double range,int window){}
    private static final class Install {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Binding {
        static final Map<Path,java.lang.reflect.Field> FIELDS=fields();
        private static Map<Path,java.lang.reflect.Field> fields(){
            var result=new HashMap<Path,java.lang.reflect.Field>();
            try{
                var channels=new ArrayList<Path>(PATHS.values());channels.addAll(SHOTS.values());channels.add(KAGUTSUCHI);
                for(var path:channels){
                    var f=NightmareSlayerArtsMagicConfig.class.getField(path.field);
                    if(!f.getType().getName().equals(NightmareSlayerArtsMagicConfig.class.getName()+"$"+path.type))
                        continue;
                    result.put(path,f);
                }
            }catch(ReflectiveOperationException|LinkageError|RuntimeException absent){return Map.of();}
            return Map.copyOf(result);
        }
    }

    public static java.util.Set<String> auditedIds(){return PATHS.keySet();}
    public static java.util.Set<String> shotIds(){return SHOTS.keySet();}
    static boolean enabled(){
        return Settings.enabled && (Settings.slayerChannels||Settings.slayerShots||Settings.scopedQuietWardStrikes) && Settings.nightmaresMagic
            && !Settings.legacyNativeAdapters && Install.MATCH && StockCastOwnership.pinnedPair();
    }
    private static Path path(ManasSkillInstance i){
        ResourceLocation id=i.getSkillId();
        if(id==null||!id.getNamespace().equals("trnightmare")
                || !(i.getSkill() instanceof ArcaneSlayerSpellMagic s)||s.getClass()!=ArcaneSlayerSpellMagic.class
                ||i.getModes()!=1||!id.equals(s.spell().location()))return null;
        return KAGUTSUCHI_ID.equals(id.getPath())?KAGUTSUCHI:PATHS.getOrDefault(id.getPath(),SHOTS.get(id.getPath()));
    }
    static SlayerChannels adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        // Never resolve optional native API for unrelated skills or absent integration.
        return id!=null&&id.getNamespace().equals("trnightmare")
            &&(Settings.slayerChannels&&PATHS.containsKey(id.getPath())||Settings.slayerShots&&SHOTS.containsKey(id.getPath())||Settings.scopedQuietWardStrikes&&KAGUTSUCHI_ID.equals(id.getPath()))
            &&enabled()&&path(i)!=null?INPUT:null;
    }
    private static Shape shape(Mob actor,ManasSkillInstance i){
        if(adapter(i)!=INPUT)return null;
        try {
            var p=path(i);var field=Binding.FIELDS.get(p);if(field==null)return null;
            var s=(ArcaneSlayerSpellMagic)i.getSkill();
            var cfg=field.get(NightmareSlayerArtsMagicConfig.get());var c=field.getType();
            if(cfg==null||cfg.getClass()!=c || !SchoolSlayerArts.canStart(actor,s.spell())
                || ((p.engine==Engine.FORMS_BEAM||p.engine==Engine.FORMS_SHOT) && SlayerForms.art(s.spell())!=cfg))return null;
            double cost=s.getMagiculeCost(actor,i,0);
            if(p.engine.shot())return shotShape(actor,s,i,p,c,cfg,cost);
            double reach=c.getField("length").getDouble(cfg);
            int cd=c.getField("cooldown").getInt(cfg),cast=s.getCastingTime(i,actor);
            float damage=c.getField(p.beam?"damage":"pulseDamage").getFloat(cfg);
            if(!(reach>4&&reach<=32)||!(cost>0&&Double.isFinite(cost))||cd<=0||cast<=0||cast>60
                    || !(damage>0&&Float.isFinite(damage)))return null;
            if(p.beam){
                double radius=c.getField("radius").getDouble(cfg);int duration=c.getField("durationTicks").getInt(cfg);
                return radius>0&&radius<=2&&duration>0&&duration<=40?new Shape(p,reach,duration):null;
            }
            double degrees=c.getField("coneDegrees").getDouble(cfg);
            int interval=c.getField("pulseTicks").getInt(cfg),pulses=c.getField("pulses").getInt(cfg);
            long life=(long)interval*pulses;
            return degrees>0&&degrees<=90&&interval>0&&pulses>0&&life<=80?new Shape(p,reach,(int)life):null;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException absent){return null;}
    }

    private static Shape shotShape(Mob a,ArcaneSlayerSpellMagic skill,ManasSkillInstance i,Path p,Class<?> type,
                                   Object art,double cost)throws ReflectiveOperationException {
        final double reach=type.getField("range").getDouble(art), speed=type.getField("speed").getDouble(art);
        final double hit=type.getField("hitRadius").getDouble(art);
        final float damage=type.getField("damage").getFloat(art);
        final int charge=skill.getCastingTime(i,a);
        if(!(reach>4&&reach<=64)||!(speed>=.5&&speed<=8)||!(hit>0&&hit<=2)||!(damage>0&&Float.isFinite(damage))
                ||!(cost>0&&Double.isFinite(cost))||charge<0||charge>60||type.getField("cooldown").getInt(art)<=0)
            return null;
        if(p.engine==Engine.FORMS_SHOT){
            int count=type.getField("shots").getInt(art);
            double fan=type.getField("fanDegrees").getDouble(art);
            if(count<1||count>7||!(fan>=0&&fan<=30)||type.getField("pullRadius").getDouble(art)!=0
                    ||type.getField("pull").getDouble(art)!=0)return null;
        }
        if(p==KAGUTSUCHI){
            if(cost!=18000||charge!=20||reach!=40||speed!=1.2||hit!=1.2||damage!=260
                ||type.getField("cooldown").getInt(art)!=14||type.getField("blastRadius").getDouble(art)!=6
                ||type.getField("blastDamage").getFloat(art)!=100||type.getField("burnSeconds").getFloat(art)!=6
                ||type.getField("knockback").getDouble(art)!=.8||!SlayerQuietWards.clear(skill.spell().element())
                ||!(a.level() instanceof ServerLevel l)||l.getNearestPlayer(a,40)!=null
                ||StockCastOwnership.blocksAci(a))return null;
            return new Shape(p,reach,(int)Math.ceil(reach/speed)+3);
        }
        if(p.engine!=Engine.SCHOOL_SHOT){
            double splash=type.getField("blastRadius").getDouble(art);
            float splashDamage=type.getField("blastDamage").getFloat(art);
            if(!(splash>=0&&splash<=5&&Float.isFinite(splashDamage)&&splashDamage>=0))return null;
        }
        return new Shape(p,reach,(int)Math.ceil(reach/speed)+3);
    }

    private static boolean living(Mob actor,LivingEntity target,ManasSkillInstance i){
        return target instanceof Zombie z && target.getClass()==Zombie.class && !z.isBaby() && !z.isNoAi()
            && actor.getClass()==GoblinEntity.class && actor.level() instanceof ServerLevel l
            && l.getServer().isSameThread() && z.level()==l && actor.getTarget()==z && z.getTarget()==actor
            && z.isAlive()&&!z.isRemoved()&&!z.isInvulnerable()&&z.onGround()&&actor.onGround()
            && !z.isInWaterOrBubble()&&!z.isInLava()&&!actor.isInWaterOrBubble()&&!actor.isInLava()
            && Math.abs(actor.getY()-z.getY())<=.75 && !i.isTemporarySkill()&&!i.shouldRemove()
            && NativeOwnership.confirmedUnowned(actor)&&NativeOwnership.confirmedUnowned(z)
            && VerifiedLanes.extendedActor(actor,i);
    }
    private static boolean busy(Mob a){
        Long until=NATIVE_ACTIVE.get(a);
        return until!=null&&a.level().getGameTime()<=until;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)!=INPUT||busy(a)||!living(a,a.getTarget(),i))return false;
        var t=a.getTarget();var shape=shape(a,i);if(shape==null)return false;
        double ds=a.distanceToSqr(t);
        return ds>16&&ds<=shape.range*shape.range && a.level().getEntitiesOfClass(LivingEntity.class,
            a.getBoundingBox().minmax(t.getBoundingBox()).inflate(2),e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 67;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){var s=shape(a,i);return s==null?0:s.range;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public LivingEntity select(Mob a,ManasSkillInstance i){
        double r=range(a,i);return r>0&&candidate(a,i)?DragonSlayerKit.lookTarget(a,r):null;
    }

    private static final Map<Mob,Long> NATIVE_ACTIVE=new WeakHashMap<>();
    private static final ThreadLocal<Launch> ACTIVE=new ThreadLocal<>();
    private static final List<Lease> LEASES=new ArrayList<>();
    private static final class Launch {
        final Mob caster;final LivingEntity foe;final ManasSkillInstance skill;final Shape shape;
        boolean committed;
        Launch(Mob a,LivingEntity t,ManasSkillInstance i,Shape s){caster=a;foe=t;skill=i;shape=s;}
    }
    private static final class Lease {
        final WeakReference<Object> key;final WeakReference<Mob> owner;
        final WeakReference<LivingEntity> target;final WeakReference<ManasSkillInstance> skill;
        final long ends;final UUID ownerId;final Engine engine;
        final boolean kagutsuchi;
        boolean revoked, terminalHit;
        Lease(Object k,Launch l,Engine e,long now){
            key=new WeakReference<>(k);owner=new WeakReference<>(l.caster);target=new WeakReference<>(l.foe);
            skill=new WeakReference<>(l.skill);ends=now+l.shape.window+2;ownerId=Combat.owner(l.caster);engine=e;kagutsuchi=l.shape.path==KAGUTSUCHI;
        }
        boolean allowed(LivingEntity t,Mob a,ManasSkillInstance i){
            return a!=null&&t!=null&&i!=null&&adapter(i)==INPUT&&Objects.equals(Combat.owner(a),ownerId)
                && living(a,t,i)&&a.distanceToSqr(t)<=144&&(!kagutsuchi||shape(a,i)!=null)
                &&SkillAPI.getSkillsFrom(a).getSkill(i.getSkillId()).orElse(null)==i
                &&a.level().getGameTime()<=ends;
        }
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,Runnable stock){
        if(ACTIVE.get()!=null||INPUT.select(a,i)!=t)return false;
        var shape=shape(a,i);if(shape==null)return false;
        var l=new Launch(a,t,i,shape);ACTIVE.set(l);
        try{stock.run();return l.committed&&i.onCoolDown(0);}
        finally{ACTIVE.remove();}
    }
    public static boolean debit(LivingEntity caster,ManasSkillInstance i,int m,BooleanSupplier nativeDebit){
        var l=ACTIVE.get();
        if(l==null||l.caster!=caster||l.skill!=i||m!=0)return nativeDebit.getAsBoolean();
        return l.committed||INPUT.select(l.caster,i)!=l.foe||nativeDebit.getAsBoolean();
    }
    public static void track(Object key,LivingEntity actor,ManasSkillInstance i,int mode,Engine engine){
        if(!(actor instanceof Mob a)||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
                || !l.getServer().isSameThread()||!enabled()||engine.shot()&&!Settings.slayerShots&&!(engine==Engine.GOD_SHOT&&Settings.scopedQuietWardStrikes))return;
        var active=ACTIVE.get();long now=l.getGameTime();
        // Tracks occupancy only, not control of stock casts. A separately requested stock beam
        // may replace our beam according to native behavior; ACI does not replace an observed one.
        var current=shape(a,i);
        NATIVE_ACTIVE.put(a,now+(current==null?82:current.window+2));
        if(active==null||active.caster!=a||active.skill!=i||mode!=0||key==null){
            LEASES.removeIf(q->q.key.get()==null);
            for(var q:LEASES)if(q.owner.get()==a)q.revoked=true;
            return;
        }
        if(active.committed||active.shape.path.engine!=engine)throw new Combat.InputDeclined();
        LEASES.removeIf(q->q.key.get()==null);
        LEASES.add(new Lease(key,active,engine,now));active.committed=true;
    }
    // Audited Forms shots have no pull. If a live config edit introduces pull after
    // release, fail closed for our shot instead of applying an unqualified radius.
    public static boolean noPull(Object key){
        for(var lease:LEASES)if(lease.key.get()==key&&key!=null&&lease.engine==Engine.FORMS_SHOT)return true;
        return false;
    }
    private static Lease kagutsuchi(Object key){
        if(key==null)return null;
        for(var lease:LEASES)if(lease.kagutsuchi&&lease.key.get()==key)return lease;
        return null;
    }
    public static boolean kagutsuchiHit(SlayerArts.Striker k,LivingEntity t,float damage,boolean direct,BooleanSupplier stock){
        var q=kagutsuchi(k);if(q==null)return stock.getAsBoolean();
        if(q.revoked||q.terminalHit||t!=q.target.get()||damage!=(direct?260:100)||!q.allowed(t,q.owner.get(),q.skill.get()))return false;
        q.terminalHit=true;return stock.getAsBoolean();
    }
    public static boolean kagutsuchiEffect(Object key,LivingEntity t){
        var q=kagutsuchi(key);
        return q==null||!q.revoked&&q.terminalHit&&t==q.target.get()&&q.allowed(t,q.owner.get(),q.skill.get());
    }
    public static boolean quietWardHit(SlayerArts.Striker k,LivingEntity t){
        var q=kagutsuchi(k);
        return q==null||kagutsuchiEffect(k,t)&&SlayerQuietWards.clear(k.element());
    }
    public static List<LivingEntity> restrict(Object key,List<LivingEntity> nativeTargets,Engine engine){
        if(key==null)return nativeTargets;
        for(var scope:LEASES){
            if(scope.key.get()!=key)continue;
            if(scope.revoked||scope.engine!=engine)return List.of();
            var t=scope.target.get();
            if(!scope.allowed(t,scope.owner.get(),scope.skill.get())){scope.revoked=true;return List.of();}
            return nativeTargets.contains(t)?List.of(t):List.of();
        }
        return nativeTargets;
    }
}
