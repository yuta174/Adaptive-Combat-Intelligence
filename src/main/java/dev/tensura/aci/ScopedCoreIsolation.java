package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.AquaFrogEntity;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.CommonSkills;
import io.github.manasmods.tensura.registry.skill.UniqueSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** One genuine learned core Isolation, from the exact wild frog's currently resident native venom. */
public final class ScopedCoreIsolation implements AciApi.Adapter{
    public interface Woven{}
    public static final String TYPE="io.github.manasmods.tensura.ability.skill.unique.GluttonySkill";
    public static final String HUNTER="io.github.manasmods.tensura.ability.skill.unique.PredatorSkill";
    static final ScopedCoreIsolation INPUT=new ScopedCoreIsolation(3);
    private static final ScopedCoreIsolation PREDATOR=new ScopedCoreIsolation(4);
    private static final ResourceLocation HUNTER_ID=ResourceLocation.parse("tensura:predator");
    private final int inputMode;
    private static int modeOf(ManasSkillInstance i){return HUNTER_ID.equals(i.getSkillId())?PREDATOR.inputMode:INPUT.inputMode;}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:gluttony");
    private static final int AMP=2, CD=5;
    private static final double QUOTE=200D, FEE=600D;
    private static final ThreadLocal<Flow> ACTIVE=new ThreadLocal<>();
    private static final class Pins{
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Flow{
        final Mob a,foe;final ManasSkillInstance i;final ServerLevel w;final MobEffectInstance poison;
        final IExistence ep;final AbilitySlot source,slot;final int key, preset, duration;
        final double mp,ap;
        boolean entered,selected,nativePress,rayed,askingBill,attempted,paid,askedRemove,removing,removed,cooled;
        int removeDepth;
        Flow(Mob a,Mob foe,ManasSkillInstance i,MobEffectInstance poison,int key,AbilitySlot slot){
            this.a=a;this.foe=foe;this.i=i;this.poison=poison;this.key=key;this.slot=slot;
            w=(ServerLevel)a.level();ep=TensuraStorages.getExistenceFrom(a);mp=ep.getMagicule();ap=ep.getAura();
            source=((TensuraMobEffectInstance)poison).tensura$getSourceAbility();duration=poison.getDuration();
            preset=TensuraStorages.getAbilityFrom(a).getActivePreset();
        }
    }
    private ScopedCoreIsolation(int mode){inputMode=mode;}
    static ScopedCoreIsolation adapter(ManasSkillInstance i){
        if(i!=null&&HUNTER_ID.equals(i.getSkillId()))
            return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedPredatorIsolation&&!Settings.legacyNativeAdapters&&
                i.getModes()==5&&i.getSkill() instanceof Woven&&HUNTER.equals(i.getSkill().getClass().getName())&&
                i.getSkill()==UniqueSkills.PREDATOR.get()&&Pins.EXACT?PREDATOR:null;
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedCoreIsolation&&!Settings.legacyNativeAdapters
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==7&&i.getSkill() instanceof Woven&&i.getSkill()==UniqueSkills.GLUTTONY.get()
            &&TYPE.equals(i.getSkill().getClass().getName())&&Pins.EXACT?INPUT:null;
    }
    private static Holder<MobEffect> kind(){return TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON);}
    private static boolean learned(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||i.shouldRemove()||i.isSubInstance()||i.isTemporarySkill()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||i.getTag()!=null&&(i.getTag().getInt("Mist")!=0||i.getTag().contains("Mist",net.minecraft.nbt.Tag.TAG_COMPOUND)))return false;
        var b=SkillAPI.getSkillsFrom(a);var c=ConfigRegistry.getConfig(UniqueSkillConfig.class);var x=c==null?null:c.Gluttony;
        if(HUNTER_ID.equals(i.getSkillId())){
            var q=c==null?null:c.Predator;
            return q!=null&&q.magiculeCostIsolation==QUOTE&&q.isolationCooldown==CD&&i.getParentSkill()==null&&
                b!=null&&b.getOwner()==a&&b==i.getOwningStorage()&&b.getSkill(HUNTER_ID).orElse(null)==i&&
                b.getSkill(ID).isEmpty()&&i.canInteractSkill(a)&&!a.hasInfiniteMaterials()&&
                UniqueSkills.PREDATOR.get().getMagiculeCost(a,i,PREDATOR.inputMode)==QUOTE&&
                UniqueSkills.PREDATOR.get().getAuraCost(a,i,PREDATOR.inputMode)==0D;
        }
        return b!=null&&b.getSkill(ID).orElse(null)==i&&i.canInteractSkill(a)&&x!=null&&x.magiculeCostIsolation==QUOTE&&x.isolationCooldown==CD;
    }
    private static boolean scene(Mob a,Mob t,ManasSkillInstance i){
        if(a.getClass()!=OrcLordEntity.class||t==null||t.getClass()!=AquaFrogEntity.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||a.level()!=t.level()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isUsingItem()||a.isSleeping()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isShiftKeyDown()||!a.getMainHandItem().isEmpty()
            ||a.distanceToSqr(t)<31D||a.distanceToSqr(t)>196D||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!learned(a,i))return false;
        if(HUNTER_ID.equals(i.getSkillId())&&(SpellcraftPriority.blocks(a)||StockCastOwnership.blocksAci(t)||
                !a.hasLineOfSight(t)||a.isInvulnerable()||t.isInvulnerable()))return false;
        var v=a.getEyePosition();var b=a.getBoundingBox().expandTowards(a.getViewVector(1F).scale(5D)).inflate(1D);
        return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z)&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static MobEffectInstance venom(Mob a,Mob t){
        var e=a.getEffect(kind());
        if(e==null||e.getAmplifier()!=AMP||e.getDuration()<20||e.getDuration()>200||!e.isAmbient()||e.isVisible()||!e.showIcon()
            ||!(e instanceof ScopedNightmareHybridStatus.EffectBridge b)||b.aci$foreignHidden()!=null
            ||!(e instanceof TensuraMobEffectInstance d)||!t.getUUID().equals(d.tensura$getSource()))return null;
        var s=d.tensura$getSourceAbility();return s!=null&&s.getSkill()==CommonSkills.POISON.get()&&s.getMode()==0?e:null;
    }
    private static boolean noSeverance(Mob a){
        var data=TensuraStorages.getEffectFrom(a);return data!=null&&data.getSeveranceAmount()==0F;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!scene(a,t,i)||i.onCoolDown(modeOf(i))||!i.canActivateSkill(a,modeOf(i))||!noSeverance(a)
            ||venom(a,t)==null||ObjectSelectionHelper.getTargetingEntity(a,5D,false)!=null)return false;
        var ep=TensuraStorages.getExistenceFrom(a);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=FEE&&Double.isFinite(ep.getAura())&&ep.getAura()>=0D;
    }
    @Override public AciApi.Role role(){return AciApi.Role.BUFF;}
    @Override public int mode(){return inputMode;}
    @Override public boolean pressed(){return true;}
    @Override public boolean selfOnly(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 1D;}
    @Override public double priority(){return 96D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double nativeQuote){return FEE;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return adapter(i)==this&&t==a&&candidate(a,i);}
    private static AbilitySlot slot(Mob a,ManasSkillInstance i,int preset,int key){
        var s=TensuraStorages.getAbilityFrom(a);var holds=SkillAPI.getSkillsFrom(a);
        if(s==null||s.getActivePreset()!=preset||holds==null||!holds.getHeldSkills().isEmpty()||!s.isAbilityInActivePreset(key,i.getSkill(),modeOf(i)))return null;
        var l=s.getAbilitySlots(preset);return key>=0&&key<l.size()?l.get(key):null;
    }
    private static boolean live(Flow f,boolean poison){
        return f.a.level()==f.w&&scene(f.a,f.foe,f.i)&&slot(f.a,f.i,f.preset,f.key)==f.slot&&noSeverance(f.a)
            &&TensuraStorages.getExistenceFrom(f.a)==f.ep&&(poison
                ?venom(f.a,f.foe)==f.poison&&f.poison.getDuration()==f.duration&&((TensuraMobEffectInstance)f.poison).tensura$getSourceAbility()==f.source
                :f.a.getEffect(kind())==null);
    }
    static boolean press(Mob a,LivingEntity selected,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||selected!=a||!candidate(a,i)||!(a.getTarget() instanceof Mob t))return false;
        var s=TensuraStorages.getAbilityFrom(a);if(s==null)return false;
        var k=slot(a,i,s.getActivePreset(),key);var poison=venom(a,t);if(k==null||poison==null)return false;
        var f=new Flow(a,t,i,poison,key,k);ACTIVE.set(f);
        try{return stock.getAsBoolean()&&f.selected&&f.nativePress&&f.rayed&&f.paid&&f.removed&&f.cooled
            &&live(f,false)&&f.i.getCoolDown(modeOf(f.i))==CD;}
        catch(Declined refused){return false;}finally{ACTIVE.remove();}
    }
    private static Flow scope(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean store(ManasSkillInstance i,LivingEntity a,int key,int mode,BooleanSupplier stock){
        var f=scope(a);if(f==null)return stock.getAsBoolean();
        if(f.entered||f.i!=i||f.key!=key||mode!=modeOf(f.i)||!live(f,true))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static Object chosen(ManasSkillInstance ask,LivingEntity a,Object actual){
        var f=scope(a);if(f==null)return actual;
        if(!f.entered||f.selected||f.i!=ask||actual!=ask||!live(f,true))throw new Declined();
        f.selected=true;return actual;
    }
    public static boolean omit(LivingEntity a,ManasSkill i,int mode){
        var f=scope(a);return f!=null&&f.i.getSkill()==i&&mode==modeOf(f.i)&&f.selected&&f.nativePress;
    }
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=scope(a);if(f==null){stock.run();return;}
        if(!f.selected||f.nativePress||f.i!=i||f.key!=key||mode!=modeOf(f.i)||!live(f,true))throw new Declined();
        f.nativePress=true;stock.run();
    }
    public static LivingEntity ray(LivingEntity a,double range,boolean bo,Supplier<LivingEntity> stock){
        var f=scope(a);if(f==null)return stock.get();
        if(!f.nativePress||f.rayed||range!=5D||bo||!live(f,true)||stock.get()!=null)throw new Declined();
        f.rayed=true;return null;
    }
    public static boolean helper(LivingEntity t,double cost,Predicate<Holder<MobEffect>> p,
                                 Function<Predicate<Holder<MobEffect>>,Boolean> stock){
        var f=scope(t);if(f==null)return stock.apply(p);
        if(!f.rayed||f.askingBill||cost!=QUOTE||!live(f,true)||f.ep.getMagicule()!=f.mp||f.ep.getAura()!=f.ap)throw new Declined();
        f.askingBill=true;
        try{return stock.apply(h->h.equals(kind())&&live(f,true)&&p.test(h))&&f.paid&&f.removed&&live(f,false);}
        finally{f.askingBill=false;}
    }
    public static boolean debit(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=scope(a);if(f==null||!f.askingBill||f.removing)return stock.getAsBoolean();
        if(f.attempted||ap!=0D||mp!=FEE||!live(f,true)||f.ep.getMagicule()!=f.mp||f.ep.getAura()!=f.ap)return true;
        f.attempted=true;
        f.paid=!stock.getAsBoolean()&&f.ep==TensuraStorages.getExistenceFrom(a)&&f.ep.getMagicule()==f.mp-FEE&&f.ep.getAura()==f.ap;
        return !f.paid;
    }
    public static boolean callRemove(LivingEntity a,Holder<MobEffect> h,BooleanSupplier stock){
        var f=scope(a);if(f==null||!f.askingBill||f.removing)return stock.getAsBoolean();
        if(f.askedRemove||!f.paid||!h.equals(kind())||!live(f,true))return false;
        f.askedRemove=true;f.removing=true;
        try{return stock.getAsBoolean()&&f.removed;}finally{f.removing=false;}
    }
    public static boolean removalEntry(LivingEntity a,Holder<MobEffect> h,BooleanSupplier stock){
        var f=scope(a);if(f==null||!f.removing||!h.equals(kind()))return stock.getAsBoolean();
        ++f.removeDepth;try{return stock.getAsBoolean();}finally{--f.removeDepth;}
    }
    public static MobEffectInstance removalCommit(LivingEntity a,Holder<MobEffect> h,Supplier<MobEffectInstance> stock){
        var f=scope(a);if(f==null||!f.removing||!h.equals(kind())||f.removeDepth!=1)return stock.get();
        if(f.removed||!live(f,true))return null;
        var e=stock.get();f.removed=e==f.poison;return e;
    }
    public static void cooldown(ManasSkillInstance i,int time,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.i!=i){stock.run();return;}
        if(f.cooled||time!=CD||mode!=modeOf(f.i)||!f.removed||!f.paid||!live(f,false))throw new Declined();
        stock.run();f.cooled=i.getCoolDown(modeOf(i))==CD;
    }
}

