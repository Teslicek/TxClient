package com.teslicek.txmods.voicechat;

import com.teslicek.txmods.TxModsConfig;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTThreadLocalContext;

final class VoicePlayback {

    private static final int   QUEUE_SIZE  = 256;
    private static final int   BUFFERS     = 32;
    private static final int   PREFILL     = 5;
    private static final int   MAX_BACKLOG = 15;
    private static final int   MAX_CONCEAL = 5;
    private static final long  POLL_MILLIS = 10;
    private static final long  IDLE_MILLIS = 30_000;
    private static final long  JOIN_MILLIS = 500;
    private static final float HEAD_RANGE  = 48.0F;

    private static final short[] SILENCE = new short[VoicePackets.FRAME_SIZE];

    private final BlockingQueue<VoicePackets.Sound> queue    = new ArrayBlockingQueue<>(QUEUE_SIZE);
    private final Map<UUID, Channel>                channels = new HashMap<>();
    private final short[]                           pcm      = new short[VoicePackets.FRAME_SIZE];
    private final Thread                            thread;
    private volatile boolean                        running  = true;

    VoicePlayback() {
        this.thread = Thread.ofPlatform().daemon().name("TxMods Voice Chat Speaker").start(this::run);
    }

    void offer(VoicePackets.Sound sound) {
        if (!this.queue.offer(sound))
            throw new IllegalStateException("The voice chat speaker thread fell " + QUEUE_SIZE + " packets behind");
    }

    void close() {
        this.running = false;

        try {
            this.thread.join(JOIN_MILLIS);
        }
        catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        String name   = TxModsConfig.voiceChat().speaker;
        long   device = ALC10.alcOpenDevice(name.isEmpty() ? null : name);

        try {
            if (device == 0L)
                throw new IllegalStateException(name.isEmpty() ? "The default speaker could not be opened" : "The speaker '" + name + "' could not be opened; pick another one in the voice chat settings");

            this.open(device);
        }
        catch (InterruptedException interrupted) {
            if (this.running)
                VoiceChat.failed(this, "The voice chat speaker thread was interrupted", interrupted);
        }
        catch (RuntimeException | OpusException error) {
            if (this.running)
                VoiceChat.failed(this, "Voice chat could not play sound", error);
        }
        finally {
            if (device != 0L)
                ALC10.alcCloseDevice(device);
        }
    }

    private void open(long device) throws InterruptedException, OpusException {
        if (!ALC10.alcIsExtensionPresent(device, "ALC_EXT_thread_local_context"))
            throw new IllegalStateException("OpenAL does not support ALC_EXT_thread_local_context, which voice chat needs next to the game's own sound");

        long context = ALC10.alcCreateContext(device, (IntBuffer) null);

        if (context == 0L)
            throw new IllegalStateException("OpenAL could not create the voice chat context: error " + ALC10.alcGetError(device));

        try {
            if (!EXTThreadLocalContext.alcSetThreadContext(context))
                throw new IllegalStateException("OpenAL could not make the voice chat context current: error " + ALC10.alcGetError(device));

            AL.setCurrentThread(AL.createCapabilities(ALC.createCapabilities(device)));
            AL10.alDistanceModel(AL11.AL_LINEAR_DISTANCE_CLAMPED);
            this.loop();
        }
        finally {
            this.channels.values().forEach(Channel::delete);
            this.channels.clear();
            AL.setCurrentThread(null);
            EXTThreadLocalContext.alcSetThreadContext(0L);
            ALC10.alcDestroyContext(context);
        }
    }

    private void loop() throws InterruptedException, OpusException {
        while (this.running) {
            VoicePackets.Sound sound    = this.queue.poll(POLL_MILLIS, TimeUnit.MILLISECONDS);
            VoiceChat.Listener listener = VoiceChat.listener();

            if (listener != null) {
                AL10.alListener3f(AL10.AL_POSITION, (float) listener.position().x, (float) listener.position().y, (float) listener.position().z);
                AL10.alListenerfv(AL10.AL_ORIENTATION, listener.orientation());

                if (sound != null)
                    this.play(sound, listener);
            }

            this.expire();

            int error = AL10.alGetError();

            if (error != AL10.AL_NO_ERROR)
                throw new IllegalStateException("OpenAL error " + error + " while playing voice chat");
        }
    }

    private void play(VoicePackets.Sound sound, VoiceChat.Listener listener) throws OpusException {
        Channel channel = this.channels.get(sound.channel());

        if (channel == null) {
            channel = new Channel();
            this.channels.put(sound.channel(), channel);
        }

        channel.lastPacket = Util.getMillis();

        if (sound.opus().length == 0) {
            channel.lastSequence = -1;
            channel.decoder.resetState();

            return;
        }

        if (channel.lastSequence >= 0 && sound.sequence() <= channel.lastSequence)
            return;

        long missing = channel.lastSequence < 0 ? 0 : sound.sequence() - channel.lastSequence - 1;

        if (missing > MAX_CONCEAL) {
            channel.decoder.resetState();
            missing = 0;
        }

        channel.lastSequence = sound.sequence();

        Position position = position(sound, listener);
        int      volume   = TxModsConfig.voiceChat().volume * TxModsConfig.voicePlayer(sound.sender()).volume() / 100;

        for (long lost = 0; lost < missing; lost ++)
            this.queue(channel, position, this.decode(channel, lost == missing - 1 ? sound.opus() : null, true, volume));

        this.queue(channel, position, this.decode(channel, sound.opus(), false, volume));
    }

    private void expire() {
        long now = Util.getMillis();

        for (Iterator<Channel> iterator = this.channels.values().iterator(); iterator.hasNext(); ) {
            Channel channel = iterator.next();

            if (now - channel.lastPacket <= IDLE_MILLIS)
                continue;

            channel.delete();
            iterator.remove();
        }
    }

    private short[] decode(Channel channel, byte @Nullable [] opus, boolean recover, int volume) throws OpusException {
        int samples = channel.decoder.decode(opus, 0, opus == null ? 0 : opus.length, this.pcm, 0, VoicePackets.FRAME_SIZE, recover);

        if (samples != VoicePackets.FRAME_SIZE)
            throw new IllegalStateException("Opus decoded " + samples + " samples instead of " + VoicePackets.FRAME_SIZE);

        for (int index = 0; index < samples; index ++)
            this.pcm[index] = (short) Math.clamp(this.pcm[index] * volume / 100, Short.MIN_VALUE, Short.MAX_VALUE);

        return this.pcm;
    }

    private void queue(Channel channel, @Nullable Position position, short[] frame) {
        if (position == null)
            return;

        channel.recycle();

        if (BUFFERS - channel.free.size() > MAX_BACKLOG)
            return;

        boolean stopped = AL10.alGetSourcei(channel.source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING;

        channel.place(position);

        if (stopped) {
            for (int fill = 0; fill < PREFILL; fill ++)
                channel.push(SILENCE);
        }

        channel.push(frame);

        if (stopped)
            AL10.alSourcePlay(channel.source);
    }

    private static @Nullable Position position(VoicePackets.Sound sound, VoiceChat.Listener listener) {
        if (sound.type() == VoicePackets.GROUP_SOUND || sound.sender().equals(listener.entity()))
            return Position.HEAD;

        Vec3 source = sound.type() == VoicePackets.LOCATION_SOUND ? sound.location() : VoiceChat.speakerPosition(sound.sender());

        if (source == null || source.distanceTo(listener.position()) > sound.distance() + 1.0F)
            return null;

        return new Position(source, sound.distance());
    }

    private record Position(@Nullable Vec3 location, float distance) {

        private static final Position HEAD = new Position(null, HEAD_RANGE);
    }

    private static final class Channel {

        private final int                 source       = AL10.alGenSources();
        private final int[]               buffers      = new int[BUFFERS];
        private final ArrayDeque<Integer> free         = new ArrayDeque<>(BUFFERS);
        private final OpusDecoder         decoder      = new OpusDecoder(VoicePackets.SAMPLE_RATE, 1);
        private long                      lastSequence = -1;
        private long                      lastPacket;

        private Channel() throws OpusException {
            AL10.alGenBuffers(this.buffers);

            for (int buffer : this.buffers)
                this.free.add(buffer);
        }

        private void recycle() {
            int processed = AL10.alGetSourcei(this.source, AL10.AL_BUFFERS_PROCESSED);

            for (int index = 0; index < processed; index ++)
                this.free.add(AL10.alSourceUnqueueBuffers(this.source));
        }

        private void place(Position position) {
            Vec3 location = position.location();

            AL10.alSourcei(this.source, AL10.AL_SOURCE_RELATIVE, location == null ? AL10.AL_TRUE : AL10.AL_FALSE);

            if (location == null)
                AL10.alSource3f(this.source, AL10.AL_POSITION, 0.0F, 0.0F, 0.0F);
            else
                AL10.alSource3f(this.source, AL10.AL_POSITION, (float) location.x, (float) location.y, (float) location.z);

            AL10.alSourcef(this.source, AL10.AL_MAX_DISTANCE, position.distance());
            AL10.alSourcef(this.source, AL10.AL_REFERENCE_DISTANCE, position.distance() / 2.0F);
        }

        private void push(short[] frame) {
            int buffer = this.free.removeFirst();

            AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, frame, VoicePackets.SAMPLE_RATE);
            AL10.alSourceQueueBuffers(this.source, buffer);
        }

        private void delete() {
            AL10.alSourceStop(this.source);
            AL10.alDeleteSources(this.source);
            AL10.alDeleteBuffers(this.buffers);
        }
    }
}
