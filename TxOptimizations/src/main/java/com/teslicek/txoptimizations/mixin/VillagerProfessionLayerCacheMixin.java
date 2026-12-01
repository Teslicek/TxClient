package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.teslicek.txoptimizations.VillagerTextures;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.VillagerLikeModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerDataHolderRenderState;
import net.minecraft.client.resources.metadata.animation.VillagerMetadataSection;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VillagerProfessionLayer.class)
public abstract class VillagerProfessionLayerCacheMixin<S extends LivingEntityRenderState & VillagerDataHolderRenderState, M extends EntityModel<S> & VillagerLikeModel<S>> extends RenderLayer<S, M> {

    @Shadow
    @Final
    private static Int2ObjectMap<Identifier> LEVEL_LOCATIONS;

    @Shadow
    @Final
    private Object2ObjectMap<ResourceKey<VillagerType>, VillagerMetadataSection.Hat> typeHatCache;

    @Shadow
    @Final
    private Object2ObjectMap<ResourceKey<VillagerProfession>, VillagerMetadataSection.Hat> professionHatCache;

    @Shadow
    @Final
    private M noHatModel;

    @Shadow
    @Final
    private M noHatBabyModel;

    @Unique
    private final Map<VillagerData, VillagerTextures> txoptimizations$adultTextures = new HashMap<>();

    @Unique
    private final Map<VillagerData, VillagerTextures> txoptimizations$babyTextures = new HashMap<>();

    protected VillagerProfessionLayerCacheMixin(RenderLayerParent<S, M> renderer) {
        super(renderer);
    }

    @Shadow
    public abstract <K> VillagerMetadataSection.Hat getHatData(Object2ObjectMap<ResourceKey<K>, VillagerMetadataSection.Hat> cache, String name, Holder<K> holder);

    @Shadow
    private Identifier getIdentifier(String type, Identifier key) {
        throw new AssertionError();
    }

    @Shadow
    private Identifier getIdentifier(String type, Holder<?> holder) {
        throw new AssertionError();
    }

    @Overwrite
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, S state, float yRot, float xRot) {
        VillagerData data = state.getVillagerData();

        if (state.isInvisible || data == null)
            return;

        VillagerTextures textures = this.txoptimizations$textures(data, state.isBaby);
        M                model    = this.getParentModel();
        M                noHat    = state.isBaby ? this.noHatBabyModel : this.noHatModel;

        renderColoredCutoutModel(textures.typeHatVisible() ? model : noHat, textures.type(), poseStack, collector, lightCoords, state, -1, 1);

        if (textures.profession() == null)
            return;

        renderColoredCutoutModel(model, textures.profession(), poseStack, collector, lightCoords, state, -1, 2);

        if (textures.level() != null)
            renderColoredCutoutModel(model, textures.level(), poseStack, collector, lightCoords, state, -1, 3);
    }

    @Unique
    private VillagerTextures txoptimizations$textures(VillagerData data, boolean baby) {
        Map<VillagerData, VillagerTextures> cache    = baby ? this.txoptimizations$babyTextures : this.txoptimizations$adultTextures;
        VillagerTextures                    textures = cache.get(data);

        if (textures != null)
            return textures;

        Holder<VillagerType>        type          = data.type();
        Holder<VillagerProfession>  profession    = data.profession();
        VillagerMetadataSection.Hat typeHat       = this.getHatData(this.typeHatCache, "type", type);
        VillagerMetadataSection.Hat professionHat = this.getHatData(this.professionHatCache, "profession", profession);
        Identifier                  typeTexture   = this.getIdentifier(baby ? "baby" : "type", type);
        boolean                     hatVisible    = professionHat == VillagerMetadataSection.Hat.NONE || professionHat == VillagerMetadataSection.Hat.PARTIAL && typeHat != VillagerMetadataSection.Hat.FULL;
        Identifier                  professional  = profession.is(VillagerProfession.NONE) || baby ? null : this.getIdentifier("profession", profession);
        Identifier                  level         = professional == null || profession.is(VillagerProfession.NITWIT) ? null : this.getIdentifier("profession_level", LEVEL_LOCATIONS.get(Mth.clamp(data.level(), 1, LEVEL_LOCATIONS.size())));

        textures = new VillagerTextures(hatVisible, typeTexture, professional, level);
        cache.put(data, textures);

        return textures;
    }
}
