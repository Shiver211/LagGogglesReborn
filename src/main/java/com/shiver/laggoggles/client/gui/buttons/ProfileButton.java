package com.shiver.laggoggles.client.gui.buttons;

import com.shiver.laggoggles.client.ServerDataPacketHandler;
import com.shiver.laggoggles.client.gui.GuiProfile;
import net.minecraft.client.resources.I18n;

public class ProfileButton extends SplitButton {
    public ProfileButton(int id, int x, int y, int width) {
        super(id, x, y, width, 20, "");
    }

    @Override
    public void onWorldClick(GuiProfile parent) {
        parent.startProfile();
    }

    @Override
    public void onFPSClick(GuiProfile parent) {
        parent.startFpsProfile();
    }

    @Override
    public void updateButtons(int seconds) {
        boolean available = GuiProfile.canStartWorld();
        serverButton.enabled = available;
        int limit = ServerDataPacketHandler.MAX_SECONDS;
        if (!available) {
            serverButton.displayString = I18n.format("laggoggles.profile.world_unavailable");
        } else if (seconds > limit) {
            serverButton.displayString = I18n.format("laggoggles.profile.world_capped", limit);
        } else {
            serverButton.displayString = I18n.format("laggoggles.profile.world");
        }
        clientButton.enabled = enabled;
    }
}
