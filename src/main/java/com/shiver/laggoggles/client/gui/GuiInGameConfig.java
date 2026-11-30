package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.client.ClientConfig;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.config.GuiConfig;

public class GuiInGameConfig extends GuiConfig {
    public GuiInGameConfig(GuiScreen parent) {
        super(
                parent,
                new ConfigElement(ClientConfig.getConfiguration().getCategory(Configuration.CATEGORY_GENERAL))
                        .getChildElements(),
                LagGoggles.MODID_LOWER,
                "client",
                false,
                false,
                I18n.format("laggoggles.config.title"),
                I18n.format("laggoggles.config.hint"));
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        ClientConfig.sync();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
