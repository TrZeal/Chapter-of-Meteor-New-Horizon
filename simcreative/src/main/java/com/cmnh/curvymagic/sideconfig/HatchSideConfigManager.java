package com.cmnh.curvymagic.sideconfig;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.bridge.BotaniaManaBridge;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.api.machine.IMultiPart;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineOnLoadEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineTickEvent;
import com.lowdragmc.mbd2.common.runtime.RuntimeAutoIO;
import com.lowdragmc.mbd2.common.runtime.RuntimeCapabilityIO;
import com.lowdragmc.mbd2.common.trait.IAutoIOTrait;
import com.lowdragmc.mbd2.common.trait.ITrait;
import com.lowdragmc.mbd2.common.trait.SimpleCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Mekanism-inspired 6-side directional IO &amp; Auto-Eject / Auto-Pull manager
 * for all 6 CMNH MBD2 hatches.
 *
 * <p>Persists state inside {@code machine.getCustomData().getCompound("cmnh_side_cfg")}
 * (automatically {@code @DescSynced} and saved with the block entity NBT), while
 * driving MBD2's native {@link RuntimeCapabilityIO} and {@link RuntimeAutoIO}
 * slots directly.</p>
 */
public final class HatchSideConfigManager {
    public static final String TAG_KEY = "cmnh_side_cfg";
    public static final String KEY_EJECT = "eject";
    public static final String KEY_PULL = "pull";
    public static final String KEY_CONFIGURED = "configured";

    public static final ResourceLocation ID_ITEM_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "item_input_hatch");
    public static final ResourceLocation ID_MV_ITEM_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_item_input_hatch");
    public static final ResourceLocation ID_HV_ITEM_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_item_input_hatch");
    public static final ResourceLocation ID_EV_ITEM_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_item_input_hatch");

    public static final ResourceLocation ID_PLANTING = ResourceLocation.fromNamespaceAndPath("cmnh", "planting_hatch");

    public static final ResourceLocation ID_ITEM_OUT = ResourceLocation.fromNamespaceAndPath("cmnh", "item_output_hatch");
    public static final ResourceLocation ID_MV_ITEM_OUT = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_item_output_hatch");
    public static final ResourceLocation ID_HV_ITEM_OUT = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_item_output_hatch");
    public static final ResourceLocation ID_EV_ITEM_OUT = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_item_output_hatch");

    public static final ResourceLocation ID_FLUID_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "fluid_input_hatch");
    public static final ResourceLocation ID_MV_FLUID_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_fluid_input_hatch");
    public static final ResourceLocation ID_HV_FLUID_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_fluid_input_hatch");
    public static final ResourceLocation ID_EV_FLUID_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_fluid_input_hatch");

    public static final ResourceLocation ID_ENERGY_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "energy_input_hatch");
    public static final ResourceLocation ID_MV_ENERGY_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_energy_input_hatch");
    public static final ResourceLocation ID_HV_ENERGY_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_energy_input_hatch");
    public static final ResourceLocation ID_EV_ENERGY_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_energy_input_hatch");

    public static final ResourceLocation ID_SOURCE_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "source_input_hatch");
    public static final ResourceLocation ID_MV_SOURCE_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_source_input_hatch");
    public static final ResourceLocation ID_HV_SOURCE_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_source_input_hatch");
    public static final ResourceLocation ID_EV_SOURCE_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_source_input_hatch");

    public static final ResourceLocation ID_MANA_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "mana_input_hatch");
    public static final ResourceLocation ID_MV_MANA_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_mana_input_hatch");
    public static final ResourceLocation ID_HV_MANA_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_mana_input_hatch");
    public static final ResourceLocation ID_EV_MANA_IN = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_mana_input_hatch");

    public static final ResourceLocation ID_INPUT_ASSEMBLY = ResourceLocation.fromNamespaceAndPath("cmnh", "input_assembly");
    public static final ResourceLocation ID_MV_INPUT_ASSEMBLY = ResourceLocation.fromNamespaceAndPath("cmnh", "mv_input_assembly");
    public static final ResourceLocation ID_HV_INPUT_ASSEMBLY = ResourceLocation.fromNamespaceAndPath("cmnh", "hv_input_assembly");
    public static final ResourceLocation ID_EV_INPUT_ASSEMBLY = ResourceLocation.fromNamespaceAndPath("cmnh", "ev_input_assembly");

    public static final ResourceLocation ID_GREENHOUSE = ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_greenhouse");
    public static final ResourceLocation ID_MEDIUM_GREENHOUSE = ResourceLocation.fromNamespaceAndPath("cmnh", "medium_starlight_greenhouse");
    public static final ResourceLocation ID_LARGE_GREENHOUSE = ResourceLocation.fromNamespaceAndPath("cmnh", "large_starlight_greenhouse");

    // Mekanism DataType standard colors (ARGB)
    public static final int COLOR_NONE_BORDER = 0xFF52565E;
    public static final int COLOR_NONE_TINT = 0x66181A1E;
    public static final int COLOR_IN_BORDER = 0xFFD94848;
    public static final int COLOR_IN_TINT = 0x66D94848;
    public static final int COLOR_OUT_BORDER = 0xFF3B82F6;
    public static final int COLOR_OUT_TINT = 0x663B82F6;
    public static final int COLOR_BOTH_BORDER = 0xFFA855F7;
    public static final int COLOR_BOTH_TINT = 0x66A855F7;

    private static final int MANA_AUTO_TRANSFER_RATE = 2000;

    public enum RelativeSide {
        UP("UP", "顶", "顶面"),
        DOWN("DOWN", "底", "底面"),
        FRONT("FRONT", "前", "正面"),
        BACK("BACK", "后", "背面"),
        LEFT("LEFT", "左", "左侧"),
        RIGHT("RIGHT", "右", "右侧");

        public final String key;
        public final String shortZh;
        public final String fullZh;

        RelativeSide(String key, String shortZh, String fullZh) {
            this.key = key;
            this.shortZh = shortZh;
            this.fullZh = fullZh;
        }
    }

    public record HatchSpec(ResourceLocation id, List<String> traitNames, IO defaultIO, int autoInterval) {
        public HatchSpec(ResourceLocation id, String traitName, IO defaultIO, int autoInterval) {
            this(id, List.of(traitName), defaultIO, autoInterval);
        }

        public String traitName() {
            return this.traitNames.isEmpty() ? "" : this.traitNames.get(0);
        }
    }

    public record SideConfigSnapshot(
        boolean eject,
        boolean pull,
        boolean configured,
        EnumMap<RelativeSide, IO> sides
    ) {
        public IO side(RelativeSide rel) {
            IO io = this.sides.get(rel);
            return io != null ? io : IO.NONE;
        }

        public IO ioForWorldSide(Direction front, Direction worldSide) {
            return side(toRelativeSide(front, worldSide));
        }

        public SideConfigSnapshot withSide(RelativeSide rel, IO io) {
            EnumMap<RelativeSide, IO> next = new EnumMap<>(RelativeSide.class);
            if (io != null && io != IO.NONE) {
                // Strictly single-face IO: activating one side clears all other 5 faces to IO.NONE
                for (RelativeSide r : RelativeSide.values()) {
                    next.put(r, IO.NONE);
                }
                next.put(rel, io);
            } else {
                next.putAll(this.sides);
                next.put(rel, IO.NONE);
            }
            return new SideConfigSnapshot(this.eject, this.pull, true, next);
        }

        public SideConfigSnapshot withAllSides(IO io) {
            EnumMap<RelativeSide, IO> next = new EnumMap<>(RelativeSide.class);
            for (RelativeSide rel : RelativeSide.values()) {
                next.put(rel, io);
            }
            return new SideConfigSnapshot(this.eject, this.pull, true, next);
        }

        public SideConfigSnapshot withEject(boolean nextEject) {
            return new SideConfigSnapshot(nextEject, this.pull, this.configured, new EnumMap<>(this.sides));
        }

        public SideConfigSnapshot withPull(boolean nextPull) {
            return new SideConfigSnapshot(this.eject, nextPull, this.configured, new EnumMap<>(this.sides));
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean(KEY_EJECT, this.eject);
            tag.putBoolean(KEY_PULL, this.pull);
            tag.putBoolean(KEY_CONFIGURED, this.configured);
            for (RelativeSide rel : RelativeSide.values()) {
                tag.putString(rel.key, ioToString(side(rel)));
            }
            return tag;
        }
    }

    private static final Map<ResourceLocation, HatchSpec> SPECS;

    static {
        Map<ResourceLocation, HatchSpec> m = new java.util.HashMap<>();
        m.put(ID_PLANTING, new HatchSpec(ID_PLANTING, "seed_in", IO.IN, 5));
        for (ResourceLocation id : new ResourceLocation[]{ID_ITEM_IN, ID_MV_ITEM_IN, ID_HV_ITEM_IN, ID_EV_ITEM_IN}) {
            m.put(id, new HatchSpec(id, "item_in", IO.IN, 4));
        }
        for (ResourceLocation id : new ResourceLocation[]{ID_ITEM_OUT, ID_MV_ITEM_OUT, ID_HV_ITEM_OUT, ID_EV_ITEM_OUT}) {
            m.put(id, new HatchSpec(id, "item_out", IO.OUT, 4));
        }
        for (ResourceLocation id : new ResourceLocation[]{ID_FLUID_IN, ID_MV_FLUID_IN, ID_HV_FLUID_IN, ID_EV_FLUID_IN}) {
            m.put(id, new HatchSpec(id, "fluid_in", IO.IN, 4));
        }
        for (ResourceLocation id : new ResourceLocation[]{ID_ENERGY_IN, ID_MV_ENERGY_IN, ID_HV_ENERGY_IN, ID_EV_ENERGY_IN}) {
            m.put(id, new HatchSpec(id, "energy_in", IO.IN, 2));
        }
        for (ResourceLocation id : new ResourceLocation[]{ID_SOURCE_IN, ID_MV_SOURCE_IN, ID_HV_SOURCE_IN, ID_EV_SOURCE_IN}) {
            m.put(id, new HatchSpec(id, "source_in", IO.IN, 2));
        }
        for (ResourceLocation id : new ResourceLocation[]{ID_MANA_IN, ID_MV_MANA_IN, ID_HV_MANA_IN, ID_EV_MANA_IN}) {
            m.put(id, new HatchSpec(id, "mana_in", IO.IN, 2));
        }
        List<String> assemblyTraits = List.of("item_in", "fluid_in", "energy_in", "source_in", "mana_in");
        for (ResourceLocation id : new ResourceLocation[]{ID_INPUT_ASSEMBLY, ID_MV_INPUT_ASSEMBLY, ID_HV_INPUT_ASSEMBLY, ID_EV_INPUT_ASSEMBLY}) {
            m.put(id, new HatchSpec(id, assemblyTraits, IO.IN, 2));
        }
        SPECS = Map.copyOf(m);
    }

    private static boolean eventsRegistered = false;

    private HatchSideConfigManager() {}

    public static void registerEvents() {
        if (eventsRegistered) return;
        eventsRegistered = true;
        NeoForge.EVENT_BUS.addListener(HatchSideConfigManager::onMachineLoad);
        NeoForge.EVENT_BUS.addListener(HatchSideConfigManager::onMachineTick);
        NeoForge.EVENT_BUS.addListener(Mbd2SideConfigUI::onMachineUI);
        CurvyMagicMod.LOGGER.info("Registered MBD2 side-config & auto-eject listeners for CMNH hatches.");
    }

    private static void onMachineLoad(MachineOnLoadEvent event) {
        MBDMachine machine = event.machine;
        if (isManagedHatch(machine)) {
            syncAndApply(machine);
        }
    }

    private static void onMachineTick(MachineTickEvent event) {
        MBDMachine machine = event.machine;
        if (machine == null) return;
        if (isManaInputHatchId(machine.getDefinition().id())) {
            tickManaHatch(machine);
        }
    }

    public static boolean isItemOutputHatchId(@Nullable ResourceLocation id) {
        return ID_ITEM_OUT.equals(id) || ID_MV_ITEM_OUT.equals(id) || ID_HV_ITEM_OUT.equals(id) || ID_EV_ITEM_OUT.equals(id);
    }

    public static boolean isInputAssemblyId(@Nullable ResourceLocation id) {
        return ID_INPUT_ASSEMBLY.equals(id)
            || ID_MV_INPUT_ASSEMBLY.equals(id)
            || ID_HV_INPUT_ASSEMBLY.equals(id)
            || ID_EV_INPUT_ASSEMBLY.equals(id);
    }

    public static boolean isFluidInputHatchId(@Nullable ResourceLocation id) {
        return ID_FLUID_IN.equals(id)
            || ID_MV_FLUID_IN.equals(id)
            || ID_HV_FLUID_IN.equals(id)
            || ID_EV_FLUID_IN.equals(id)
            || isInputAssemblyId(id);
    }

    public static boolean isManaInputHatchId(@Nullable ResourceLocation id) {
        return ID_MANA_IN.equals(id)
            || ID_MV_MANA_IN.equals(id)
            || ID_HV_MANA_IN.equals(id)
            || ID_EV_MANA_IN.equals(id)
            || isInputAssemblyId(id);
    }

    private static int manaAutoTransferRateFor(@Nullable ResourceLocation id) {
        if (ID_EV_MANA_IN.equals(id) || ID_EV_INPUT_ASSEMBLY.equals(id)) return 128_000;
        if (ID_HV_MANA_IN.equals(id) || ID_HV_INPUT_ASSEMBLY.equals(id)) return 32_000;
        if (ID_MV_MANA_IN.equals(id) || ID_MV_INPUT_ASSEMBLY.equals(id)) return 8_000;
        return MANA_AUTO_TRANSFER_RATE;
    }

    public static boolean isManagedHatch(@Nullable MBDMachine machine) {
        return machine != null && SPECS.containsKey(machine.getDefinition().id());
    }

    public static boolean isManagedHatchId(@Nullable ResourceLocation id) {
        return id != null && SPECS.containsKey(id);
    }

    public static boolean isGreenhouseControllerId(@Nullable ResourceLocation id) {
        return ID_GREENHOUSE.equals(id)
            || ID_MEDIUM_GREENHOUSE.equals(id)
            || ID_LARGE_GREENHOUSE.equals(id);
    }

    @Nullable
    public static HatchSpec getSpec(@Nullable MBDMachine machine) {
        return machine == null ? null : SPECS.get(machine.getDefinition().id());
    }

    @Nullable
    public static HatchSpec getSpec(@Nullable ResourceLocation id) {
        return id == null ? null : SPECS.get(id);
    }

    public static Direction resolveFront(MBDMachine machine) {
        Direction d = machine.getFrontFacing().orElse(Direction.NORTH);
        return d.getAxis().isHorizontal() ? d : Direction.NORTH;
    }

    public static Direction toWorldDirection(Direction front, RelativeSide rel) {
        Direction f = front.getAxis().isHorizontal() ? front : Direction.NORTH;
        return switch (rel) {
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
            case FRONT -> f;
            case BACK -> f.getOpposite();
            case RIGHT -> f.getClockWise();
            case LEFT -> f.getCounterClockWise();
        };
    }

    public static RelativeSide toRelativeSide(Direction front, Direction worldSide) {
        Direction f = front.getAxis().isHorizontal() ? front : Direction.NORTH;
        if (worldSide == Direction.UP) return RelativeSide.UP;
        if (worldSide == Direction.DOWN) return RelativeSide.DOWN;
        if (worldSide == f) return RelativeSide.FRONT;
        if (worldSide == f.getOpposite()) return RelativeSide.BACK;
        if (worldSide == f.getClockWise()) return RelativeSide.RIGHT;
        return RelativeSide.LEFT;
    }

    public static String directionZh(Direction d) {
        return switch (d) {
            case NORTH -> "北";
            case SOUTH -> "南";
            case WEST -> "西";
            case EAST -> "东";
            case UP -> "上";
            case DOWN -> "下";
        };
    }

    public static String ioToString(IO io) {
        if (io == null) return "NONE";
        return switch (io) {
            case IN -> "IN";
            case OUT -> "OUT";
            case BOTH -> "BOTH";
            default -> "NONE";
        };
    }

    public static IO parseIO(@Nullable String str, IO fallback) {
        if (str == null || str.isEmpty()) return fallback;
        return switch (str) {
            case "NONE" -> IO.NONE;
            case "IN" -> IO.IN;
            case "OUT" -> IO.OUT;
            case "BOTH" -> IO.BOTH;
            default -> fallback;
        };
    }

    public static IO nextIO(IO current) {
        if (current == null || current == IO.NONE) return IO.IN;
        if (current == IO.IN) return IO.OUT;
        if (current == IO.OUT) return IO.BOTH;
        return IO.NONE;
    }

    public static String ioNameZh(IO io) {
        if (io == null) return "禁用";
        return switch (io) {
            case IN -> "输入";
            case OUT -> "输出";
            case BOTH -> "双向";
            default -> "禁用";
        };
    }

    public static String ioDescZh(IO io) {
        if (io == null) return "断开外部连接并隐藏接口";
        return switch (io) {
            case IN -> "允许外部输入 / 响应自动吸入";
            case OUT -> "允许外部提取 / 响应自动弹出";
            case BOTH -> "双向输入输出 / 同时响应自动弹出与吸入";
            default -> "断开外部连接并隐藏接口";
        };
    }

    public static ChatFormatting ioChatColor(IO io) {
        if (io == null) return ChatFormatting.GRAY;
        return switch (io) {
            case IN -> ChatFormatting.RED;
            case OUT -> ChatFormatting.BLUE;
            case BOTH -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GRAY;
        };
    }

    public static int ioBorderColor(IO io) {
        if (io == null) return COLOR_NONE_BORDER;
        return switch (io) {
            case IN -> COLOR_IN_BORDER;
            case OUT -> COLOR_OUT_BORDER;
            case BOTH -> COLOR_BOTH_BORDER;
            default -> COLOR_NONE_BORDER;
        };
    }

    public static int ioTintColor(IO io) {
        if (io == null) return COLOR_NONE_TINT;
        return switch (io) {
            case IN -> COLOR_IN_TINT;
            case OUT -> COLOR_OUT_TINT;
            case BOTH -> COLOR_BOTH_TINT;
            default -> COLOR_NONE_TINT;
        };
    }

    public static SideConfigSnapshot defaultConfig(HatchSpec spec) {
        EnumMap<RelativeSide, IO> map = new EnumMap<>(RelativeSide.class);
        for (RelativeSide rel : RelativeSide.values()) {
            map.put(rel, rel == RelativeSide.FRONT ? spec.defaultIO() : IO.NONE);
        }
        return new SideConfigSnapshot(false, false, false, map);
    }

    public static SideConfigSnapshot readConfig(MBDMachine machine) {
        HatchSpec spec = getSpec(machine);
        if (spec == null) {
            EnumMap<RelativeSide, IO> empty = new EnumMap<>(RelativeSide.class);
            for (RelativeSide rel : RelativeSide.values()) empty.put(rel, IO.NONE);
            return new SideConfigSnapshot(false, false, false, empty);
        }
        CompoundTag custom = machine.getCustomData();
        if (custom == null || !custom.contains(TAG_KEY)) {
            return defaultConfig(spec);
        }
        return readConfigFromTag(custom.getCompound(TAG_KEY), spec);
    }

    public static SideConfigSnapshot readConfigFromTag(@Nullable CompoundTag tag, HatchSpec spec) {
        if (tag == null || tag.isEmpty()) {
            return defaultConfig(spec);
        }
        boolean eject = tag.getBoolean(KEY_EJECT);
        boolean pull = tag.getBoolean(KEY_PULL);
        boolean configured = tag.getBoolean(KEY_CONFIGURED);
        EnumMap<RelativeSide, IO> map = new EnumMap<>(RelativeSide.class);
        int activeCount = 0;
        RelativeSide firstActive = null;
        for (RelativeSide rel : RelativeSide.values()) {
            IO fallback = (rel == RelativeSide.FRONT) ? spec.defaultIO() : IO.NONE;
            IO io = parseIO(tag.getString(rel.key), fallback);
            map.put(rel, io);
            if (io != IO.NONE) {
                activeCount++;
                if (firstActive == null) firstActive = rel;
            }
        }
        // Auto-migrate legacy multi-face saves to strict single-face mode (prefer FRONT if active)
        if (activeCount > 1) {
            RelativeSide keep = (map.get(RelativeSide.FRONT) != IO.NONE) ? RelativeSide.FRONT : firstActive;
            IO keepIO = map.get(keep);
            for (RelativeSide rel : RelativeSide.values()) {
                map.put(rel, rel == keep ? keepIO : IO.NONE);
            }
        }
        return new SideConfigSnapshot(eject, pull, configured, map);
    }

    private static boolean hasMultipleActiveSides(@Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return false;
        int active = 0;
        for (RelativeSide rel : RelativeSide.values()) {
            if (parseIO(tag.getString(rel.key), IO.NONE) != IO.NONE) {
                active++;
                if (active > 1) return true;
            }
        }
        return false;
    }

    public static CompoundTag readConfigTag(MBDMachine machine) {
        return readConfig(machine).toTag();
    }

    @Nullable
    public static SideConfigSnapshot readConfigFromLevel(@Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        if (level == null || pos == null) return null;
        Optional<IMachine> opt = IMachine.ofMachine(level, pos);
        if (opt.isPresent() && opt.get() instanceof MBDMachine m && isManagedHatch(m)) {
            return readConfig(m);
        }
        return null;
    }

    public static IO getSideIO(MBDMachine machine, @Nullable Direction worldSide) {
        if (worldSide == null) return IO.BOTH;
        if (!isManagedHatch(machine)) return IO.BOTH;
        SideConfigSnapshot cfg = readConfig(machine);
        return cfg.ioForWorldSide(resolveFront(machine), worldSide);
    }

    public static void syncAndApply(MBDMachine machine) {
        HatchSpec spec = getSpec(machine);
        if (spec == null) return;
        CompoundTag custom = machine.getCustomData();
        boolean missingTag = (custom == null || !custom.contains(TAG_KEY));
        boolean legacyMultiSide = !missingTag && hasMultipleActiveSides(custom.getCompound(TAG_KEY));
        SideConfigSnapshot cfg = readConfig(machine);
        applyRuntimeTraits(machine, spec, cfg);
        // Ensure customData holds a normalized single-face tag; migrate legacy 6-side hatches immediately
        if (missingTag || legacyMultiSide) {
            CompoundTag copy = custom == null ? new CompoundTag() : custom.copy();
            copy.put(TAG_KEY, cfg.toTag());
            machine.setCustomData(copy);
            if (legacyMultiSide) {
                machine.invalidateCapabilities();
                machine.notifyBlockUpdate();
                machine.markDirty();
            }
        }
    }

    public static void applyAndSave(MBDMachine machine, SideConfigSnapshot cfg) {
        HatchSpec spec = getSpec(machine);
        if (spec == null) return;

        CompoundTag custom = machine.getCustomData();
        CompoundTag copy = custom == null ? new CompoundTag() : custom.copy();
        copy.put(TAG_KEY, cfg.toTag());
        machine.setCustomData(copy);

        applyRuntimeTraits(machine, spec, cfg);

        machine.invalidateCapabilities();
        machine.notifyBlockUpdate();
        machine.markDirty();

        Level level = machine.getLevel();
        if (level instanceof ServerLevel sl) {
            BlockPos pos = machine.getPos();
            sl.updateNeighborsAt(pos, machine.getBlockState().getBlock());
        }
    }

    private static void applyRuntimeTraits(MBDMachine machine, HatchSpec spec, SideConfigSnapshot cfg) {
        for (String traitName : spec.traitNames()) {
            ITrait trait = machine.getTraitByName(traitName);
            if (!(trait instanceof SimpleCapabilityTrait<?, ?> capTrait)) continue;

            RuntimeCapabilityIO capIO = capTrait.capabilityIO;
            // Internal capability IO must ALWAYS remain IO.BOTH so multiblock recipe logic & Jade probing never break
            capIO.internal.set(IO.BOTH);
            capIO.top.set(cfg.side(RelativeSide.UP));
            capIO.bottom.set(cfg.side(RelativeSide.DOWN));
            capIO.front.set(cfg.side(RelativeSide.FRONT));
            capIO.back.set(cfg.side(RelativeSide.BACK));
            capIO.left.set(cfg.side(RelativeSide.LEFT));
            capIO.right.set(cfg.side(RelativeSide.RIGHT));

            if (capTrait instanceof IAutoIOTrait autoTrait) {
                RuntimeAutoIO autoIO = autoTrait.getRuntimeAutoIO();
                if (autoIO != null) {
                    autoIO.top.set(computeAutoSideIO(cfg.side(RelativeSide.UP), cfg.pull(), cfg.eject()));
                    autoIO.bottom.set(computeAutoSideIO(cfg.side(RelativeSide.DOWN), cfg.pull(), cfg.eject()));
                    autoIO.front.set(computeAutoSideIO(cfg.side(RelativeSide.FRONT), cfg.pull(), cfg.eject()));
                    autoIO.back.set(computeAutoSideIO(cfg.side(RelativeSide.BACK), cfg.pull(), cfg.eject()));
                    autoIO.left.set(computeAutoSideIO(cfg.side(RelativeSide.LEFT), cfg.pull(), cfg.eject()));
                    autoIO.right.set(computeAutoSideIO(cfg.side(RelativeSide.RIGHT), cfg.pull(), cfg.eject()));
                    autoIO.interval.set(spec.autoInterval());
                    autoIO.enable.set(cfg.eject() || cfg.pull());
                }
            }
        }
    }

    private static IO computeAutoSideIO(IO sideCapIO, boolean pull, boolean eject) {
        boolean canIn = pull && sideCapIO.support(IO.IN);
        boolean canOut = eject && sideCapIO.support(IO.OUT);
        if (canIn && canOut) return IO.BOTH;
        if (canIn) return IO.IN;
        if (canOut) return IO.OUT;
        return IO.NONE;
    }

    public static void selectOrCycleSide(MBDMachine machine, RelativeSide rel) {
        HatchSpec spec = getSpec(machine);
        if (spec == null) return;
        SideConfigSnapshot cur = readConfig(machine);
        IO curIO = cur.side(rel);
        if (curIO == IO.NONE) {
            applyAndSave(machine, cur.withSide(rel, spec.defaultIO()));
        } else {
            applyAndSave(machine, cur.withSide(rel, nextIO(curIO)));
        }
    }

    public static void cycleSide(MBDMachine machine, RelativeSide rel) {
        selectOrCycleSide(machine, rel);
    }

    public static void setSide(MBDMachine machine, RelativeSide rel, IO io) {
        SideConfigSnapshot cur = readConfig(machine);
        applyAndSave(machine, cur.withSide(rel, io));
    }

    public static void cycleAllSides(MBDMachine machine) {
        SideConfigSnapshot cur = readConfig(machine);
        IO next = nextIO(cur.side(RelativeSide.FRONT));
        applyAndSave(machine, cur.withAllSides(next));
    }

    public static void clearAllSides(MBDMachine machine) {
        SideConfigSnapshot cur = readConfig(machine);
        applyAndSave(machine, cur.withAllSides(IO.NONE));
    }

    public static void resetDefault(MBDMachine machine) {
        HatchSpec spec = getSpec(machine);
        if (spec == null) return;
        applyAndSave(machine, defaultConfig(spec));
    }

    public static void toggleEject(MBDMachine machine) {
        SideConfigSnapshot cur = readConfig(machine);
        applyAndSave(machine, cur.withEject(!cur.eject()));
    }

    public static void setEject(MBDMachine machine, boolean eject) {
        SideConfigSnapshot cur = readConfig(machine);
        if (cur.eject() != eject) {
            applyAndSave(machine, cur.withEject(eject));
        }
    }

    public static void togglePull(MBDMachine machine) {
        SideConfigSnapshot cur = readConfig(machine);
        applyAndSave(machine, cur.withPull(!cur.pull()));
    }

    // ── Greenhouse controller shortcut: batch toggle all formed item_output_hatch eject ──

    public static boolean isGreenhouseAnyEjectOn(MBDMachine machine) {
        if (!(machine instanceof MBDMultiblockMachine mb) || !mb.isFormed()) return false;
        for (IMultiPart part : mb.getParts()) {
            if (part instanceof MBDMachine pm && isItemOutputHatchId(pm.getDefinition().id())) {
                if (readConfig(pm).eject()) return true;
            }
        }
        return false;
    }

    public static boolean toggleGreenhouseAutoEject(MBDMachine machine) {
        if (!(machine instanceof MBDMultiblockMachine mb) || !mb.isFormed()) return false;
        boolean target = !isGreenhouseAnyEjectOn(machine);
        for (IMultiPart part : mb.getParts()) {
            if (part instanceof MBDMachine pm && isItemOutputHatchId(pm.getDefinition().id())) {
                setEject(pm, target);
            }
        }
        return target;
    }

    // ── Botania native Mana Pool / Mana Receiver auto-eject & auto-pull tick ──

    public static void tickManaHatch(MBDMachine machine) {
        Level level = machine.getLevel();
        if (!(level instanceof ServerLevel sl)) return;
        if ((sl.getGameTime() & 1L) != 0L) return;

        SideConfigSnapshot cfg = readConfig(machine);
        if (!cfg.eject() && !cfg.pull()) return;

        ITrait trait = machine.getTraitByName("mana_in");
        if (!(trait instanceof FluidTankCapabilityTrait ft) || ft.storages == null || ft.storages.length == 0) {
            return;
        }
        var tank = ft.storages[0];
        int transferRate = manaAutoTransferRateFor(machine.getDefinition().id());
        Direction front = resolveFront(machine);
        BlockPos pos = machine.getPos();

        for (RelativeSide rel : RelativeSide.values()) {
            IO sideIO = cfg.side(rel);
            boolean canIn = cfg.pull() && sideIO.support(IO.IN);
            boolean canOut = cfg.eject() && sideIO.support(IO.OUT);
            if (!canIn && !canOut) continue;

            Direction worldDir = toWorldDirection(front, rel);
            BlockPos neighborPos = pos.relative(worldDir);
            if (!sl.isLoaded(neighborPos)) continue;

            // Neighbors with native IFluidHandler are already handled by MBD2's RuntimeAutoIO
            if (sl.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, worldDir.getOpposite()) != null) {
                continue;
            }

            IFluidHandler botaniaBridge = BotaniaManaBridge.tryCreate(sl, neighborPos, worldDir.getOpposite());
            if (botaniaBridge == null) continue;

            if (canOut) {
                FluidStack stored = tank.getFluid();
                if (CurvyMagicMod.isManaFluid(stored) && stored.getAmount() > 0) {
                    int maxPush = Math.min(transferRate, stored.getAmount());
                    int accepted = botaniaBridge.fill(CurvyMagicMod.manaStack(maxPush), IFluidHandler.FluidAction.SIMULATE);
                    if (accepted > 0) {
                        FluidStack drained = tank.drain(CurvyMagicMod.manaStack(accepted), IFluidHandler.FluidAction.EXECUTE);
                        if (!drained.isEmpty()) {
                            botaniaBridge.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                        }
                    }
                }
            }

            if (canIn) {
                int space = Math.max(0, tank.getCapacity() - tank.getFluidAmount());
                if (space > 0) {
                    int maxPull = Math.min(transferRate, space);
                    FluidStack simDrain = botaniaBridge.drain(CurvyMagicMod.manaStack(maxPull), IFluidHandler.FluidAction.SIMULATE);
                    if (CurvyMagicMod.isManaFluid(simDrain) && simDrain.getAmount() > 0) {
                        int canAccept = tank.fill(simDrain, IFluidHandler.FluidAction.SIMULATE);
                        if (canAccept > 0) {
                            FluidStack realDrain = botaniaBridge.drain(CurvyMagicMod.manaStack(canAccept), IFluidHandler.FluidAction.EXECUTE);
                            if (CurvyMagicMod.isManaFluid(realDrain) && realDrain.getAmount() > 0) {
                                tank.fill(realDrain, IFluidHandler.FluidAction.EXECUTE);
                            }
                        }
                    }
                }
            }
        }
    }
}
