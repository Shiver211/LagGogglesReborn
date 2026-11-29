package com.shiver.laggoggles.util;

import net.minecraftforge.fml.common.FMLCommonHandler;

/** The ordinal is part of the 5.9 wire protocol. */
public enum Side {
    DEDICATED_SERVER,
    CLIENT_WITHOUT_SERVER,
    CLIENT_WITH_SERVER,
    UNKNOWN;

    public static Side getSide() {
        FMLCommonHandler fml = FMLCommonHandler.instance();
        if (fml.getSide().isServer()) {
            return DEDICATED_SERVER;
        }
        return fml.getMinecraftServerInstance() == null ? CLIENT_WITHOUT_SERVER : CLIENT_WITH_SERVER;
    }

    public boolean isServer() {
        return this == DEDICATED_SERVER;
    }

    public boolean isPlayingOnServer() {
        return this == CLIENT_WITHOUT_SERVER;
    }

    public boolean isClient() {
        return isSinglePlayer() || isPlayingOnServer();
    }

    public boolean isSinglePlayer() {
        return this == CLIENT_WITH_SERVER;
    }
}
