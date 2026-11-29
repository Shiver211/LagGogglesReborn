package com.shiver.laggoggles.api.event;

import com.shiver.laggoggles.profiler.ProfileResult;

import net.minecraftforge.fml.common.eventhandler.Event;

/** Immutable snapshots. */
public class LagGogglesEvent extends Event {
    private final ProfileResult profileResult;

    public LagGogglesEvent(ProfileResult result) {
        profileResult = result;
    }

    public ProfileResult getProfileResult() {
        return profileResult;
    }

    public static class ReceivedFromServer extends LagGogglesEvent {
        public ReceivedFromServer(ProfileResult result) {
            super(result);
        }
    }

    public static class LocalResult extends LagGogglesEvent {
        public LocalResult(ProfileResult result) {
            super(result);
        }
    }
}
