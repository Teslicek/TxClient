package com.teslicek.txmovementfix;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.PositionAndRotation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class KnockbackRecorder {

    private static final int    WATCH_TICKS        = 20;
    private static final int    INVULNERABLE_TICKS = 10;
    private static final float  FULL_STRENGTH      = 0.9F;
    private static final double SPRINT_PUSH        = 0.55;
    private static final String FILE_NAME          = "txmovementfix-knockback.csv";
    private static final String HEADER             = "time,hit,target,distance,ping_ms,attack_strength,client_sprinting,server_sprinting,expected,ticks_since_target_damaged,damage_after_ticks,knockback_after_ticks,push_along_hit,raw_velocity_along_hit,push_up,moved_blocks,verdict\n";

    private static final List<Hit>                   HITS         = new ArrayList<>();
    private static final Int2LongOpenHashMap         LAST_DAMAGED = new Int2LongOpenHashMap();
    private static final Int2ObjectOpenHashMap<Vec3> LAST_MOTION  = new Int2ObjectOpenHashMap<>();

    private static long        tick;
    private static int         count;
    private static ClientLevel level;

    private KnockbackRecorder() {
    }

    public static void onAttack(LocalPlayer player, Entity target, boolean serverSprinting) {
        if (!(target instanceof LivingEntity))
            return;

        Vec3       offset    = target.position().subtract(player.position());
        PlayerInfo info      = player.connection.getPlayerInfo(player.getUUID());
        long       damagedAt = LAST_DAMAGED.containsKey(target.getId()) ? LAST_DAMAGED.get(target.getId()) : Long.MIN_VALUE;

        count ++;
        HITS.add(new Hit(
            count,
            target.getId(),
            target.getName().getString(),
            new Vec3(offset.x, 0, offset.z).normalize(),
            serverPosition(target),
            Math.sqrt(player.distanceToSqr(target)),
            info == null ? "unknown" : Integer.toString(info.getLatency()),
            player.getAttackStrengthScale(0.5F),
            player.isSprinting(),
            serverSprinting,
            damagedAt == Long.MIN_VALUE ? -1 : tick - damagedAt,
            tick
        ));
    }

    public static void onDamage(ClientboundDamageEventPacket packet, int localPlayerId) {
        LAST_DAMAGED.put(packet.entityId(), tick);

        if (packet.sourceCauseId() != localPlayerId)
            return;

        for (Hit hit : HITS) {
            if (hit.targetId == packet.entityId() && hit.damageTick < 0)
                hit.damageTick = tick - hit.attackTick;
        }
    }

    public static void onMotion(ClientboundSetEntityMotionPacket packet) {
        Vec3 velocity = packet.movement();
        Vec3 previous = LAST_MOTION.put(packet.id(), velocity);
        Vec3 added    = previous == null ? velocity : velocity.subtract(previous.scale(0.5));

        for (Hit hit : HITS) {
            if (hit.targetId != packet.id() || hit.knockbackTick >= 0)
                continue;

            hit.knockbackTick = tick - hit.attackTick;
            hit.pushAlongHit  = added.x * hit.direction.x + added.z * hit.direction.z;
            hit.rawAlongHit   = velocity.x * hit.direction.x + velocity.z * hit.direction.z;
            hit.pushUp        = velocity.y;
        }
    }

    public static void tick(Minecraft minecraft) {
        tick ++;

        if (minecraft.level != level) {
            level = minecraft.level;
            HITS.clear();
            LAST_DAMAGED.clear();
            LAST_MOTION.clear();
        }

        if (level == null)
            return;

        Iterator<Hit> iterator = HITS.iterator();

        while (iterator.hasNext()) {
            Hit    hit    = iterator.next();
            Entity target = level.getEntity(hit.targetId);

            if (target != null) {
                Vec3 moved = serverPosition(target).subtract(hit.start);

                hit.moved = Math.max(hit.moved, moved.x * hit.direction.x + moved.z * hit.direction.z);
            }

            if (tick - hit.attackTick < WATCH_TICKS)
                continue;

            iterator.remove();
            report(minecraft, hit);
        }
    }

    private static void report(Minecraft minecraft, Hit hit) {
        boolean        expectSprint = hit.serverSprinting && hit.strength > FULL_STRENGTH;
        String         expected     = expectSprint ? "sprint knockback" : !hit.serverSprinting ? "normal knockback (server saw you not sprinting)" : "normal knockback (swing only " + percent(hit.strength) + " charged)";
        boolean        invulnerable = hit.ticksSinceTargetDamaged >= 0 && hit.ticksSinceTargetDamaged < INVULNERABLE_TICKS;
        String         verdict;
        ChatFormatting color;

        if (hit.damageTick < 0 && hit.knockbackTick < 0) {
            verdict = invulnerable ? "HIT IGNORED: target was still invulnerable, damaged " + hit.ticksSinceTargetDamaged + " ticks earlier" : "HIT NOT REGISTERED by the server";
            color   = ChatFormatting.RED;
        } else if (hit.knockbackTick < 0) {
            verdict = "DAMAGE BUT NO KNOCKBACK";
            color   = ChatFormatting.RED;
        } else if (expectSprint && hit.pushAlongHit < SPRINT_PUSH) {
            verdict = "WEAK: sprint knockback expected, normal received";
            color   = ChatFormatting.RED;
        } else if (!expectSprint && hit.pushAlongHit >= SPRINT_PUSH) {
            verdict = "STRONG: sprint-sized knockback without a sprint hit";
            color   = ChatFormatting.YELLOW;
        } else {
            verdict = "OK";
            color   = ChatFormatting.GREEN;
        }

        String knockback = hit.knockbackTick < 0 ? "no knockback packet" : String.format(Locale.ROOT, "push %.2f (up %.2f) after %d ticks", hit.pushAlongHit, hit.pushUp, hit.knockbackTick);
        String line      = String.format(Locale.ROOT, "KB #%d %s | expected %s | %s | moved %.2f blocks | swing %s, sprint client %s server %s, ping %s", hit.number, verdict, expected, knockback, hit.moved, percent(hit.strength), yesNo(hit.clientSprinting), yesNo(hit.serverSprinting), hit.ping);

        minecraft.gui.chatListener().handleSystemMessage(Component.literal(line).withStyle(color), false);
        append(minecraft, String.format(Locale.ROOT, "%s,%d,%s,%.3f,%s,%.3f,%b,%b,%s,%d,%d,%d,%.4f,%.4f,%.4f,%.3f,%s%n", LocalTime.now(), hit.number, hit.targetName, hit.distance, hit.ping, hit.strength, hit.clientSprinting, hit.serverSprinting, expectSprint ? "sprint" : "normal", hit.ticksSinceTargetDamaged, hit.damageTick, hit.knockbackTick, hit.pushAlongHit, hit.rawAlongHit, hit.pushUp, hit.moved, verdict));
    }

    private static void append(Minecraft minecraft, String line) {
        Path file = minecraft.gameDirectory.toPath().resolve(FILE_NAME);

        try {
            if (!Files.exists(file))
                Files.writeString(file, HEADER);

            Files.writeString(file, line, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot write " + file, exception);
        }
    }

    private static Vec3 serverPosition(Entity entity) {
        PositionAndRotation target = entity.getInterpolation().target();

        return target == null ? entity.position() : target.position();
    }

    private static String percent(float strength) {
        return Math.round(strength * 100) + "%";
    }

    private static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }

    private static final class Hit {

        private final int     number;
        private final int     targetId;
        private final String  targetName;
        private final Vec3    direction;
        private final Vec3    start;
        private final double  distance;
        private final String  ping;
        private final float   strength;
        private final boolean clientSprinting;
        private final boolean serverSprinting;
        private final long    ticksSinceTargetDamaged;
        private final long    attackTick;

        private long   damageTick    = -1;
        private long   knockbackTick = -1;
        private double pushAlongHit;
        private double rawAlongHit;
        private double pushUp;
        private double moved;

        private Hit(int number, int targetId, String targetName, Vec3 direction, Vec3 start, double distance, String ping, float strength, boolean clientSprinting, boolean serverSprinting, long ticksSinceTargetDamaged, long attackTick) {
            this.number                  = number;
            this.targetId                = targetId;
            this.targetName              = targetName;
            this.direction               = direction;
            this.start                   = start;
            this.distance                = distance;
            this.ping                    = ping;
            this.strength                = strength;
            this.clientSprinting         = clientSprinting;
            this.serverSprinting         = serverSprinting;
            this.ticksSinceTargetDamaged = ticksSinceTargetDamaged;
            this.attackTick              = attackTick;
        }
    }
}
