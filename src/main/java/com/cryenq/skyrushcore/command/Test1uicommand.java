package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.ui.Test1Ui;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.jetbrains.annotations.NotNull;

public class Test1uicommand extends AbstractPlayerCommand {

    public Test1uicommand() {
        super("example", "example Command");
    }

    @Override
    protected void execute(@NotNull CommandContext var1, @NotNull Store<EntityStore> var2, @NotNull Ref<EntityStore> var3, @NotNull PlayerRef var4, @NotNull World var5) {
        Player player = var1.senderAs (Player. class);
        player.getPageManager().openCustomPage(var3,var2,new Test1Ui(var4));
    }
}
