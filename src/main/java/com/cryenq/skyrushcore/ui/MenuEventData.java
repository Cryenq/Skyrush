package com.cryenq.skyrushcore.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;

/**
 * MenuEventData - Data packet for minigame selector button clicks.
 * <p>
 * The BuilderCodec tells Hytale how to deserialize JSON data from the UI
 * into this Java object when a button is clicked.
 * 
 * @author Cryenq
 */
public class MenuEventData {

    /**
     * Codec for JSON serialization/deserialization.
     * Maps JSON keys to Java fields.
     */
    public static final BuilderCodec<MenuEventData> CODEC = BuilderCodec
            .builder(MenuEventData.class, MenuEventData::new)
            .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action)
            .add()
            .append(new KeyedCodec<>("Game", Codec.STRING), (d, v) -> d.game = v, d -> d.game)
            .add()
            .build();

    /** The action type, e.g. "play", "info" */
    public String action;

    /** The game identifier, e.g. "skyrush", "bedwars" */
    public String game;

    public MenuEventData() {
        // Required for codec
    }
}
