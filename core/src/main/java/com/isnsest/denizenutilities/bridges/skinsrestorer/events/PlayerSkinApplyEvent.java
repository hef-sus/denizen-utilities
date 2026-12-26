package com.isnsest.denizenutilities.bridges.skinsrestorer.events;

import com.denizenscript.denizen.objects.PlayerTag;
import com.denizenscript.denizen.utilities.implementation.BukkitScriptEntryData;
import com.denizenscript.denizencore.events.ScriptEvent;
import com.denizenscript.denizencore.objects.ObjectTag;
import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.scripts.ScriptEntryData;
import com.denizenscript.denizencore.utilities.debugging.Debug;
import com.isnsest.denizenutilities.DenizenUtilities;
import com.isnsest.denizenutilities.bridges.skinsrestorer.SkinsRestorerModule;
import com.isnsest.denizenutilities.bridges.skinsrestorer.SkinsRestorerUtils;
import net.skinsrestorer.api.property.SkinProperty;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import net.skinsrestorer.api.event.SkinApplyEvent;


public class PlayerSkinApplyEvent extends ScriptEvent implements Listener {

    // <--[event]
    // @Events
    // player skin apply
    //
    // @Group denizen-utilities
    //
    // @Triggers when a player's skin is being applied.
    //
    // @Context
    // <context.value> returns the Base64 texture value of the skin.
    // <context.signature> returns the signature of the skin.
    //
    // @Cancellable true
    //
    // @Determine
    // "CANCELLED" to stop the skin from being applied.
    // "TEXTURE:<value>;<signature>" to set a custom skin by raw data.
    // "NAME:<skin_name>" to set a skin by its name.
    // "URL:<url>" to set a skin from a URL.
    //
    // @Player Always.
    //
    // @Plugin denizen-utilities, SkinsRestorer
    //
    // -->

    public static PlayerSkinApplyEvent instance;

    public SkinApplyEvent event;
    private String skinType;
    private String skinInput;

    public PlayerSkinApplyEvent() {
        instance = this;
        registerCouldMatcher("player skin apply");

        // Only remember the choice here, the skin is resolved later, off the main thread.
        for (String type : new String[] {"texture", "name", "url"}) {
            this.<PlayerSkinApplyEvent, ObjectTag>registerDetermination(type, ObjectTag.class, (evt, context, output) -> {
                evt.skinType = type;
                evt.skinInput = output.toString();
            });
        }

        SkinsRestorerModule.getAPI()
                .getEventBus()
                .subscribe(DenizenUtilities.getInstance(), SkinApplyEvent.class, this::handle);
    }

    private void handle(SkinApplyEvent apply) {
        // Runs on SkinsRestorer's thread. Each call gets its own copy, so two players can't overwrite each other.
        PlayerSkinApplyEvent copy = (PlayerSkinApplyEvent) clone();
        copy.event = apply;
        copy.cancelled = apply.isCancelled();
        copy.skinType = null;
        copy.skinInput = null;

        PlayerSkinApplyEvent result = (PlayerSkinApplyEvent) copy.fire();
        apply.setCancelled(result.cancelled);
        if (!result.cancelled && result.skinType != null) {
            result.applyOverride(apply);
        }
    }

    private void applyOverride(SkinApplyEvent apply) {
        SkinProperty property = null;
        switch (skinType) {
            case "texture" -> {
                String[] data = skinInput.split(";");
                if (data.length == 2) {
                    property = SkinProperty.of(data[0], data[1]);
                }
            }
            case "name" -> {
                var skin = SkinsRestorerUtils.getSkinByName(skinInput);
                if (skin != null) {
                    property = skin.getProperty();
                }
            }
            case "url" -> property = SkinsRestorerUtils.getSkinFromUrl(skinInput);
        }
        if (property == null) {
            Debug.echoError("Invalid skin for 'player skin apply': " + skinInput);
            return;
        }
        apply.setProperty(property);
    }

    @Override
    public ScriptEntryData getScriptEntryData() {
        return new BukkitScriptEntryData(new PlayerTag(event.getPlayer(Player.class)), null);
    }

    @Override
    public ObjectTag getContext(String name) {
        SkinProperty property = event.getProperty();
        return switch (name) {
            case "value" -> new ElementTag(property.getValue());
            case "signature" -> new ElementTag(property.getSignature());
            default -> super.getContext(name);
        };
    }
}
