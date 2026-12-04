package com.teslicek.txoptimizations;

import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;

final class OcclusionView {

    private static final Matrix4f INVERSE = new Matrix4f();
    private static final Vector4f EYE     = new Vector4f();

    final Matrix4f clip       = new Matrix4f();
    final Matrix4f projection = new Matrix4f();

    double cameraX;
    double cameraY;
    double cameraZ;
    double eyeX;
    double eyeY;
    double eyeZ;
    int    occluderChanges;
    int    recordChanges;
    int    textureChanges;

    void read(CameraRenderState camera, int animations) {
        this.projection.set(camera.projectionMatrix);
        this.clip.set(LevelProjection.matrix()).mul(camera.viewRotationMatrix);
        this.clip.invert(INVERSE).transform(EYE.set(0.0F, 0.0F, 1.0F, 0.0F));

        this.cameraX         = camera.pos.x;
        this.cameraY         = camera.pos.y;
        this.cameraZ         = camera.pos.z;
        this.eyeX            = camera.pos.x + EYE.x / EYE.w;
        this.eyeY            = camera.pos.y + EYE.y / EYE.w;
        this.eyeZ            = camera.pos.z + EYE.z / EYE.w;
        this.occluderChanges = OccluderChanges.count();
        this.recordChanges   = DrawRecords.recordChanges();
        this.textureChanges  = animations;
    }

    void copy(OcclusionView other) {
        this.projection.set(other.projection);
        this.clip.set(other.clip);

        this.cameraX         = other.cameraX;
        this.cameraY         = other.cameraY;
        this.cameraZ         = other.cameraZ;
        this.eyeX            = other.eyeX;
        this.eyeY            = other.eyeY;
        this.eyeZ            = other.eyeZ;
        this.occluderChanges = other.occluderChanges;
        this.recordChanges   = other.recordChanges;
        this.textureChanges  = other.textureChanges;
    }

    boolean shows(OcclusionView other) {
        return this.recordChanges == other.recordChanges && this.textureChanges == other.textureChanges && this.cameraX == other.cameraX && this.cameraY == other.cameraY && this.cameraZ == other.cameraZ && this.clip.equals(other.clip);
    }

    double reach(double pixels, double distance, int width, int height) {
        double focalX = this.projection.m00() * width * 0.5;
        double focalY = this.projection.m11() * height * 0.5;
        double tanX   = 1.0 / this.projection.m00();
        double tanY   = 1.0 / this.projection.m11();

        return pixels * distance / (Math.max(focalX, focalY) * Math.sqrt(1.0 + tanX * tanX + tanY * tanY));
    }
}
