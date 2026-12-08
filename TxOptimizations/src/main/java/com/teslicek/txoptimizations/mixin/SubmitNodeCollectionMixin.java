package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.teslicek.txoptimizations.ModelCopies;
import com.teslicek.txoptimizations.ModelReplay;
import com.teslicek.txoptimizations.PoseBits;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.SubmitArena;
import com.teslicek.txoptimizations.TextContentCache;
import com.teslicek.txoptimizations.TextLayoutCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin {

    @Unique
    private @Nullable Matrix4f txoptimizations$lastTextPose;

    @Redirect(method = "submitTextPart", at = @At(value = "NEW", target = "(Lorg/joml/Matrix4fc;)Lorg/joml/Matrix4f;"))
    private Matrix4f txoptimizations$shareTextPose(Matrix4fc pose) {
        Matrix4f last = this.txoptimizations$lastTextPose;

        if (last != null && PoseBits.same(last, pose))
            return last;

        Matrix4f copy = new Matrix4f(pose);

        this.txoptimizations$lastTextPose = copy;

        return copy;
    }

    @Unique
    private PoseStack.@Nullable Pose txoptimizations$lastModelPose;

    @Unique
    private static PoseStack.@Nullable Pose txoptimizations$globalModelPose;

    @Redirect(method = {"submitModel", "submitItem"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;copy()Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"), require = 2)
    private PoseStack.Pose txoptimizations$shareModelPose(PoseStack.Pose source) {
        if (SubmitArena.isOpen())
            return SubmitArena.pose(source);

        boolean        global = RenderThreadStack.isMain();
        PoseStack.Pose last   = global ? txoptimizations$globalModelPose : this.txoptimizations$lastModelPose;

        if (last != null && PoseBits.same(last, source))
            return last;

        PoseStack.Pose copy = source.copy();

        this.txoptimizations$lastModelPose = copy;

        if (global)
            txoptimizations$globalModelPose = copy;

        return copy;
    }

    @Redirect(method = "submitText", at = @At(value = "NEW", target = "(FFLnet/minecraft/util/FormattedCharSequence;ZIII)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Content$Text;"))
    private TextFeatureRenderer.Content.Text txoptimizations$reuseText(float x, float y, FormattedCharSequence string, boolean dropShadow, int color, int backgroundColor, int outlineColor) {
        if (!RenderThreadStack.ownsTextContent())
            return new TextFeatureRenderer.Content.Text(x, y, string, dropShadow, color, backgroundColor, outlineColor);

        return TextContentCache.text(x, y, string, dropShadow, color, backgroundColor, outlineColor);
    }

    @Redirect(method = "canRenderAsSolid", at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/systems/RenderSystem;isRenderingLevel:Z", opcode = Opcodes.GETSTATIC), require = 1)
    private static boolean txoptimizations$submittingLevel() {
        return RenderThreadStack.isMain() ? SubmitArena.isOpen() : RenderSystem.isRenderingLevel;
    }

    @Redirect(method = "nameTag", at = @At(value = "NEW", target = "(FFLnet/minecraft/util/FormattedCharSequence;ZIII)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Content$Text;"), require = 1)
    private static TextFeatureRenderer.Content.Text txoptimizations$reuseNameTag(float x, float y, FormattedCharSequence string, boolean dropShadow, int color, int backgroundColor, int outlineColor) {
        if (!RenderThreadStack.ownsTextContent())
            return new TextFeatureRenderer.Content.Text(x, y, string, dropShadow, color, backgroundColor, outlineColor);

        return TextContentCache.text(x, y, string, dropShadow, color, backgroundColor, outlineColor);
    }

    @Inject(method = "submitModel", at = @At("HEAD"), require = 1)
    private void txoptimizations$countModelSubmit(Model<?> model, Object state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords, int tintedColor, @Nullable UvMapping uvMapping, int outlineColor, CallbackInfo ci) {
        ModelReplay.countSubmit(state);
    }

    @ModifyVariable(method = {"submitModel", "submitCrumblingOverlay"}, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 2)
    private Model<?> txoptimizations$submitOriginal(Model<?> model) {
        return ModelCopies.submittedModel(model);
    }

    @Redirect(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"))
    private int txoptimizations$cachedNameWidth(Font font, FormattedText text) {
        return TextLayoutCache.width(font, text);
    }
}
