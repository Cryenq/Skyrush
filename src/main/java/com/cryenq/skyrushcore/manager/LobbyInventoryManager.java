package com.cryenq.skyrushcore.manager;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.ItemStack;

/**
 * LobbyInventoryManager - Manages player inventory for lobby spawns.
 * <p>
 * Responsibilities:
 * - Clear inventory on lobby join (survival mode only)
 * - Give lobby items (Voidheart for minigame menu)
 * <p>
 * THREAD-SAFETY: Methods should be called from the world thread
 * (e.g., from PlayerReadyEvent or after world.execute())
 * 
 * @author Cryenq
 */
public class LobbyInventoryManager {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    /** Item ID for the menu opener item */
    public static final String LOBBY_SELECTOR_ITEM_ID = "Lobby_Selector_Item";

    /** Hotbar slot for the menu item */
    public static final short MENU_ITEM_SLOT = 8; // Last slot (0-8)

    /**
     * Prepares a player's inventory for the lobby.
     * - Clears existing items (survival mode only)
     * - Gives the Lobby_Selector_Item menu item
     * 
     * @param player The player component
     */
    public void prepareLobbyInventory(Player player) {
        if (player == null) {
            LOGGER.atWarning().log("[LobbyInventoryManager] Cannot prepare inventory - player is null");
            return;
        }

        // Skip for creative mode players
        if (player.getGameMode() == GameMode.Creative) {
            LOGGER.atInfo().log("[LobbyInventoryManager] Skipping inventory clear for creative player");
            return;
        }

        Inventory inventory = player.getInventory();

        // Clear all inventory sections
        inventory.clear();
        LOGGER.atInfo().log("[LobbyInventoryManager] Cleared inventory");

        // Give the Lobby_Selector_Item menu item
        giveLobbyItems(inventory);
    }

    /**
     * Gives the lobby items to a player.
     * 
     * @param inventory The player's inventory
     */
    private void giveLobbyItems(Inventory inventory) {
        try {
            // Create Lobby_Selector_Item (1 quantity)
            ItemStack selectorItem = new ItemStack(LOBBY_SELECTOR_ITEM_ID, 1);

            // Place in last hotbar slot
            inventory.getHotbar().setItemStackForSlot(MENU_ITEM_SLOT, selectorItem);

            LOGGER.atInfo().log("[LobbyInventoryManager] Gave Lobby_Selector_Item item to slot %d", MENU_ITEM_SLOT);
        } catch (Exception e) {
            LOGGER.atSevere().withCause(e).log("[LobbyInventoryManager] Failed to give Lobby_Selector_Item item");
        }
    }
}
