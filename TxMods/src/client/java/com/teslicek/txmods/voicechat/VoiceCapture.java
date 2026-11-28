package com.teslicek.txmods.voicechat;

import com.teslicek.txmods.TxModsConfig;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;

final class VoiceCapture {

    static final float SILENCE_DB = -127.0F;

    private static final int    PUSH_TO_TALK_TAIL = 5;
    private static final int    VOICE_TAIL        = 25;
    private static final int    BUFFER_FRAMES     = 4;
    private static final int    PACKET_LOSS       = 5;
    private static final long   POLL_MILLIS       = 5;
    private static final long   JOIN_MILLIS       = 200;
    private static final byte[] STOP              = new byte[0];

    private final @Nullable VoiceConnection connection;
    private final short[]                   frame   = new short[VoicePackets.FRAME_SIZE];
    private final short[]                   stereo  = new short[VoicePackets.FRAME_SIZE * 2];
    private final Thread                    thread;
    private volatile boolean                running = true;
    private volatile boolean                talking;
    private volatile float                  level   = SILENCE_DB;

    VoiceCapture(@Nullable VoiceConnection connection) {
        this.connection = connection;
        this.thread     = Thread.ofPlatform().daemon().name("TxMods Voice Chat Microphone").start(this::run);
    }

    float level() {
        return this.level;
    }

    boolean talking() {
        return this.talking;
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
        String name   = TxModsConfig.voiceChat().microphone;
        long   device = ALC11.alcCaptureOpenDevice(name.isEmpty() ? null : name, VoicePackets.SAMPLE_RATE, AL10.AL_FORMAT_STEREO16, VoicePackets.FRAME_SIZE * BUFFER_FRAMES);

        try {
            if (device == 0L)
                throw new IllegalStateException(name.isEmpty() ? "The default microphone could not be opened" : "The microphone '" + name + "' could not be opened; pick another one in the voice chat settings");

            ALC11.alcCaptureStart(device);
            this.capture(device);
        }
        catch (InterruptedException interrupted) {
            if (this.running)
                VoiceChat.failed(this, "The voice chat microphone thread was interrupted", interrupted);
        }
        catch (RuntimeException | OpusException error) {
            if (this.running)
                VoiceChat.failed(this, "Voice chat could not use the microphone", error);
        }
        finally {
            this.talking = false;
            this.level   = SILENCE_DB;

            if (device != 0L) {
                ALC11.alcCaptureStop(device);
                ALC11.alcCaptureCloseDevice(device);
            }
        }
    }

    private void capture(long device) throws InterruptedException, OpusException {
        OpusEncoder encoder  = this.connection == null ? null : encoder(this.connection.secret());
        byte[]      buffer   = this.connection == null ? null : new byte[this.connection.secret().mtu()];
        long        sequence = 0;
        int         tail     = 0;
        boolean     sending  = false;

        while (this.running) {
            if (ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES) < VoicePackets.FRAME_SIZE) {
                Thread.sleep(POLL_MILLIS);
                continue;
            }

            ALC11.alcCaptureSamples(device, this.stereo, VoicePackets.FRAME_SIZE);

            TxModsConfig.VoiceChatSettings settings = TxModsConfig.voiceChat();
            boolean                        open     = !settings.muted && !settings.deafened;

            this.mixDown(settings.microphoneVolume);

            boolean pushToTalk = settings.activation == VoiceActivation.PUSH_TO_TALK;
            boolean pressed    = pushToTalk ? VoiceChat.pushToTalk() : this.level > settings.threshold;

            if (!open)
                tail = 0;
            else if (pressed)
                tail = pushToTalk ? PUSH_TO_TALK_TAIL : VOICE_TAIL;
            else if (tail > 0)
                tail --;

            this.talking = open && (pressed || tail > 0);

            if (encoder == null || !this.connection.connected())
                continue;

            if (this.talking) {
                int length = encoder.encode(this.frame, 0, VoicePackets.FRAME_SIZE, buffer, 0, buffer.length);

                this.connection.sendMic(Arrays.copyOf(buffer, length), sequence ++);
                sending = true;
            }
            else if (sending) {
                this.connection.sendMic(STOP, sequence ++);
                encoder.resetState();
                sending = false;
            }
        }

        if (sending && this.connection.connected())
            this.connection.sendMic(STOP, sequence);
    }

    private void mixDown(int percent) {
        int highest = 0;

        for (int index = 0; index < this.frame.length; index ++) {
            int sample = (this.stereo[2 * index] + this.stereo[2 * index + 1]) / 2 * percent / 100;

            this.frame[index] = (short) Math.clamp(sample, Short.MIN_VALUE, Short.MAX_VALUE);
            highest           = Math.max(highest, Math.abs(this.frame[index]));
        }

        this.level = highest == 0 ? SILENCE_DB : (float) Math.max(SILENCE_DB, 20.0 * Math.log10(highest / 32768.0));
    }

    private static OpusEncoder encoder(VoicePackets.Secret secret) throws OpusException {
        OpusEncoder encoder = new OpusEncoder(VoicePackets.SAMPLE_RATE, 1, switch (secret.codec()) {
            case VOIP -> OpusApplication.OPUS_APPLICATION_VOIP;
            case AUDIO -> OpusApplication.OPUS_APPLICATION_AUDIO;
            case RESTRICTED_LOWDELAY -> OpusApplication.OPUS_APPLICATION_RESTRICTED_LOWDELAY;
        });

        encoder.setUseInbandFEC(true);
        encoder.setPacketLossPercent(PACKET_LOSS);

        return encoder;
    }
}
