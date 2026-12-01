package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.teslicek.txoptimizations.ModelCopies;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.TextContentCache;
import com.teslicek.txoptimizations.TextLayoutCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin {

    @Unique
    private @Nullable Matrix4f txoptimizations$lastTextPose;

    @Redirect(method = "submitTextPart", at = @At(value = "NEW", target = "(Lorg/joml/Matrix4fc;)Lorg/joml/Matrix4f;"))
    private Matrix4f txoptimizations$shareTextPose(Matrix4fc pose) {
        Matrix4f last = this.txoptimizations$lastTextPose;

        if (last != null && txoptimizations$sameBits(last, pose))
            return last;

        Matrix4f copy = new Matrix4f(pose);

        this.txoptimizations$lastTextPose = copy;

        return copy;
    }

    @Unique
    private PoseStack.@Nullable Pose txoptimizations$lastModelPose;

    @Redirect(method = {"submitModel", "submitItem"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;copy()Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"), require = 2)
    private PoseStack.Pose txoptimizations$shareModelPose(PoseStack.Pose source) {
        PoseStack.Pose last = this.txoptimizations$lastModelPose;

        if (last != null && last.trustedNormals == source.trustedNormals && txoptimizations$sameBits(last.pose(), source.pose()) && txoptimizations$sameBits(last.normal(), source.normal()))
            return last;

        PoseStack.Pose copy = source.copy();

        this.txoptimizations$lastModelPose = copy;

        return copy;
    }

    @Redirect(method = "submitText", at = @At(value = "NEW", target = "(FFLnet/minecraft/util/FormattedCharSequence;ZIII)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Content$Text;"))
    private TextFeatureRenderer.Content.Text txoptimizations$reuseText(float x, float y, FormattedCharSequence string, boolean dropShadow, int color, int backgroundColor, int outlineColor) {
        if (!RenderThreadStack.ownsTextContent())
            return new TextFeatureRenderer.Content.Text(x, y, string, dropShadow, color, backgroundColor, outlineColor);

        return TextContentCache.text(x, y, string, dropShadow, color, backgroundColor, outlineColor);
    }

    @Unique
    private static boolean txoptimizations$sameBits(Matrix4fc first, Matrix4fc second) {
        if (first.properties() != second.properties() || Float.floatToRawIntBits(first.m30()) != Float.floatToRawIntBits(second.m30()) || Float.floatToRawIntBits(first.m31()) != Float.floatToRawIntBits(second.m31()) || Float.floatToRawIntBits(first.m32()) != Float.floatToRawIntBits(second.m32()))
            return false;

        return (Float.floatToRawIntBits(first.m00()) ^ Float.floatToRawIntBits(second.m00()) | Float.floatToRawIntBits(first.m01()) ^ Float.floatToRawIntBits(second.m01()) | Float.floatToRawIntBits(first.m02()) ^ Float.floatToRawIntBits(second.m02()) | Float.floatToRawIntBits(first.m03()) ^ Float.floatToRawIntBits(second.m03())
            | Float.floatToRawIntBits(first.m10()) ^ Float.floatToRawIntBits(second.m10()) | Float.floatToRawIntBits(first.m11()) ^ Float.floatToRawIntBits(second.m11()) | Float.floatToRawIntBits(first.m12()) ^ Float.floatToRawIntBits(second.m12()) | Float.floatToRawIntBits(first.m13()) ^ Float.floatToRawIntBits(second.m13())
            | Float.floatToRawIntBits(first.m20()) ^ Float.floatToRawIntBits(second.m20()) | Float.floatToRawIntBits(first.m21()) ^ Float.floatToRawIntBits(second.m21()) | Float.floatToRawIntBits(first.m22()) ^ Float.floatToRawIntBits(second.m22()) | Float.floatToRawIntBits(first.m23()) ^ Float.floatToRawIntBits(second.m23())
            | Float.floatToRawIntBits(first.m30()) ^ Float.floatToRawIntBits(second.m30()) | Float.floatToRawIntBits(first.m31()) ^ Float.floatToRawIntBits(second.m31()) | Float.floatToRawIntBits(first.m32()) ^ Float.floatToRawIntBits(second.m32()) | Float.floatToRawIntBits(first.m33()) ^ Float.floatToRawIntBits(second.m33())) == 0;
    }

    @Unique
    private static boolean txoptimizations$sameBits(Matrix3fc first, Matrix3fc second) {
        return (Float.floatToRawIntBits(first.m00()) ^ Float.floatToRawIntBits(second.m00()) | Float.floatToRawIntBits(first.m01()) ^ Float.floatToRawIntBits(second.m01()) | Float.floatToRawIntBits(first.m02()) ^ Float.floatToRawIntBits(second.m02())
            | Float.floatToRawIntBits(first.m10()) ^ Float.floatToRawIntBits(second.m10()) | Float.floatToRawIntBits(first.m11()) ^ Float.floatToRawIntBits(second.m11()) | Float.floatToRawIntBits(first.m12()) ^ Float.floatToRawIntBits(second.m12())
            | Float.floatToRawIntBits(first.m20()) ^ Float.floatToRawIntBits(second.m20()) | Float.floatToRawIntBits(first.m21()) ^ Float.floatToRawIntBits(second.m21()) | Float.floatToRawIntBits(first.m22()) ^ Float.floatToRawIntBits(second.m22())) == 0;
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
