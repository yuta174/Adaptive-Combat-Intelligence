package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUniqueSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Stock Imaginator mode 2: one successful native first species observation, not a copy or synthetic KP. */
public final class ScopedImaginatorAnalysis {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.unique.ImaginatorSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:imaginator"),
        SPECIES=ResourceLocation.parse("tensura:dwarf");
    private static final String TYPES="imaginator_analyzed_types", KP="imaginator_kp", SKILLS="imaginator_analyzed";
    private static final int MODE=2,CD=20;
    private static final double MP=1000D,RANGE=20D;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final BladeTigerEntity a;final DwarfEntity t;final ManasSkillInstance i;final NativeSlot slot;
        AbilitySlot s;CompoundTag carrier;ListTag types;boolean pressing,entered,ray,paid,cooldown,typed,kp,recorded,mastery;
        Frame(BladeTigerEntity a,DwarfEntity t,ManasSkillInstance i,NativeSlot slot){this.a=a;this.t=t;this.i=i;this.slot=slot;}
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedImaginatorAnalysis&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean config(){
        var root=(NightmareUniqueSkillConfig)ConfigRegistry.getConfig(NightmareUniqueSkillConfig.class);
        var c=root==null||root.Imaginator==null?new NightmareUniqueSkillConfig.Imaginator():root.Imaginator;
        return c.analyzeGrantsKp&&c.analyzeRange==RANGE&&c.analyzeCooldown==CD&&c.analyzeMpCost==MP
            &&c.analyzeMinChance==.1D&&c.analyzeKpDipInterval==5&&c.analyzeKpDipMultiplier==.5D
            &&c.analyzeIntrinsicKp==5&&c.analyzeCommonKp==10&&c.analyzeExtraKp==20&&c.analyzeUniqueKp==50
            &&c.potencyPerKp==.01D&&c.maxPotency==3D&&c.steelArmorPerKp==.5D&&c.steelReductionPerKp==.5D;
    }
    private static boolean actorHas(BladeTigerEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=5||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill k)||i.shouldRemove()||i.isToggled()||i.isTemporarySkill()||i.isSubInstance()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||!k.canLearnSkill(i,a)||k.getMagiculeCost(a,i,MODE)!=MP||k.getAuraCost(a,i,MODE)!=0D)return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean hasAttributeRoom(BladeTigerEntity a,DwarfEntity t){
        // This real stronger attacker branch is exactly the guaranteed native chance; do not replace its random roll.
        double mine=EnergyHelper.getMaxEP(a),theirs=EnergyHelper.getMaxEP(t);
        return Double.isFinite(mine)&&Double.isFinite(theirs)&&mine>0D&&theirs>0D&&theirs<=mine;
    }
    private static boolean scene(BladeTigerEntity a,DwarfEntity t,ManasSkillInstance i){
        return enabled()&&a.getClass()==BladeTigerEntity.class&&t.getClass()==DwarfEntity.class
            &&a.level() instanceof ServerLevel l&&l.getServer().isSameThread()&&t.level()==l
            &&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&SPECIES.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()))&&a.getTarget()==t&&t.getTarget()==a
            &&a.canAttack(t)&&t.canAttack(a)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=RANGE*RANGE
            &&!a.isTame()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isSleeping()&&!a.isUsingItem()&&!a.hasInfiniteMaterials()
            &&!Combat.operatorDisabled(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&actorHas(a,i)&&SkillAPI.getSkillsFrom(t)!=null&&hasAttributeRoom(a,t)&&config();
    }
    private static boolean fresh(ManasSkillInstance i){
        var tag=i.getTag();return tag==null||!tag.contains(TYPES)&&!tag.contains(KP)&&!tag.contains(SKILLS);
    }
    private static boolean naturalRay(BladeTigerEntity a,DwarfEntity t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();var end=eye.add(a.getViewVector(1F).scale(RANGE));
        if(!Double.isFinite(eye.x)||!Double.isFinite(eye.y)||!Double.isFinite(eye.z)
            ||!Double.isFinite(end.x)||!Double.isFinite(end.y)||!Double.isFinite(end.z))return false;
        var b=new net.minecraft.world.phys.AABB(eye,end).inflate(1D);
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            &&ObjectSelectionHelper.getTargetingEntity(a,RANGE,false)==t;
    }
    private static boolean actualSlot(Frame f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.slot.preset()||f.s==null)return false;
        var slots=s.getAbilitySlots(f.slot.preset());
        return f.slot.index()<slots.size()&&slots.get(f.slot.index())==f.s
            &&s.isAbilityInActivePreset(f.slot.index(),f.i.getSkill(),MODE);
    }
    private static boolean live(Frame f){
        return f.pressing&&scene(f.a,f.t,f.i)&&actualSlot(f)&&naturalRay(f.a,f.t);
    }
    static void damage(LivingDamageEvent.Post e){
        if(ACTIVE.get()!=null||!enabled()||!(e.getEntity() instanceof BladeTigerEntity a)
            ||a.getClass()!=BladeTigerEntity.class||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F)return;
        var source=e.getSource();
        if(!(source.getEntity() instanceof DwarfEntity t)||source.getDirectEntity()!=t||!source.is(DamageTypes.MOB_ATTACK))return;
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!scene(a,t,i)||!fresh(i)||i.onCoolDown(MODE)||!naturalRay(a,t))return;
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<MP)return;
        var slot=NativeSlot.choose(a,i,MODE,true);
        if(slot==null||!slot.temporary())return;
        var f=new Frame(a,t,i,slot);
        ACTIVE.set(f);
        try{
            slot.perform(a,i,MODE,()->{
                var storage=TensuraStorages.getAbilityFrom(a);
                f.s=storage.getAbilitySlots(slot.preset()).get(slot.index());
                if(!scene(a,t,i)||!actualSlot(f)||!naturalRay(a,t)||!fresh(i)||i.onCoolDown(MODE))return false;
                var request=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(request,a,slot.index(),MODE).isFalse()
                    ||request.get()!=i||!scene(a,t,i)||!actualSlot(f)||!naturalRay(a,t)||!fresh(i)||i.onCoolDown(MODE))return false;
                f.pressing=true;
                try{i.onPressed(a,slot.index(),MODE);}
                finally{f.pressing=false;}
                return f.paid&&f.cooldown&&f.kp&&f.recorded&&f.mastery;
            });
        }finally{ACTIVE.remove();}
    }
    private static Frame frame(LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.a==a&&f.pressing?f:null;
    }
    public static boolean nativePress(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);if(f==null)return true;
        if(f.entered||i!=f.i||key!=f.slot.index()||mode!=MODE||!live(f)||!fresh(i))return false;
        f.entered=true;return true;
    }
    public static LivingEntity target(LivingEntity a,double range,boolean broaden,Supplier<LivingEntity> nativeRay){
        var f=frame(a);if(f==null)return nativeRay.get();
        if(!f.entered||f.ray||range!=RANGE||broaden||!live(f)||!fresh(f.i))return null;
        LivingEntity t=nativeRay.get();
        f.ray=t==f.t&&live(f);
        return f.ray?t:null;
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeBill){
        var f=frame(a);if(f==null)return nativeBill.getAsBoolean();
        if(i!=f.i||mode!=MODE||!f.ray||f.paid||!live(f)||!fresh(i)||i.onCoolDown(MODE))return true;
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<MP||!Double.isFinite(ep.getAura()))return true;
        double mp=ep.getMagicule(),ap=ep.getAura();
        boolean declined=nativeBill.getAsBoolean();
        f.paid=!declined&&ep==TensuraStorages.getExistenceFrom(a)&&ep.getMagicule()==mp-MP&&ep.getAura()==ap
            &&live(f)&&fresh(i);
        return !f.paid;
    }
    public static void cooldown(LivingEntity a,ManasSkillInstance i,int seconds,int mode,Runnable nativeWrite){
        var f=frame(a);if(f==null){nativeWrite.run();return;}
        if(i!=f.i||mode!=MODE||seconds!=CD||!f.paid||f.cooldown||!live(f)||i.onCoolDown(MODE))return;
        nativeWrite.run();f.cooldown=i.getCoolDown(MODE)==CD;
    }
    public static int species(LivingEntity a,ManasSkillInstance i,ResourceLocation species,IntSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsInt();
        if(i!=f.i||!SPECIES.equals(species)||!f.paid||!f.cooldown||f.typed||!live(f)||!fresh(i))return 0;
        int result=stock.getAsInt();var tag=i.getTag();
        if(result!=1||tag==null||!(tag.get(TYPES) instanceof ListTag types)||types.size()!=1
            ||!SPECIES.toString().equals(types.getString(0)))return 0;
        f.carrier=tag;f.types=types;f.typed=true;return result;
    }
    private static boolean ownsType(Frame f){
        return f.typed&&f.i.getTag()==f.carrier&&f.carrier.get(TYPES)==f.types&&f.types.size()==1
            &&SPECIES.toString().equals(f.types.getString(0));
    }
    public static void points(ManasSkillInstance i,LivingEntity a,int n,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(i!=f.i||n!=1||f.kp||!ownsType(f)||!live(f)||f.carrier.contains(KP))return;
        stock.run();f.kp=f.carrier.contains(KP,Tag.TAG_INT)&&f.carrier.getInt(KP)==1&&ownsType(f);
    }
    public static int entries(LivingEntity a,ManasSkillInstance i,List<?> records,IntSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsInt();
        if(i!=f.i||!f.kp||!ownsType(f)||f.carrier.getInt(KP)!=1||f.recorded||!live(f)
            ||!records.isEmpty()||f.carrier.contains(SKILLS))return 0;
        int n=stock.getAsInt();
        f.recorded=n==0&&f.carrier.get(SKILLS) instanceof ListTag list&&list.isEmpty()&&ownsType(f);
        return n;
    }
    public static void mastery(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(i!=f.i||!f.recorded||f.mastery||!ownsType(f)||!live(f)||f.carrier.getInt(KP)!=1)return;
        f.mastery=true;stock.run();
    }
    public static boolean particles(LivingEntity a,Entity recipient){
        var f=frame(a);
        return f==null||recipient==f.t&&f.mastery&&f.recorded&&ownsType(f)&&live(f);
    }
    private ScopedImaginatorAnalysis(){}
}
