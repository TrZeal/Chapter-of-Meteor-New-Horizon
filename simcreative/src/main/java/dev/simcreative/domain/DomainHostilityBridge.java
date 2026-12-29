package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Soft reflection bridge into L2Hostility (l2hostility 3.x on MC 1.21.1 NeoForge):
 * - Inside Astral Domains: drives mob HP, attack damage, level badge, and traits via L2Hostility's native MobTraitCap.
 * - Outside Astral Domains: strips any accidental L2Hostility level/traits/modifiers so normal gameplay is 100% unaffected.
 */
public final class DomainHostilityBridge {
    private static final String MOD_ID = "l2hostility";
    private static final String MOB_TRAIT_CAP_CLASS = "dev.xkmc.l2hostility.content.capability.mob.MobTraitCap";

    private static final List<Holder<Attribute>> CLEANUP_ATTRIBUTES = List.of(
            Attributes.MAX_HEALTH,
            Attributes.ATTACK_DAMAGE,
            Attributes.ARMOR,
            Attributes.ARMOR_TOUGHNESS,
            Attributes.MOVEMENT_SPEED,
            Attributes.KNOCKBACK_RESISTANCE,
            Attributes.FOLLOW_RANGE
    );

    private static volatile boolean initialized = false;
    private static volatile boolean available = false;
    private static volatile boolean loggedFirstApply = false;

    private static Class<?> capClass;
    private static AttachmentType<Object> attachmentType;
    private static Object capHolderObj;
    private static Method holderGetProper;
    private static Method holderGetExisting;
    private static Method holderIsProper;

    private static Method reinitMethod;
    private static Method setLevelWithEntityMethod;
    private static Method setLevelOnlyMethod;
    private static Method getLevelMethod;
    private static Method syncToClientEntityMethod;
    private static Method syncToClientNoArgMethod;
    private static Method removeTraitMethod;
    private static Field lvField;
    private static Field traitsField;

    private DomainHostilityBridge() { }

    public static boolean isAvailable() {
        if (!initialized) init();
        return available;
    }

    @SuppressWarnings("unchecked")
    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

        if (!ModList.get().isLoaded(MOD_ID)) {
            available = false;
            return;
        }

        try {
            capClass = Class.forName(MOB_TRAIT_CAP_CLASS);

            // 1. Locate AttachmentType or capability holder on MobTraitCap static fields
            for (Field f : capClass.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object val;
                try {
                    val = f.get(null);
                } catch (Throwable ignored) {
                    continue;
                }
                if (val == null) continue;
                if (val instanceof AttachmentType<?> att) {
                    attachmentType = (AttachmentType<Object>) att;
                    break;
                }
                // Check L2Core wrapper holder (e.g. MobTraitCap.HOLDER with type() / getProper() / getExisting())
                if ("HOLDER".equals(f.getName()) || "TYPE".equals(f.getName())
                        || val.getClass().getSimpleName().contains("Holder")
                        || val.getClass().getSimpleName().contains("Attachment")
                        || val.getClass().getSimpleName().contains("Cap")) {
                    AttachmentType<Object> extracted = extractAttachmentType(val);
                    if (extracted != null) {
                        attachmentType = extracted;
                    }
                    Method gp = findEntityMethod(val.getClass(), "getProper", "getOrCreate", "get");
                    Method ge = findEntityMethod(val.getClass(), "getExisting", "getIfPresent");
                    Method ip = findEntityMethod(val.getClass(), "isProper", "hasData", "isPresent");
                    if (gp != null || ge != null) {
                        capHolderObj = val;
                        holderGetProper = gp;
                        holderGetExisting = ge;
                        holderIsProper = ip;
                    }
                    if (attachmentType != null || holderGetProper != null) break;
                }
            }

            // 2. Fallback: scan NeoForgeRegistries.ATTACHMENT_TYPES for l2hostility mob trait attachment
            if (attachmentType == null) {
                for (Map.Entry<ResourceKey<AttachmentType<?>>, AttachmentType<?>> entry : NeoForgeRegistries.ATTACHMENT_TYPES.entrySet()) {
                    ResourceLocation loc = entry.getKey().location();
                    if (!MOD_ID.equals(loc.getNamespace())) continue;
                    String path = loc.getPath().toLowerCase();
                    if (path.contains("mob") || path.contains("trait")) {
                        attachmentType = (AttachmentType<Object>) entry.getValue();
                        break;
                    }
                }
            }

            // 3. Cache MobTraitCap methods and fields
            for (Method m : capClass.getMethods()) {
                String name = m.getName();
                Class<?>[] p = m.getParameterTypes();
                if ("reinit".equals(name) && p.length == 3
                        && LivingEntity.class.isAssignableFrom(p[0])
                        && p[1] == int.class && p[2] == boolean.class) {
                    reinitMethod = m;
                } else if ("setLevel".equals(name) && p.length == 2
                        && LivingEntity.class.isAssignableFrom(p[0]) && p[1] == int.class) {
                    setLevelWithEntityMethod = m;
                } else if ("setLevel".equals(name) && p.length == 1 && p[0] == int.class) {
                    setLevelOnlyMethod = m;
                } else if ("getLevel".equals(name) && p.length == 0 && p.length == 0) {
                    getLevelMethod = m;
                } else if ("syncToClient".equals(name) && p.length == 1
                        && LivingEntity.class.isAssignableFrom(p[0])) {
                    syncToClientEntityMethod = m;
                } else if ("syncToClient".equals(name) && p.length == 0) {
                    syncToClientNoArgMethod = m;
                } else if ("removeTrait".equals(name) && p.length == 1) {
                    removeTraitMethod = m;
                }
            }

            for (Field f : capClass.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if ("lv".equals(f.getName()) && f.getType() == int.class) {
                    lvField = f;
                } else if ("traits".equals(f.getName()) && Map.class.isAssignableFrom(f.getType())) {
                    traitsField = f;
                }
            }

            available = (attachmentType != null || holderGetProper != null)
                    && (reinitMethod != null || setLevelWithEntityMethod != null || setLevelOnlyMethod != null);
            SimCreativeMod.LOGGER.info(
                    "星穹秘境 L2Hostility 桥接初始化：available={}, attachment={}, holder={}, reinit={}",
                    available, attachmentType != null, capHolderObj != null, reinitMethod != null);
        } catch (Throwable t) {
            available = false;
            SimCreativeMod.LOGGER.warn("星穹秘境未能绑定 L2Hostility，将回退至内置属性倍率: {}", t.toString());
        }
    }

    /**
     * Applies L2Hostility level, traits, and native HP/damage modifiers to a domain mob.
     * Should be called immediately AFTER level.addFreshEntity(mob) so client sync reaches arena players.
     * Returns true if L2Hostility successfully scaled the entity.
     */
    public static boolean applyDomainHostility(LivingEntity mob, int targetLevel, boolean forceMaxTraits) {
        if (mob == null || mob instanceof Player || mob.level().isClientSide()) return false;
        if (!isAvailable()) return false;

        int level = Math.max(1, Math.min(3000, targetLevel));
        try {
            Object cap = getOrCreateCap(mob);
            if (cap == null) return false;

            boolean applied = false;
            if (reinitMethod != null) {
                reinitMethod.invoke(cap, mob, level, forceMaxTraits);
                // If Tier II+ rolled 0 traits with max=false (e.g. low slope or globalApplyChance=0), promote to max=true
                if (!forceMaxTraits && level >= 45 && getTraitCount(cap) == 0) {
                    reinitMethod.invoke(cap, mob, level, true);
                }
                applied = true;
            } else if (setLevelWithEntityMethod != null) {
                setLevelWithEntityMethod.invoke(cap, mob, level);
                applied = true;
            } else if (setLevelOnlyMethod != null) {
                setLevelOnlyMethod.invoke(cap, level);
                applied = true;
            }

            if (!applied) return false;

            // Strictly strip banned domain traits (e.g., l2hostility:undying) even if server config was reset
            stripBannedDomainTraits(cap);

            // Ensure mob starts at 100% of its L2Hostility-scaled Max Health
            float maxHp = mob.getMaxHealth();
            if (Float.isFinite(maxHp) && maxHp > 0.0F) {
                mob.setHealth(maxHp);
            }
            syncCap(cap, mob);

            if (!loggedFirstApply) {
                loggedFirstApply = true;
                SimCreativeMod.LOGGER.info(
                        "星穹秘境首次通过莱特兰恶意生成怪物：{} -> Lv.{} (词条数 {}, MaxHP {})",
                        mob.getType().toShortString(), getLevel(cap), getTraitCount(cap), String.format("%.1f", maxHp));
            }
            return true;
        } catch (Throwable t) {
            SimCreativeMod.LOGGER.debug("应用莱特兰恶意等级失败 ({}): {}", mob.getType().toShortString(), t.toString());
            return false;
        }
    }

    /**
     * Strips any L2Hostility level, traits, and attribute modifiers from mobs outside Astral Domains,
     * ensuring normal Overworld/Nether/End/modded gameplay is 100% unaffected.
     */
    public static void stripOutsideDomain(LivingEntity mob) {
        if (mob == null || mob instanceof Player || mob.level().isClientSide()) return;
        if (DomainDimensionManager.isDomainLevel(mob.level())) return;
        if (!isAvailable()) return;

        try {
            Object cap = getExistingCap(mob);
            boolean hasModAttr = hasHostilityModifiers(mob);
            if (cap == null && !hasModAttr) return;

            boolean dirty = hasModAttr;
            if (cap != null) {
                int curLv = getLevel(cap);
                int traitCount = getTraitCount(cap);
                if (curLv > 0 || traitCount > 0) {
                    dirty = true;
                    clearTraits(cap);
                    if (setLevelWithEntityMethod != null) {
                        setLevelWithEntityMethod.invoke(cap, mob, 0);
                    } else if (setLevelOnlyMethod != null) {
                        setLevelOnlyMethod.invoke(cap, 0);
                    } else if (lvField != null) {
                        lvField.setInt(cap, 0);
                    }
                }
            }

            if (!dirty) return;

            removeHostilityModifiers(mob);
            float maxHp = mob.getMaxHealth();
            if (Float.isFinite(maxHp) && maxHp > 0.0F && mob.getHealth() > maxHp) {
                mob.setHealth(maxHp);
            }
            if (cap != null) {
                syncCap(cap, mob);
            }
        } catch (Throwable ignored) {
            // Never interrupt normal world spawning on reflection mismatch
        }
    }

    private static Object getOrCreateCap(LivingEntity mob) throws Exception {
        if (holderGetProper != null && capHolderObj != null) {
            if (holderIsProper != null) {
                Object ok = holderIsProper.invoke(capHolderObj, mob);
                if (ok instanceof Boolean b && !b) return null;
            }
            Object raw = unwrapOptional(holderGetProper.invoke(capHolderObj, mob));
            if (raw != null && capClass.isInstance(raw)) return raw;
        }
        if (attachmentType != null) {
            Object data = mob.getData(attachmentType);
            if (data != null && capClass.isInstance(data)) return data;
        }
        return null;
    }

    private static Object getExistingCap(LivingEntity mob) throws Exception {
        if (attachmentType != null) {
            if (!mob.hasData(attachmentType)) return null;
            Object data = mob.getData(attachmentType);
            return (data != null && capClass.isInstance(data)) ? data : null;
        }
        if (holderGetExisting != null && capHolderObj != null) {
            Object raw = unwrapOptional(holderGetExisting.invoke(capHolderObj, mob));
            return (raw != null && capClass.isInstance(raw)) ? raw : null;
        }
        return null;
    }

    private static Object unwrapOptional(Object raw) {
        if (raw instanceof Optional<?> opt) {
            return opt.orElse(null);
        }
        return raw;
    }

    private static int getLevel(Object cap) {
        try {
            if (getLevelMethod != null) {
                Object v = getLevelMethod.invoke(cap);
                if (v instanceof Number n) return n.intValue();
            }
            if (lvField != null) {
                return lvField.getInt(cap);
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static int getTraitCount(Object cap) {
        try {
            if (traitsField != null) {
                Object v = traitsField.get(cap);
                if (v instanceof Map<?, ?> m) return m.size();
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static void clearTraits(Object cap) {
        try {
            if (traitsField != null) {
                Object v = traitsField.get(cap);
                if (v instanceof Map<?, ?> m && !m.isEmpty()) {
                    if (removeTraitMethod != null) {
                        for (Object trait : new ArrayList<>(m.keySet())) {
                            try {
                                removeTraitMethod.invoke(cap, trait);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                    m.clear();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Removes forbidden traits (such as l2hostility:undying) from domain mobs as a code-level safety net. */
    private static void stripBannedDomainTraits(Object cap) {
        try {
            if (traitsField == null) return;
            Object v = traitsField.get(cap);
            if (!(v instanceof Map<?, ?> m) || m.isEmpty()) return;
            List<Object> toRemove = null;
            for (Object trait : m.keySet()) {
                if (trait == null) continue;
                String idStr = extractTraitIdentifier(trait);
                if (idStr.contains("undying")) {
                    if (toRemove == null) toRemove = new ArrayList<>();
                    toRemove.add(trait);
                }
            }
            if (toRemove == null) return;
            for (Object trait : toRemove) {
                if (removeTraitMethod != null) {
                    try {
                        removeTraitMethod.invoke(cap, trait);
                    } catch (Throwable ignored) {
                    }
                }
                m.remove(trait);
            }
        } catch (Throwable ignored) {
        }
    }

    private static String extractTraitIdentifier(Object trait) {
        StringBuilder sb = new StringBuilder();
        sb.append(trait.toString()).append(' ').append(trait.getClass().getSimpleName());
        for (String methodName : new String[]{"getID", "getRegistryName", "getDescriptionId"}) {
            try {
                Method m = trait.getClass().getMethod(methodName);
                Object r = m.invoke(trait);
                if (r != null) sb.append(' ').append(r);
            } catch (Throwable ignored) {
            }
        }
        return sb.toString().toLowerCase();
    }

    private static void syncCap(Object cap, LivingEntity mob) {
        try {
            if (syncToClientEntityMethod != null) {
                syncToClientEntityMethod.invoke(cap, mob);
            } else if (syncToClientNoArgMethod != null) {
                syncToClientNoArgMethod.invoke(cap);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean hasHostilityModifiers(LivingEntity mob) {
        for (Holder<Attribute> attr : CLEANUP_ATTRIBUTES) {
            AttributeInstance inst = mob.getAttribute(attr);
            if (inst == null) continue;
            for (AttributeModifier mod : inst.getModifiers()) {
                if (MOD_ID.equals(mod.id().getNamespace())) return true;
            }
        }
        return false;
    }

    private static void removeHostilityModifiers(LivingEntity mob) {
        for (Holder<Attribute> attr : CLEANUP_ATTRIBUTES) {
            AttributeInstance inst = mob.getAttribute(attr);
            if (inst == null) continue;
            Collection<AttributeModifier> mods = inst.getModifiers();
            List<ResourceLocation> toRemove = null;
            for (AttributeModifier mod : mods) {
                if (MOD_ID.equals(mod.id().getNamespace())) {
                    if (toRemove == null) toRemove = new ArrayList<>();
                    toRemove.add(mod.id());
                }
            }
            if (toRemove != null) {
                for (ResourceLocation id : toRemove) {
                    inst.removeModifier(id);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static AttachmentType<Object> extractAttachmentType(Object holder) {
        if (holder instanceof AttachmentType<?> att) return (AttachmentType<Object>) att;
        for (String methodName : List.of("type", "getType", "get", "attachment", "getAttachment")) {
            try {
                Method m = holder.getClass().getMethod(methodName);
                Object res = m.invoke(holder);
                if (res instanceof AttachmentType<?> att) return (AttachmentType<Object>) att;
                // DeferredHolder / Supplier wrapping AttachmentType
                if (res != null) {
                    try {
                        Method gm = res.getClass().getMethod("get");
                        Object inner = gm.invoke(res);
                        if (inner instanceof AttachmentType<?> att2) return (AttachmentType<Object>) att2;
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        for (Field f : holder.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            try {
                Object fv = f.get(holder);
                if (fv instanceof AttachmentType<?> att) return (AttachmentType<Object>) att;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Method findEntityMethod(Class<?> cls, String... names) {
        for (String name : names) {
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals(name)) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 1 && (p[0].isAssignableFrom(LivingEntity.class)
                        || LivingEntity.class.isAssignableFrom(p[0])
                        || p[0] == Object.class)) {
                    return m;
                }
            }
        }
        return null;
    }
}
