package com.shiver.laggoggles.client.gui.buttons;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;

public class OptionsButton extends GuiButton {
    public OptionsButton(int buttonId, int x, int y, int width) {
        super(buttonId, x, y, width, 20, I18n.format("laggoggles.profile.options"));
    }
}
