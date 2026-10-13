package com.teslicek.txmovementfix;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;
import java.util.ArrayDeque;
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
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class KnockbackRecorder {

    private static final int    WATCH_TICKS        = 20;
    private static final int    RESPONSE_TICKS     = 12;
    private static final int    SPEED_TICKS        = 4;
    private static final int    FLIGHT_TICKS       = 6;
    private static final double AIR_DRAG           = 0.91;
    private static final double FLIGHT_DISTANCE    = (1 - Math.pow(AIR_DRAG, FLIGHT_TICKS)) / (1 - AIR_DRAG);
    private static final double NEARBY_BLOCKS      = 10;
    private static final double STILL_BLOCKS       = 0.001;
    private static final int    INVULNERABLE_TICKS = 10;
    private static final int    TRACE_BEFORE_TICKS = 3;
    private static final int    TRACE_AFTER_TICKS  = 1;
    private static final float  FULL_STRENGTH      = 0.9F;
    private static final double NO_KNOCKBACK_SPEED = 0.2;
    private static final double STAYED_BLOCKS      = 0.5;
    private static final double SPRINT_PUSH        = 0.55;
    private static final String FILE_NAME          = "txmovementfix-knockback.csv";
    private static final String HEADER             = "time,hit,target,distance,ping_ms,attack_strength,client_sprinting,server_sprinting,sprint_started_ticks_ago,expected,ticks_since_target_damaged,damage_after_ticks,knockback_packet_after_ticks,knockback_packet_push,target_on_ground,speed_before,speed_after,speed_after_tick,rise_blocks,moved_blocks,verdict,sent_packets\n";

    private static final List<Hit>                               HITS         = new ArrayList<>();
    private static final Int2LongOpenHashMap                     LAST_DAMAGED = new Int2LongOpenHashMap();
    private static final Int2ObjectOpenHashMap<Vec3>             LAST_MOTION  = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<ArrayDeque<Vec3>> HISTORY      = new Int2ObjectOpenHashMap<>();
    private static final ArrayDeque<Sent>                        SENT         = new ArrayDeque<>();

    private static long        tick;
    private static int         count;
    private static ClientLevel level;
    private static LocalPlayer player;
    private static boolean     sentSprinting;
    private static boolean     serverSprinting;
    private static long        sprintStartedTick = -1;
    private static Thread      gameThread;

    private KnockbackRecorder() {
    }

    public static void onSprintSent(boolean sprinting) {
        if (sprinting == sentSprinting)
            return;

        sentSprinting   = sprinting;
        serverSprinting = sprinting;

        if (sprinting)
            sprintStartedTick = tick;
    }

    public static void onPacketSent(Packet<?> packet) {
        if (Thread.currentThread() != gameThread)
            return;

        String name = describe(packet);

        SENT.addLast(new Sent(tick, name));

        for (Hit hit : HITS) {
            if (tick - hit.attackTick <= TRACE_AFTER_TICKS)
                hit.trace(tick, name);
        }
    }

    public static void onAttack(LocalPlayer attacker, Entity target) {
        if (!(target instanceof LivingEntity))
            return;

        Vec3             offset    = target.position().subtract(attacker.position());
        Vec3             direction = new Vec3(offset.x, 0, offset.z).normalize();
        PlayerInfo       info      = attacker.connection.getPlayerInfo(attacker.getUUID());
        long             damagedAt = LAST_DAMAGED.containsKey(target.getId()) ? LAST_DAMAGED.get(target.getId()) : Long.MIN_VALUE;
        ArrayDeque<Vec3> history   = HISTORY.get(target.getId());
        Vec3             start     = serverPosition(target);
        float            strength  = attacker.getAttackStrengthScale(0.5F);
        boolean          complete  = history != null && history.size() >= SPEED_TICKS;

        count ++;
        HITS.add(new Hit(
            count,
            target.getId(),
            target.getName().getString(),
            direction,
            start,
            Math.sqrt(attacker.distanceToSqr(target)),
            info == null ? "unknown" : Integer.toString(info.getLatency()),
            strength,
            attacker.isSprinting(),
            serverSprinting,
            sprintStartedTick < 0 ? -1 : tick - sprintStartedTick,
            damagedAt == Long.MIN_VALUE ? -1 : tick - damagedAt,
            complete ? along(direction, start.subtract(history.peekFirst())) / SPEED_TICKS : Double.NaN,
            complete && Math.abs(start.y - history.peekLast().y) < STILL_BLOCKS && Math.abs(start.y - history.peekFirst().y) < STILL_BLOCKS,
            tick
        ));

        for (Sent sent : SENT)
            HITS.getLast().trace(sent.tick(), sent.name());

        if (serverSprinting && strength > FULL_STRENGTH)
            serverSprinting = false;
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
            hit.packetPush    = along(hit.direction, added);
        }
    }

    public static void tick(Minecraft minecraft) {
        tick ++;
        gameThread = Thread.currentThread();

        while (!SENT.isEmpty() && SENT.peekFirst().tick() < tick - TRACE_BEFORE_TICKS)
            SENT.removeFirst();

        if (minecraft.level != level || minecraft.player != player) {
            level             = minecraft.level;
            player            = minecraft.player;
            sentSprinting     = false;
            serverSprinting   = false;
            sprintStartedTick = -1;
            HITS.clear();
            LAST_DAMAGED.clear();
            LAST_MOTION.clear();
            HISTORY.clear();
            SENT.clear();
        }

        if (level == null || player == null)
            return;

        recordHistory();

        Iterator<Hit> iterator = HITS.iterator();

        while (iterator.hasNext()) {
            Hit    hit    = iterator.next();
            Entity target = level.getEntity(hit.targetId);

            if (target != null)
                hit.track(serverPosition(target));

            if (tick - hit.attackTick < WATCH_TICKS)
                continue;

            iterator.remove();
            report(minecraft, hit);
        }
    }

    private static void recordHistory() {
        Int2ObjectOpenHashMap<ArrayDeque<Vec3>> seen = new Int2ObjectOpenHashMap<>();

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(NEARBY_BLOCKS), entity -> entity != player)) {
            ArrayDeque<Vec3> history = HISTORY.get(entity.getId());

            if (history == null)
                history = new ArrayDeque<>(SPEED_TICKS + 1);

            history.addLast(serverPosition(entity));

            if (history.size() > SPEED_TICKS)
                history.removeFirst();

            seen.put(entity.getId(), history);
        }

        HISTORY.clear();
        HISTORY.putAll(seen);
    }

    private static void report(Minecraft minecraft, Hit hit) {
        boolean        expectSprint = hit.serverSprinting && hit.strength > FULL_STRENGTH;
        String         expected     = expectSprint ? "sprint knockback" : expectedReason(hit);
        boolean        invulnerable = hit.ticksSinceTargetDamaged >= 0 && hit.ticksSinceTargetDamaged < INVULNERABLE_TICKS;
        boolean        registered   = hit.damageTick >= 0 || hit.knockbackTick >= 0;
        boolean        stayed       = hit.moved < STAYED_BLOCKS && hit.speedAfter < NO_KNOCKBACK_SPEED;
        String         verdict;
        ChatFormatting color;

        if (hit.speedAfterTick < 0) {
            verdict = "UNMEASURED: target was out of view after the hit";
            color   = ChatFormatting.GRAY;
        } else if (!registered && stayed) {
            verdict = invulnerable ? "HIT IGNORED: target was still invulnerable, damaged " + hit.ticksSinceTargetDamaged + " ticks earlier" : "HIT NOT REGISTERED by the server";
            color   = ChatFormatting.RED;
        } else if (hit.knockbackTick < 0 && stayed) {
            verdict = "NO KNOCKBACK: hit registered, target did not move away";
            color   = ChatFormatting.RED;
        } else if (hit.knockbackTick < 0) {
            verdict = "KNOCKBACK SEEN";
            color   = ChatFormatting.GREEN;
        } else if (expectSprint && hit.packetPush < SPRINT_PUSH) {
            verdict = "WEAK: sprint knockback expected, server sent normal";
            color   = ChatFormatting.RED;
        } else if (!expectSprint && hit.packetPush >= SPRINT_PUSH) {
            verdict = "STRONG: server sent sprint knockback without a sprint hit";
            color   = ChatFormatting.YELLOW;
        } else if (stayed) {
            verdict = "KNOCKBACK SENT, TARGET DID NOT MOVE";
            color   = ChatFormatting.RED;
        } else {
            verdict = "OK";
            color   = ChatFormatting.GREEN;
        }

        String packet = hit.knockbackTick < 0 ? "no velocity packet" : String.format(Locale.ROOT, "packet push %.2f", hit.packetPush);
        String target = String.format(Locale.ROOT, "target %s, rose %.2f, speed away %.2f before, knockback speed %.2f, moved %.2f blocks", hit.onGround ? "on ground" : "in air", hit.rise, hit.speedBefore, hit.speedAfter, hit.moved);
        String line   = String.format(Locale.ROOT, "KB #%d %s | expected %s | %s | %s | swing %s, ping %s", hit.number, verdict, expected, target, packet, percent(hit.strength), hit.ping);

        minecraft.gui.chatListener().handleSystemMessage(Component.literal(line).withStyle(color), false);
        append(minecraft, String.format(Locale.ROOT, "%s,%d,%s,%.3f,%s,%.3f,%b,%b,%d,%s,%d,%d,%d,%.4f,%b,%.4f,%.4f,%d,%.3f,%.3f,%s,%s%n", LocalTime.now(), hit.number, hit.targetName, hit.distance, hit.ping, hit.strength, hit.clientSprinting, hit.serverSprinting, hit.sprintStartedTicksAgo, expectSprint ? "sprint" : "normal", hit.ticksSinceTargetDamaged, hit.damageTick, hit.knockbackTick, hit.packetPush, hit.onGround, hit.speedBefore, hit.speedAfter, hit.speedAfterTick, hit.rise, hit.moved, verdict, hit.trace.toString().trim()));
    }

    private static String describe(Packet<?> packet) {
        String name = packet.type().id().getPath();

        if (packet instanceof ServerboundPlayerCommandPacket command)
            return name + "(" + command.getAction() + ")";

        if (packet instanceof ServerboundPlayerInputPacket inputPacket) {
            Input input = inputPacket.input();

            return name + "(" + (input.forward() ? "W" : "") + (input.left() ? "A" : "") + (input.backward() ? "S" : "") + (input.right() ? "D" : "") + (input.jump() ? "+jump" : "") + (input.shift() ? "+sneak" : "") + (input.sprint() ? "+sprint" : "") + ")";
        }

        return name;
    }

    private static String expectedReason(Hit hit) {
        if (!hit.serverSprinting && hit.clientSprinting)
            return "normal knockback (the server stopped your sprint at an earlier sprint hit and you did not restart it)";

        if (!hit.serverSprinting)
            return "normal knockback (not sprinting)";

        return "normal knockback (swing only " + percent(hit.strength) + " charged)";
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

    private static double along(Vec3 direction, Vec3 vector) {
        return vector.x * direction.x + vector.z * direction.z;
    }

    private static String percent(float strength) {
        return Math.round(strength * 100) + "%";
    }

    private record Sent(long tick, String name) {
    }

    private static final class Hit {

        private final int        number;
        private final int        targetId;
        private final String     targetName;
        private final Vec3       direction;
        private final Vec3       start;
        private final double     distance;
        private final String     ping;
        private final float      strength;
        private final boolean    clientSprinting;
        private final boolean    serverSprinting;
        private final long       sprintStartedTicksAgo;
        private final long       ticksSinceTargetDamaged;
        private final double     speedBefore;
        private final boolean    onGround;
        private final long       attackTick;
        private final List<Vec3>    positions = new ArrayList<>();
        private final StringBuilder trace     = new StringBuilder();

        private long   damageTick     = -1;
        private long   knockbackTick  = -1;
        private double packetPush;
        private double speedAfter     = Double.NEGATIVE_INFINITY;
        private long   speedAfterTick = -1;
        private double rise;
        private double moved;

        private Hit(int number, int targetId, String targetName, Vec3 direction, Vec3 start, double distance, String ping, float strength, boolean clientSprinting, boolean serverSprinting, long sprintStartedTicksAgo, long ticksSinceTargetDamaged, double speedBefore, boolean onGround, long attackTick) {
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
            this.sprintStartedTicksAgo   = sprintStartedTicksAgo;
            this.ticksSinceTargetDamaged = ticksSinceTargetDamaged;
            this.speedBefore             = speedBefore;
            this.onGround                = onGround;
            this.attackTick              = attackTick;
            this.positions.add(start);
        }

        private void trace(long sentTick, String name) {
            trace.append(sentTick - attackTick).append(':').append(name).append(' ');
        }

        private void track(Vec3 position) {
            moved = Math.max(moved, along(direction, position.subtract(start)));
            rise  = Math.max(rise, position.y - start.y);
            positions.add(position);

            int from = positions.size() - 1 - FLIGHT_TICKS;

            if (from < 0 || from > RESPONSE_TICKS)
                return;

            double speed = along(direction, position.subtract(positions.get(from))) / FLIGHT_DISTANCE;

            if (speed <= speedAfter)
                return;

            speedAfter     = speed;
            speedAfterTick = from;
        }
    }
}
