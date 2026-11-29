package com.shiver.laggoggles.client;

import com.shiver.laggoggles.packet.ObjectData;
import net.minecraft.client.resources.I18n;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ClientText {
    private static final Pattern COOLDOWN = Pattern.compile("Please wait (\\d+) seconds?\\.");
    private static final Pattern PROFILE_LIMIT = Pattern.compile(
            "Profile time is too long! You can profile up to (\\d+) seconds?\\.?");

    private ClientText() {
    }

    public static String serverMessage(String text) {
        // The historical packet carries plain text, so unknown messages must remain readable as sent.
        switch (text) {
            case "No permission":
            case "No permission!":
            case "No perms":
                return I18n.format("laggoggles.server.no_permission");
            case "No data available":
            case "No data available.":
                return I18n.format("laggoggles.server.no_result");
            case "Profile time must be positive.":
            case "Invalid profile duration.":
                return I18n.format("laggoggles.profile.invalid");
            case "Profiler is already running":
            case "Profiler is already running.":
                return I18n.format("laggoggles.profile.busy");
            case "Profiling failed.":
                return I18n.format("laggoggles.profile.failed");
            default:
                Matcher cooldown = COOLDOWN.matcher(text);
                if (cooldown.matches()) {
                    return I18n.format("laggoggles.server.cooldown", cooldown.group(1));
                }
                Matcher max = PROFILE_LIMIT.matcher(text);
                if (max.matches()) {
                    return I18n.format("laggoggles.server.duration_limit", max.group(1));
                }
                return I18n.hasKey(text) ? I18n.format(text) : text;
        }
    }

    public static String objectName(ObjectData data) {
        String name;
        switch (data.type) {
            case ENTITY:
            case GUI_ENTITY:
                name = data.getValue(ObjectData.Entry.ENTITY_NAME);
                break;
            case BLOCK:
            case TILE_ENTITY:
            case GUI_BLOCK:
                name = data.getValue(ObjectData.Entry.BLOCK_NAME);
                break;
            default:
                return I18n.format("laggoggles.result.unknown_object");
        }
        return I18n.hasKey(name) ? I18n.format(name) : name;
    }
}
