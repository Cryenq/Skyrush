package com.cryenq.skyrushcore.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;

/**
 * MenuEventData - Data carrier for UI events.
 * Used to transfer data (like which game was clicked) from Client to Server.
 */
public class MenuEventData {

    // Codec definition to serialize/deserialize this object
    public static final BuilderCodec<MenuEventData> CODEC = BuilderCodec
            .builder(MenuEventData.class, MenuEventData::new)
            .addField(new KeyedCodec<>("GameName", Codec.STRING), (d, v) -> d.gameName = v, d -> d.gameName)
            .build();

    public String gameName; // e.g. "Skyrush", "Bedwars"
}
