package com.teslicek.txmods.freecam;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class Freecam {

    private static final float  BASE_FLY_SPEED = 0.05F;
    private static final int    SPEED          = 5;
    private static final double FRICTION_XZ    = 0.91;
    private static final double FLYING_Y_DAMP  = 0.6;

    private static KeyMapping toggleKey;
    private static boolean    active;
    private static double     camX;
    private static double     camY;
    private static double     camZ;
    private static double     prevCamX;
    private static double     prevCamY;
    private static double     prevCamZ;
    private static double     velX;
    private static double     velY;
    private static double     velZ;
    private static float      camYaw;
    private static float      camPitch;
    private static CameraType savedCameraType;
    private static float      lastHealth;

    public static void register() {
        toggleKey = TxModsClient.key("key.txmods.freecam", InputConstants.KEY_F4);
        ClientTickEvents.END_CLIENT_TICK.register(Freecam::onEndClientTick);
    }

    public static boolean isActive() {
        return active;
    }

    public static double getCamX(double partialTick) {
        return prevCamX + (camX - prevCamX) * partialTick;
    }

    public static double getCamY(double partialTick) {
        return prevCamY + (camY - prevCamY) * partialTick;
    }

    public static double getCamZ(double partialTick) {
        return prevCamZ + (camZ - prevCamZ) * partialTick;
    }

    public static float getCamYaw() {
        return camYaw;
    }

    public static float getCamPitch() {
        return camPitch;
    }

    public static void addLook(float yawDelta, float pitchDelta) {
        camYaw += yawDelta;
        camPitch = Mth.clamp(camPitch + pitchDelta, -90.0F, 90.0F);
    }

    public static void onSessionEnd(Minecraft client) {
        if (active)
            disable(client);
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            if (!TxModsConfig.enabled(Tweak.FREECAM))
                continue;

            if (active)
                disable(client);
            else
                enable(client);
        }

        if (!active)
            return;

        LocalPlayer player = client.player;

        if (player == null || client.level == null) {
            disable(client);
            return;
        }

        float health = player.getHealth();

        if (health < lastHealth) {
            disable(client);
            return;
        }

        lastHealth = health;

        client.options.setCameraType(CameraType.FIRST_PERSON);

        flyCamera(client);
    }

    private static void enable(Minecraft client) {
        LocalPlayer player = client.player;

        if (player == null || client.level == null)
            return;

        camX            = player.getX();
        camY            = player.getEyeY();
        camZ            = player.getZ();
        prevCamX        = camX;
        prevCamY        = camY;
        prevCamZ        = camZ;
        velX            = 0.0;
        velY            = 0.0;
        velZ            = 0.0;
        camYaw          = player.getYRot();
        camPitch        = player.getXRot();
        savedCameraType = client.options.getCameraType();
        lastHealth      = player.getHealth();
        active          = true;
    }

    private static void disable(Minecraft client) {
        active = false;
        velX   = 0.0;
        velY   = 0.0;
        velZ   = 0.0;

        if (savedCameraType != null) {
            client.options.setCameraType(savedCameraType);
            savedCameraType = null;
        }
    }

    private static void flyCamera(Minecraft client) {
        prevCamX = camX;
        prevCamY = camY;
        prevCamZ = camZ;

        Options options = client.options;

        double strafe  = (options.keyLeft.isDown() ? 1.0 : 0.0) - (options.keyRight.isDown() ? 1.0 : 0.0);
        double forward = (options.keyUp.isDown() ? 1.0 : 0.0) - (options.keyDown.isDown() ? 1.0 : 0.0);

        float flySpeed = BASE_FLY_SPEED * SPEED;

        if (options.keySprint.isDown())
            flySpeed *= 2.0F;

        int inputYa = 0;

        if (options.keyShift.isDown())
            inputYa--;

        if (options.keyJump.isDown())
            inputYa++;

        if (inputYa != 0)
            velY += inputYa * BASE_FLY_SPEED * SPEED * 3.0F;

        double originalVelY = velY;

        Vec3 horizontalInput = new Vec3(strafe, 0.0, forward);

        if (horizontalInput.lengthSqr() >= 1.0E-7) {
            Vec3 movement = (horizontalInput.lengthSqr() > 1.0 ? horizontalInput.normalize() : horizontalInput).scale(flySpeed);
            float sin = Mth.sin(camYaw * (float) (Math.PI / 180.0));
            float cos = Mth.cos(camYaw * (float) (Math.PI / 180.0));

            velX += movement.x * cos - movement.z * sin;
            velZ += movement.z * cos + movement.x * sin;
        }

        velX *= FRICTION_XZ;
        velZ *= FRICTION_XZ;

        camX += velX;
        camY += velY;
        camZ += velZ;

        velY = originalVelY * FLYING_Y_DAMP;
    }
}
