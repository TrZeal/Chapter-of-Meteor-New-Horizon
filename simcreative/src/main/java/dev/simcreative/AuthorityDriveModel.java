package dev.simcreative;

import appeng.api.client.StorageCellModels;
import appeng.client.render.model.DriveBakedModel;
import appeng.client.render.model.DriveModel;
import appeng.init.internal.InitStorageCells;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * AE2's DriveModel with our own chassis model resource that keeps AE2's
 * original drive_base geometry and texture mapping. The cell models, recessed
 * slot origin, rotations and baked rendering are all still AE2's own DriveBakedModel.
 */
public final class AuthorityDriveModel extends DriveModel {
    /** AE2's BuiltInModelHooks only resolves models in the ae2 namespace. */
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(
            "ae2", "block/simcreative_authority_drive");

    private static final ResourceLocation MODEL_BASE = ResourceLocation.fromNamespaceAndPath(
            "simcreative", "block/authority_drive_base");
    private static final ResourceLocation MODEL_CELL_EMPTY = ResourceLocation.fromNamespaceAndPath(
            "ae2", "block/drive/drive_cell_empty");

    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter, ModelState state) {
        Map<Item, BakedModel> cellModels = new IdentityHashMap<>();
        for (Map.Entry<Item, ResourceLocation> entry : StorageCellModels.models().entrySet()) {
            cellModels.put(entry.getKey(), baker.bake(entry.getValue(), state));
        }
        BakedModel base = baker.bake(MODEL_BASE, state);
        BakedModel defaultCell = baker.bake(StorageCellModels.getDefaultModel(), state);
        cellModels.put(Items.AIR, baker.bake(MODEL_CELL_EMPTY, state));
        return new DriveBakedModel(state.getRotation(), base, cellModels, defaultCell);
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        Set<ResourceLocation> dependencies = new HashSet<>(super.getDependencies());
        dependencies.add(MODEL_BASE);
        dependencies.add(MODEL_CELL_EMPTY);
        return dependencies;
    }
}
