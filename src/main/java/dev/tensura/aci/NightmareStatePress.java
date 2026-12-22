package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.battlewill.BattlewillHelper;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.HachimanCore;
import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import dev.tensura.aci.mixin.NightmareSheatheBanks;
import dev.tensura.aci.mixin.NightmareStyleInvoker;
import com.github.hvnbael.trnightmare.ability.battlewill.FightingStylesSkill;
import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import io.github.manasmods.tensura.enchantment.TensuraEnchantmentHelper;
import io.github.manasmods.tensura.enchantment.TensuraEnchantments;
import io.github.manasmods.tensura.storage.Alignment;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** ACI only supplies the original pressed input; each accepted route reads a provider-owned result. */
public enum NightmareStatePress implements AciApi.Adapter {
    MOTION("world_map","ultimate.WorldMapSkill",0,6),
    MASS("mass_teleportation","magic.merlin.MassTeleportationMagic",0,1),
    PROJECTION("merlin_projection","magic.merlin.ProjectionMagic",0,1),
    ZEHIRETE("zehirete","ultimate.ZehireteSkill",2,3),
    SHEATHE("hachiman_sheathe","ultimate.hachiman.HachimanSheatheSkill",0,1),
    FORTRESS("fighting_styles","battlewill.FightingStylesSkill",0,3),
    HAMMER("gravity_hammer","battlewill.GravityHammerSkill",0,1),
    ENGRAVE("astraea","ultimate.AstraeaSkill",2,3),
    DUEL("hachiman","ultimate.hachiman.HachimanSkill",1,2),
    ALIGN("holy_demonic_inversion","extra.HolyDemonicInversionSkill",0,2),
    SCALE("size_condense","intrinsic.SizeCondenseSkill",0,2);

    public interface Woven {}
    final ResourceLocation id;
    final String type;
    final int mode,modes;
    NightmareStatePress(String path,String type,int mode,int modes){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);
        this.type="com.github.hvnbael.trnightmare.ability."+(type.startsWith("battlewill.")||type.startsWith("magic.")?type:"skill."+type);
        this.mode=mode;this.modes=modes;
    }
    static NightmareStatePress adapter(ManasSkillInstance i){
        if(!Settings.nightmareStatePress||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            i==null||!(i.getSkill() instanceof Woven))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName())&&i.getModes()==r.modes)return r;
        return null;
    }
    private static boolean combat(Mob a,LivingEntity enemy){
        if(!(enemy instanceof Mob t)||a.getTarget()!=t||t.getTarget()!=a||a==t||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.isPassenger()||a.isVehicle()||a.isAlliedTo(t)||t.isAlliedTo(a)||a.distanceToSqr(t)>100||!a.hasLineOfSight(t)
            ||!Combat.ordinaryMovementMob(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||StockCastOwnership.blocksAci(a)||SpellcraftPriority.blocks(a)||!Combat.eligibleBaseDelayedAttack(a,t))return false;
        return w.players().stream().noneMatch(p->p.distanceToSqr(a)<4096||p.distanceToSqr(t)<4096);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&r.ready(a,a.getTarget(),i);
    }
    private boolean ready(Mob a,LivingEntity enemy,ManasSkillInstance i){
        if(adapter(i)!=this||!combat(a,enemy)||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||
             i.shouldRemove()||i.isToggled()||i.onCoolDown(mode)||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill k))return false;
        var bag=SkillAPI.getSkillsFrom(a);var ep=TensuraStorages.getExistenceFrom(a);
        if(bag==null||bag.getOwner()!=a||bag.getSkill(id).orElse(null)!=i||!bag.getHeldSkills().isEmpty()||ep==null)return false;
        double aura=k.getAuraCost(a,i,mode),mp=k.getMagiculeCost(a,i,mode);
        if(!Double.isFinite(aura)||!Double.isFinite(mp)||mp<0||aura<0||!Double.isFinite(ep.getAura())||!Double.isFinite(ep.getMagicule())
             ||ep.getAura()<aura||ep.getMagicule()<mp||!i.canActivateSkill(a,mode))return false;
        return hasInput(a,enemy,i);
    }
    private boolean hasInput(Mob a,LivingEntity enemy,ManasSkillInstance i){
        return switch(this){
            case ALIGN -> TensuraStorages.getExistenceFrom(a).getAlignment()==Alignment.MAJIN
                &&TensuraStorages.getExistenceFrom(enemy)!=null&&TensuraStorages.getExistenceFrom(enemy).getAlignment()==Alignment.MAJIN;
            case SCALE -> {
                var att=a.getAttribute(Attributes.SCALE);
                // Normal input asks the provider for scale 1, not 0.75 (which requires sneaking).
                yield att!=null&&att.getValue()>1.05&&att.getModifier(id)==null&&
                    (i.getTag()==null||!i.getTag().contains("SizeCondenseScale"));
            }
            case DUEL -> NativeOps.canDuel(a,enemy);
            case ENGRAVE -> NativeOps.canEngrave(a);
            case MOTION -> NightmareSpatialInput.motion(a,enemy)!=null;
            case MASS -> NightmareSpatialInput.mass(a,enemy,i);
            case PROJECTION -> NightmareSpatialInput.projection(a,enemy);
            case ZEHIRETE -> NativeOps.bareWeapon(a)&&NativeOps.holyLevel(a)==0;
            case SHEATHE -> NativeOps.sheatheReady(a,enemy);
            case HAMMER -> NativeOps.hammerReady(a,enemy,i);
            case FORTRESS -> NativeOps.fortressReady(a,i);
        };
    }
    public interface BankEntry { double aci$pending(); long aci$last(); }
    private static final String STYLE_LEASE="tensura_aci:fortress_press_lease";
    private static final class NativeOps {
        static boolean bareWeapon(Mob a){
            var item=a.getMainHandItem();
            return !item.isEmpty()&&item.getCount()==1&&item.is(ItemTags.SHARP_WEAPON_ENCHANTABLE)&&EnchantmentHelper.getEnchantmentsForCrafting(item).isEmpty();
        }
        static Map<UUID,?> bank(Mob a){return NightmareSheatheBanks.aci$banks().get(a.getUUID());}
        static boolean sheatheReady(Mob a,LivingEntity foe){
            var mode=HachimanCore.held(a);
            var b=bank(a);var cfg=HachimanCore.cfg();
            if(mode==null||mode.shouldRemove()||mode.isTemporarySkill()||cfg==null||b==null||b.size()!=1
                ||!(b.get(foe.getUUID()) instanceof BankEntry entry))return false;
            long age=a.level().getGameTime()-entry.aci$last();
            return age>=0&&age<=20L*Math.max(1,cfg.sheatheBankSeconds)&&entry.aci$pending()>0&&Double.isFinite(entry.aci$pending())
                &&cfg.sheatheRange>0&&a.distanceTo(foe)<=cfg.sheatheRange&&cfg.sheatheCooldownSeconds>0;
        }
        static boolean hammerReady(Mob a,LivingEntity foe,ManasSkillInstance i){
            var cfg=ConfigRegistry.getConfig(NightmareBattlewillConfig.class);var ep=TensuraStorages.getExistenceFrom(a);
            if(cfg==null||cfg.GravityHammer==null||ep==null||a.hasInfiniteMaterials())return false;
            var c=cfg.GravityHammer;
            // Native press runs its skill energy gate, THEN a separate stock aura drain after target admission.
            // Reserve neither; require enough for both and leave both native debits alone.
            double q=((TensuraSkill)i.getSkill()).getAuraCost(a,i,0);
            return q>=0&&c.auraCost>=0&&Double.isFinite(c.auraCost)&&ep.getAura()>=q+c.auraCost&&
                c.radius>0&&c.radius<=32&&a.getBoundingBox().inflate(c.radius).intersects(foe.getBoundingBox())&&
                c.cooldownSeconds>0&&foe.isAlive()&&!foe.isInvulnerable();
        }
        static boolean fortressReady(Mob a,ManasSkillInstance i){
            var c=ArtSupport.cfg().FightingStyles;var ep=TensuraStorages.getExistenceFrom(a);
            return c!=null&&c.enabled&&c.auraCostPerSecond>0&&Double.isFinite(c.auraCostPerSecond)&&ep!=null&&
                ep.getAura()>=2*c.auraCostPerSecond&& !a.getPersistentData().contains(STYLE_LEASE)&&
                (i.getTag()==null||!i.getTag().getBoolean("StyleActive"));
        }
        static boolean canDuel(Mob a,LivingEntity t){
            var cfg=HachimanCore.cfg();
            return cfg!=null&&cfg.duelRange>0&&cfg.duelMaxSeconds>0&&Double.isFinite(cfg.duelRange)
                &&!HachimanCore.inDuel(a.getUUID())&&!HachimanCore.inDuel(t.getUUID())
                &&BattlewillHelper.getTarget(a,cfg.duelRange)==t&&ArtSupport.validTarget(a,t);
        }
        static int holyLevel(Mob a){
            var enchant=TensuraEnchantmentHelper.getEnchantment(a.level(),TensuraEnchantments.HOLY_WEAPON);
            var item=a.getMainHandItem();return item.getItem().getEnchantmentLevel(item,enchant);
        }
        static boolean canEngrave(Mob a){
            var c=ConfigRegistry.getConfig(NightmareUltSkillConfig.class);var item=a.getMainHandItem();
            // The provider strips conflicting enchantments. Only offer the original bare, single main-hand weapon.
            return !item.isEmpty()&&item.getCount()==1&&item.is(ItemTags.SHARP_WEAPON_ENCHANTABLE)&&
                EnchantmentHelper.getEnchantmentsForCrafting(item).isEmpty()&&c!=null&&c.Astraea!=null&&
                c.Astraea.swordSaintMaxHolyWeapon>0&&c.Astraea.swordSaintEngraveCooldown>0&&holyLevel(a)==0;
        }
    }
    public AciApi.Role role(){return this==HAMMER?AciApi.Role.DAMAGE:this==DUEL?AciApi.Role.CONTROL:AciApi.Role.BUFF;}
    public int mode(){return mode;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return this!=DUEL&&this!=HAMMER;}
    public double range(Mob a,ManasSkillInstance i){return selfOnly()?1:10;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 55;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return selfOnly()?a:a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==select(a,i)&&ready(a,a.getTarget(),i);}
    private static final class Input {
        final NightmareStatePress route;final Mob a;final LivingEntity foe;final ManasSkillInstance i;final int key;
        final ItemStack hand;net.minecraft.world.phys.Vec3 spatialStart,spatialEnd;boolean marking;float beforeHealth;boolean entered,admitted;
        Input(NightmareStatePress r,Mob a,LivingEntity t,ManasSkillInstance i,int key){
            route=r;this.a=a;foe=t;this.i=i;this.key=key;hand=a.getMainHandItem();beforeHealth=t.getHealth()+t.getAbsorptionAmount();
        }
    }
    private static final ThreadLocal<Input> ACTIVE=new ThreadLocal<>();
    boolean press(Mob a,LivingEntity foe,ManasSkillInstance i,int key,BooleanSupplier send){
        if(ACTIVE.get()!=null||!ready(a,foe,i))return false;
        var f=new Input(this,a,foe,i,key);ACTIVE.set(f);
        try{
            if(this==MOTION){
                f.spatialStart=a.position();f.spatialEnd=NightmareSpatialInput.motion(a,foe);if(f.spatialEnd==null)return false;
            }else if(this==MASS){
                f.spatialStart=a.position();f.marking=NightmareSpatialInput.firstMark(i);
                f.spatialEnd=f.marking?f.spatialStart:NightmareSpatialInput.marked(i,(ServerLevel)a.level());if(f.spatialEnd==null)return false;
            }
            send.getAsBoolean();
            if(!f.entered)return false;
            boolean changed=switch(this){
                case MOTION -> i.onCoolDown(mode)&&a.position().distanceToSqr(f.spatialEnd)<0.25;
                case MASS -> {
                    if(f.marking){var mark=NightmareSpatialInput.marked(i,(ServerLevel)a.level());yield mark!=null&&mark.distanceToSqr(f.spatialStart)<.0001;}
                    yield i.onCoolDown(mode)&&a.position().distanceToSqr(f.spatialEnd)<1&&a.position().distanceToSqr(f.spatialStart)>4;
                }
                case PROJECTION -> i.onCoolDown(mode)&&NightmareSpatialInput.projected(a,foe);
                case ZEHIRETE -> f.hand==a.getMainHandItem()&&NativeOps.holyLevel(a)==5&&i.onCoolDown(mode);
                case SHEATHE -> i.onCoolDown(mode)&&(NativeOps.bank(a)==null||!NativeOps.bank(a).containsKey(foe.getUUID()));
                case HAMMER -> f.admitted&&i.onCoolDown(mode)&&(foe.getHealth()+foe.getAbsorptionAmount()<f.beforeHealth||!foe.isAlive());
                case FORTRESS -> {
                    boolean active=i.getTag()!=null&&i.getTag().getBoolean("StyleActive")&&i.getTag().getInt("Style")==0;
                    if(active)a.getPersistentData().putUUID(STYLE_LEASE,foe.getUUID());
                    yield active;
                }
                case ENGRAVE -> f.hand==a.getMainHandItem()&&NativeOps.holyLevel(a)>0&&i.onCoolDown(mode);
                case DUEL -> foe.getUUID().equals(HachimanCore.opponent(a.getUUID()))&&a.getUUID().equals(HachimanCore.opponent(foe.getUUID()));
                case ALIGN -> TensuraStorages.getExistenceFrom(a).getAlignment()==Alignment.HOLY;
                case SCALE -> a.getAttribute(Attributes.SCALE)!=null&&a.getAttribute(Attributes.SCALE).getModifier(id)!=null&&
                    i.getTag()!=null&&i.getTag().getDouble("SizeCondenseScale")==1.0&&Math.abs(a.getAttributeValue(Attributes.SCALE)-1)<0.011;
            };
            // startHoldSkill may decline its held phase even after a synchronous native press. Native readback, not delivery alone,
            // determines whether the action happened.
            return changed;
        }finally{ACTIVE.remove();}
    }
    public static UUID spatialFoe(NightmareStatePress route,LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.entered&&f.route==route&&f.a==a?f.foe.getUUID():null;
    }
    public static boolean markInput(boolean stock,LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.entered&&f.route==MASS&&f.a==a?f.marking:stock;
    }
    public static List<LivingEntity> hammerVictims(List<LivingEntity> stock,LivingEntity actor){
        var f=ACTIVE.get();
        if(f==null||f.route!=HAMMER||f.a!=actor)return stock;
        if(!f.entered||f.admitted||!combat(f.a,f.foe)||stock.stream().noneMatch(x->x==f.foe))return List.of();
        f.admitted=true;return List.of(f.foe);
    }
    /** Native TR Nightmare's EveryTickSkillEvents only serves ServerPlayer. Hand off only our own
     * exact NPC stance, once per loaded entity tick. The native ticker owns its own 20-tick debit. */
    static void maintain(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w))return;
        var data=a.getPersistentData();if(!data.hasUUID(STYLE_LEASE))return;
        NativeOpsTick.maintain(a,w);
    }
    private static final class NativeOpsTick {
        static void maintain(Mob a,ServerLevel w){
            var data=a.getPersistentData();var bag=SkillAPI.getSkillsFrom(a);
            var i=bag==null?null:bag.getSkill(FORTRESS.id).orElse(null);
            if(i==null||!(i.getSkill() instanceof FightingStylesSkill style)||!(i.getSkill() instanceof NightmareStyleInvoker stop)||
                i.getTag()==null||!i.getTag().getBoolean("StyleActive")||i.getTag().getInt("Style")!=0){data.remove(STYLE_LEASE);return;}
            var foe=w.getEntity(data.getUUID(STYLE_LEASE));
            if(!(foe instanceof LivingEntity t)||!combat(a,t)||!Settings.nightmareStatePress||!Settings.enabled||
                Settings.legacyNativeAdapters||!Settings.verifiedDefaults||bag.getOwner()!=a||i.shouldRemove()||Combat.operatorDisabled(a)){
                stop.aci$endStyle(i,a,false);data.remove(STYLE_LEASE);return;
            }
            style.tickEveryTick(i,a);
            if(!i.getTag().getBoolean("StyleActive"))data.remove(STYLE_LEASE);
        }
    }
    public static boolean enter(Object ability,ManasSkillInstance i,LivingEntity caster,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=caster)return true;
        var slots=TensuraStorages.getAbilityFrom(f.a);
        if(f.entered||f.i!=i||i.getSkill()!=ability||key!=f.key||mode!=f.route.mode||slots==null||
          !slots.isAbilityInActivePreset(key,i.getSkill(),mode)||!combat(f.a,f.foe)||
          !f.route.hasInput(f.a,f.foe,i))return false;
        f.entered=true;return true;
    }
}
