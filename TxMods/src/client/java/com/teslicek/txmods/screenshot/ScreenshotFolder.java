package com.teslicek.txmods.screenshot;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.logging.LogUtils;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.slf4j.Logger;

public final class ScreenshotFolder {

    public static final Identifier LINK = Identifier.fromNamespaceAndPath("txmods", "show_screenshot_in_folder");

    private static final Logger LOGGER      = LogUtils.getLogger();
    private static final String SAVED       = "screenshot.success";
    private static final String SCREENSHOTS = "screenshots";

    private ScreenshotFolder() {
    }

    public static Component withLink(Component message) {
        if (!TxModsConfig.enabled(Tweak.SCREENSHOT_FOLDER) || !(message.getContents() instanceof TranslatableContents saved) || !saved.getKey().equals(SAVED))
            return message;

        if (saved.getArgs().length != 1 || !(saved.getArgs()[0] instanceof Component name) || !(name.getStyle().getClickEvent() instanceof ClickEvent.OpenFile file))
            throw new IllegalStateException("The screenshot message no longer carries a file name that opens the screenshot: " + message);

        Component link = Component.translatable("txmods.screenshot.show_in_folder")
            .withStyle(ChatFormatting.UNDERLINE)
            .withStyle(style -> style.withClickEvent(new ClickEvent.Custom(LINK, Optional.of(StringTag.valueOf(file.file().getName())))));

        return message.copy().append(" ").append(link);
    }

    public static void show(ClickEvent.Custom link) {
        Optional<String> name = link.payload().flatMap(Tag::asString);

        if (name.isEmpty()) {
            LOGGER.warn("Ignoring a screenshot folder link without a file name: {}", link);
            return;
        }

        Path folder = Minecraft.getInstance().gameDirectory.toPath().resolve(SCREENSHOTS).toAbsolutePath().normalize();
        Path file   = folder.resolve(name.get()).normalize();

        if (!folder.equals(file.getParent()) || !Files.isRegularFile(file)) {
            LOGGER.warn("Ignoring a screenshot folder link to {}, which is not a screenshot in {}", name.get(), folder);
            return;
        }

        switch (Util.getPlatform()) {
            case WINDOWS -> start(List.of("explorer.exe", "/select,", file.toString()));
            case OSX -> start(List.of("open", "-R", file.toString()));
            default -> Blaze3D.openPath(folder);
        }
    }

    private static void start(List<String> command) {
        Util.nonCriticalIoPool().execute(() -> {
            try {
                new ProcessBuilder(command).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start();
            }
            catch (IOException error) {
                throw new UncheckedIOException("Failed to run " + command, error);
            }
        });
    }
}
